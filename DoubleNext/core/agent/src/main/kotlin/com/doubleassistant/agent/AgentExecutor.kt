package com.doubleassistant.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.UUID

data class ToolCall(val name: String, val argumentsJson: String)

fun interface ToolHandler {
    suspend fun execute(arguments: JsonObject): String
}

data class RegisteredTool(val spec: ToolSpec, val handler: ToolHandler)

class ToolRegistry {
    private val tools = linkedMapOf<String, RegisteredTool>()

    fun register(spec: ToolSpec, handler: ToolHandler) {
        require(!tools.containsKey(spec.name)) { "Tool already registered: " + spec.name }
        tools[spec.name] = RegisteredTool(spec, handler)
    }

    fun find(name: String): RegisteredTool? = tools[name]
    fun specs(): List<ToolSpec> = tools.values.map { it.spec }
}

data class PendingToolCall(
    val request: ApprovalRequest,
    val spec: ToolSpec,
    val arguments: JsonObject
)

sealed interface AgentOutcome {
    data class Completed(val toolName: String, val output: String, val durationMillis: Long) : AgentOutcome
    data class NeedsApproval(val pending: PendingToolCall) : AgentOutcome
    data class Rejected(val toolName: String, val reason: String) : AgentOutcome
    data class Failed(val toolName: String, val reason: String) : AgentOutcome
}

data class ToolAuditEvent(
    val toolName: String,
    val risk: RiskLevel,
    val outcome: String,
    val durationMillis: Long
)

fun interface AgentAuditSink {
    fun record(event: ToolAuditEvent)
}

class AgentExecutor(
    private val registry: ToolRegistry,
    private val approvalPolicy: ApprovalPolicy,
    private val clock: Clock,
    private val audit: AgentAuditSink = AgentAuditSink { }
) {
    private val json = Json { isLenient = false; ignoreUnknownKeys = false }

    suspend fun execute(call: ToolCall): AgentOutcome {
        val registered = registry.find(call.name)
            ?: return AgentOutcome.Rejected(call.name, "Tool is not allowlisted.")
        if (call.argumentsJson.length > registered.spec.maxInputChars) {
            return AgentOutcome.Rejected(call.name, "Tool arguments exceed the size limit.")
        }
        val arguments = try {
            json.parseToJsonElement(call.argumentsJson) as? JsonObject
                ?: return AgentOutcome.Rejected(call.name, "Tool arguments must be a JSON object.")
        } catch (_: Exception) {
            return AgentOutcome.Rejected(call.name, "Tool arguments are not valid JSON.")
        }
        val request = ApprovalRequest(
            toolName = call.name,
            canonicalArguments = arguments.canonical(),
            nonce = UUID.randomUUID().toString()
        )
        val pending = PendingToolCall(request, registered.spec, arguments)
        if (registered.spec.requiresApproval) return AgentOutcome.NeedsApproval(pending)
        return runTool(registered, pending, null)
    }

    suspend fun approve(pending: PendingToolCall, userConfirmed: Boolean): AgentOutcome {
        if (!userConfirmed) {
            audit.record(ToolAuditEvent(pending.spec.name, pending.spec.risk, "RejectedByUser", 0))
            return AgentOutcome.Rejected(pending.spec.name, "User rejected the action.")
        }
        val registered = registry.find(pending.spec.name)
            ?: return AgentOutcome.Rejected(pending.spec.name, "Tool was removed from the allowlist.")
        if (registered.spec != pending.spec) {
            return AgentOutcome.Rejected(pending.spec.name, "Tool definition changed after approval was requested.")
        }
        val grant = approvalPolicy.grant(pending.request, 30_000)
        if (!approvalPolicy.permits(registered.spec, pending.request, grant)) {
            return AgentOutcome.Rejected(pending.spec.name, "Approval token is invalid or expired.")
        }
        return runTool(registered, pending, grant)
    }

    private suspend fun runTool(
        registered: RegisteredTool,
        pending: PendingToolCall,
        grant: ApprovalGrant?
    ): AgentOutcome {
        if (!approvalPolicy.permits(registered.spec, pending.request, grant)) {
            return AgentOutcome.Rejected(registered.spec.name, "Approval policy denied execution.")
        }
        val started = clock.nowMillis()
        return try {
            val output = withTimeout(registered.spec.timeoutMillis) {
                registered.handler.execute(pending.arguments)
            }
            if (output.length > MAX_OUTPUT_CHARS) {
                AgentOutcome.Failed(registered.spec.name, "Tool output exceeded the response limit.")
            } else {
                AgentOutcome.Completed(registered.spec.name, output, clock.nowMillis() - started)
            }.also { result ->
                audit.record(ToolAuditEvent(registered.spec.name, registered.spec.risk, result.javaClass.simpleName, clock.nowMillis() - started))
            }
        } catch (_: TimeoutCancellationException) {
            audit.record(ToolAuditEvent(registered.spec.name, registered.spec.risk, "TimedOut", clock.nowMillis() - started))
            AgentOutcome.Failed(registered.spec.name, "Tool timed out.")
        } catch (cancelled: CancellationException) {
            audit.record(ToolAuditEvent(registered.spec.name, registered.spec.risk, "Cancelled", clock.nowMillis() - started))
            throw cancelled
        } catch (error: Exception) {
            audit.record(ToolAuditEvent(registered.spec.name, registered.spec.risk, "Failed", clock.nowMillis() - started))
            AgentOutcome.Failed(registered.spec.name, error.message ?: "Tool failed.")
        }
    }

    private fun JsonElement.canonical(): String = when (this) {
        is JsonObject -> entries.sortedBy { it.key }.joinToString(",", "{", "}") {
            JsonPrimitive(it.key).toString() + ":" + it.value.canonical()
        }
        is JsonArray -> joinToString(",", "[", "]") { it.canonical() }
        else -> toString()
    }

    companion object {
        private const val MAX_OUTPUT_CHARS = 16_384
    }
}

