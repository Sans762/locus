package ai.doubleassistant.agent

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class BuiltinToolsTest {
    @Test
    fun `calculator respects operator precedence and parentheses`() = runBlocking {
        val tool = CalculatorTool()

        val precedence = tool.execute(mapOf("expression" to "2 + 3 * 4"))
        val parentheses = tool.execute(mapOf("expression" to "(2 + 3) * 4"))
        val negative = tool.execute(mapOf("expression" to "-5 + 2"))

        assertEquals(ToolOutcome.Success("14"), precedence)
        assertEquals(ToolOutcome.Success("20"), parentheses)
        assertEquals(ToolOutcome.Success("-3"), negative)
    }

    @Test
    fun `calculator rejects invalid input and division by zero`() = runBlocking {
        val tool = CalculatorTool()

        val zero = tool.execute(mapOf("expression" to "12 / (3 - 3)"))
        val code = tool.execute(mapOf("expression" to "1 + 2; throw Exception()"))
        val missing = tool.execute(emptyMap())

        assertEquals(true, zero is ToolOutcome.Failure)
        assertEquals(true, code is ToolOutcome.Failure)
        assertEquals(true, missing is ToolOutcome.Failure)
    }

    @Test
    fun `built in tools are marked safe but still use the registry policy`() {
        assertEquals(ActionRisk.SAFE, CalculatorTool().risk)
        assertEquals(ActionRisk.SAFE, CurrentTimeTool().risk)
    }
}
