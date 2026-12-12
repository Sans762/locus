package com.doubleassistant

import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class AgentMessage(val role: String, val content: String)

data class AgentToolResult(
    val ok: Boolean,
    val content: String
)

interface AgentModelGateway {
    suspend fun generate(messages: List<AgentMessage>): String
}

interface AgentTool {
    val name: String
    val requiresApproval: Boolean
    suspend fun execute(arguments: JsonObject): AgentToolResult
}

fun interface AgentApprovalGate {
    suspend fun approve(toolName: String, arguments: JsonObject): Boolean
}

fun interface AgentAuditSink {
    suspend fun record(event: AgentAuditEvent)
}

data class AgentAuditEvent(
    val callId: String,
    val toolName: String,
    val outcome: String
)

sealed interface AgentRunResult {
    data class Completed(val answer: String, val toolCalls: Int) : AgentRunResult
    data class Blocked(val reason: String, val toolCalls: Int) : AgentRunResult
    data class Failed(val reason: String, val toolCalls: Int) : AgentRunResult
}

/**
 * Small bounded orchestration state machine. It can only call tools explicitly registered
 * by the host. It never executes model-provided code, shell commands, reflection or URLs.
 */
class AgentOrchestrator(
    private val model: AgentModelGateway,
    tools: List<AgentTool>,
    private val parser: AgentProtocolParser,
    private val approval: AgentApprovalGate,
    private val audit: AgentAuditSink = AgentAuditSink {},
    private val maxRounds: Int = 5,
    private val maxToolCalls: Int = 4,
    private val maxToolOutputChars: Int = 4_000,
    private val maxRunMillis: Long = 45_000
) {
    private val toolsByName = tools.associateBy { it.name }

    init {
        require(toolsByName.size == tools.size) { "Tool names must be unique." }
        require(toolsByName.keys.all { it.matches(Regex("[a-z][a-z0-9_]{1,63}")) }) { "Invalid tool identifier." }
        require(maxRounds in 1..10)
        require(maxToolCalls in 0..8)
        require(maxToolOutputChars in 128..16_000)
        require(maxRunMillis in 1_000..120_000)
    }

    suspend fun run(userInput: String): AgentRunResult {
        return try {
            withTimeout(maxRunMillis) { runBounded(userInput) }
        } catch (_: kotlinx.coroutines.TimeoutCancellationException) {
            AgentRunResult.Blocked("งานใช้เวลานานเกินกำหนดและถูกหยุด", 0)
        }
    }

    private suspend fun runBounded(userInput: String): AgentRunResult {
        val input = userInput.trim()
        if (input.isEmpty()) return AgentRunResult.Failed("ข้อความว่างเปล่า", 0)
        if (input.length > 12_000) return AgentRunResult.Failed("ข้อความยาวเกินขีดจำกัด", 0)

        val messages = mutableListOf(AgentMessage("user", input))
        val seenCalls = mutableSetOf<String>()
        var calls = 0

        repeat(maxRounds) {
            currentCoroutineContext().ensureActive()
            val raw = try {
                model.generate(messages.toList())
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                return AgentRunResult.Failed("โมเดลประมวลผลไม่สำเร็จ", calls)
            }

            val output = try {
                parser.parse(raw)
            } catch (_: IllegalArgumentException) {
                return AgentRunResult.Failed("รูปแบบคำตอบจากโมเดลไม่ถูกต้อง", calls)
            }

            when (output) {
                is ModelOutput.UserText -> return AgentRunResult.Completed(output.text, calls)
                is ModelOutput.ToolRequest -> {
                    val call = output.call
                    val signature = "${call.tool}:${call.arguments}"
                    if (!seenCalls.add(signature)) {
                        audit.record(AgentAuditEvent(call.callId, call.tool, "duplicate_blocked"))
                        return AgentRunResult.Blocked("หยุดการเรียกเครื่องมือซ้ำ", calls)
                    }
                    if (calls >= maxToolCalls) {
                        audit.record(AgentAuditEvent(call.callId, call.tool, "budget_exhausted"))
                        return AgentRunResult.Blocked("ใช้โควตาเครื่องมือครบแล้ว", calls)
                    }
                    val tool = toolsByName[call.tool]
                        ?: return AgentRunResult.Blocked("ไม่พบเครื่องมือที่ลงทะเบียน", calls)

                    if (tool.requiresApproval && !approval.approve(tool.name, call.arguments)) {
                        audit.record(AgentAuditEvent(call.callId, call.tool, "denied"))
                        return AgentRunResult.Blocked("ไม่ได้รับอนุญาตให้ใช้เครื่องมือนี้", calls)
                    }

                    val result = try {
                        tool.execute(call.arguments)
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        AgentToolResult(false, "การทำงานของเครื่องมือผิดพลาด")
                    }
                    calls += 1
                    val safeContent = result.content.take(maxToolOutputChars)
                    audit.record(
                        AgentAuditEvent(
                            call.callId,
                            call.tool,
                            if (result.ok) "success" else "tool_error"
                        )
                    )
                    messages += AgentMessage("assistant", raw)
                    val toolReply = buildJsonObject {
                        put("call_id", call.callId)
                        put("ok", result.ok)
                        put("content", safeContent)
                    }
                    messages += AgentMessage("tool", toolReply.toString())
                }
            }
        }
        return AgentRunResult.Blocked("เกินจำนวนรอบที่อนุญาต", calls)
    }
}
