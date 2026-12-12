package ai.doubleassistant.ai

import ai.doubleassistant.agent.CalculatorTool
import ai.doubleassistant.agent.CurrentTimeTool
import ai.doubleassistant.agent.ToolRegistry
import ai.doubleassistant.agent.PlannedAction
import ai.doubleassistant.agent.ToolOutcome
import java.time.OffsetDateTime
import com.google.ai.edge.litertlm.OpenApiTool
import ai.doubleassistant.linux.LinuxWorkspaceRuntime
import kotlinx.coroutines.CancellationException

/**
 * The model receives schemas only. Tool execution is disabled inside LiteRT-LM and is routed through
 * AgentRunner so risk checks, verification and receipts cannot be bypassed.
 */
object LocalToolCatalog {
    val descriptors: List<OpenApiTool> = listOf(
        CalculatorDescriptor(),
        CurrentTimeDescriptor(),
        LinuxShellDescriptor(),
    )

    fun createRegistry(linuxRuntime: LinuxWorkspaceRuntime) = ToolRegistry(
        listOf(
            CalculatorTool(),
            CurrentTimeTool(),
            LinuxShellTool(linuxRuntime),
        ),
    )

    /**
     * Verify built-in tool output against a deterministic re-evaluation or a strict format check.
     * Unknown tools fail closed until they provide a dedicated verifier.
     */
    suspend fun verify(action: PlannedAction, output: String): Boolean = when (action.toolName) {
        "calculator" -> {
            val expected = CalculatorTool().execute(action.arguments)
            expected is ToolOutcome.Success && expected.output == output
        }
        "current_time" -> runCatching {
            val reported = OffsetDateTime.parse(output)
            val driftSeconds = java.time.Duration.between(reported, OffsetDateTime.now()).seconds
            driftSeconds in -10..10
        }.getOrDefault(false)
        "linux_shell" -> output.substringBefore('\n')
            .removePrefix("exit_code=")
            .toIntOrNull() != null
        else -> false
    }

    private class CalculatorDescriptor : OpenApiTool {
        override fun getToolDescriptionJsonString() = """
            {
              "name": "calculator",
              "description": "Evaluate a basic arithmetic expression. Supports +, -, *, / and parentheses. Do not use for code execution.",
              "parameters": {
                "type": "object",
                "properties": {
                  "expression": {
                    "type": "string",
                    "description": "A mathematical expression, for example (12 + 8) * 3"
                  }
                },
                "required": ["expression"]
              }
            }
        """.trimIndent()

        override fun execute(paramsJsonString: String): String =
            error("Automatic tool execution is disabled; route calls through AgentRunner")
    }

    private class LinuxShellDescriptor : OpenApiTool {
        override fun getToolDescriptionJsonString() = """
            {
              "name": "linux_shell",
              "description": "Run one shell command in the user on-device Alpine Linux ARM64 workspace. Use this for Linux files, scripts, coding, package management and command-line tools. Every command requires explicit user approval. Do not claim the command ran until a result is returned.",
              "parameters": {
                "type": "object",
                "properties": {
                  "command": {
                    "type": "string",
                    "description": "A shell command to run inside the app-private Alpine Linux workspace."
                  }
                },
                "required": ["command"]
              }
            }
        """.trimIndent()

        override fun execute(paramsJsonString: String): String =
            error("Automatic tool execution is disabled; route calls through AgentRunner")
    }

    private class LinuxShellTool(
        private val runtime: LinuxWorkspaceRuntime,
    ) : ai.doubleassistant.agent.AgentTool {
        override val name = "linux_shell"
        override val risk = ai.doubleassistant.agent.ActionRisk.REQUIRES_APPROVAL

        override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
            val command = arguments["command"] as? String
                ?: return ToolOutcome.Failure("Missing Linux command")
            if (!runtime.isInstalled()) {
                return ToolOutcome.Failure("Alpine Linux is not installed. Ask the user to install Linux from the workspace screen first.")
            }
            return try {
                val result = runtime.runCommand(command)
                ToolOutcome.Success("exit_code=${result.exitCode}\n${result.output.takeLast(12_000)}")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                ToolOutcome.Failure(error.message ?: "Linux command failed to start")
            }
        }
    }
    private class CurrentTimeDescriptor : OpenApiTool {
        override fun getToolDescriptionJsonString() = """
            {
              "name": "current_time",
              "description": "Get the current local date and time on this device.",
              "parameters": {
                "type": "object",
                "properties": {}
              }
            }
        """.trimIndent()

        override fun execute(paramsJsonString: String): String =
            error("Automatic tool execution is disabled; route calls through AgentRunner")
    }
}
