package ai.doubleassistant.ai

import ai.doubleassistant.agent.CalculatorTool
import ai.doubleassistant.agent.CurrentTimeTool
import ai.doubleassistant.agent.ToolRegistry
import com.google.ai.edge.litertlm.OpenApiTool

/**
 * The model receives schemas only. Tool execution is disabled inside LiteRT-LM and is routed through
 * AgentRunner so risk checks, verification and receipts cannot be bypassed.
 */
object LocalToolCatalog {
    val descriptors: List<OpenApiTool> = listOf(
        CalculatorDescriptor(),
        CurrentTimeDescriptor(),
    )

    fun createRegistry() = ToolRegistry(
        listOf(
            CalculatorTool(),
            CurrentTimeTool(),
        ),
    )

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
