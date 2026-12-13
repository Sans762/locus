package com.doubleassistant

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Strict, versioned envelope emitted by the model when it requests a tool.
 * The model never supplies executable code or a filesystem path outside tool arguments.
 */
data class ToolCallEnvelope(
    val version: Int,
    val callId: String,
    val tool: String,
    val arguments: JsonObject
)

sealed interface ModelOutput {
    data class UserText(val text: String) : ModelOutput
    data class ToolRequest(val call: ToolCallEnvelope) : ModelOutput
}

/**
 * Fail-closed parser. Only an exact JSON object is accepted as a tool request.
 * Natural-language text is returned as text; malformed tool-looking JSON is an error,
 * not an invitation to guess what the model meant.
 */
class AgentProtocolParser(
    private val allowedTools: Set<String>,
    private val maxEnvelopeChars: Int = 16_384,
    private val maxArgumentsChars: Int = 8_192
) {
    private val json = Json {
        isLenient = false
        ignoreUnknownKeys = false
        allowTrailingComma = false
    }

    init {
        require(allowedTools.all { it.matches(Regex("[a-z][a-z0-9_]{1,63}")) })
        require(maxEnvelopeChars in 256..65_536)
        require(maxArgumentsChars in 128..32_768)
    }

    fun parse(raw: String): ModelOutput {
        val text = raw.trim()
        require(text.isNotEmpty()) { "Model output is empty." }
        require(text.length <= maxEnvelopeChars) { "Model output exceeds the allowed size." }

        if (!text.startsWith("{")) return ModelOutput.UserText(text)

        val root = runCatching { json.parseToJsonElement(text) }
            .getOrElse { throw IllegalArgumentException("Malformed model JSON.", it) }
        val obj = root as? JsonObject
            ?: throw IllegalArgumentException("Model output must be a JSON object.")
        val expected = setOf("version", "kind", "call_id", "tool", "arguments")
        require(obj.keys == expected) { "Tool request has missing or unexpected fields." }

        val versionPrimitive = obj["version"] as? JsonPrimitive
            ?: throw IllegalArgumentException("Tool protocol version is invalid.")
        require(!versionPrimitive.isString) { "Tool protocol version must be a number." }
        val version = versionPrimitive.content.toIntOrNull()
            ?: throw IllegalArgumentException("Tool protocol version is invalid.")
        require(version == 1) { "Unsupported tool protocol version." }

        fun requiredString(key: String): String {
            val primitive = obj[key] as? JsonPrimitive
                ?: throw IllegalArgumentException("${key} must be a string.")
            require(primitive.isString) { "${key} must be a string." }
            return primitive.contentOrNull
                ?: throw IllegalArgumentException("${key} must be a string.")
        }

        val kind = requiredString("kind")
        require(kind == "tool_call") { "Unknown model output kind." }

        val callId = requiredString("call_id")
        require(callId.matches(Regex("[A-Za-z0-9_-]{1,64}"))) { "Tool call id is invalid." }

        val tool = requiredString("tool")
        require(tool in allowedTools) { "Tool is not registered: $tool" }

        val argumentsElement = obj["arguments"]
            ?: throw IllegalArgumentException("Tool arguments are missing.")
        val arguments = argumentsElement as? JsonObject
            ?: throw IllegalArgumentException("Tool arguments must be a JSON object.")
        require(arguments.toString().length <= maxArgumentsChars) { "Tool arguments exceed the allowed size." }

        return ModelOutput.ToolRequest(
            ToolCallEnvelope(version = version, callId = callId, tool = tool, arguments = arguments)
        )
    }
}
