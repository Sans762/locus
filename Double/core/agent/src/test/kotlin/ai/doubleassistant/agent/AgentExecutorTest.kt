package ai.doubleassistant.agent

import ai.doubleassistant.domain.ActionRisk
import ai.doubleassistant.domain.AgentAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking

class AgentExecutorTest {
    private fun action(tool: String = "echo") =
        AgentAction("a1", tool, "Echo test", emptyMap(), ActionRisk.SAFE)

    @Test fun unknownToolFailsClosed() = runBlocking {
        val executor = AgentExecutor(emptyList(), ActionApproval { true })
        val result = executor.execute(listOf(action("missing")))
        assertFalse(result.completed)
        assertEquals("Unknown tool: missing", result.message)
    }

    @Test fun deniedActionNeverExecutes() = runBlocking {
        var executed = false
        val tool = object : ActionTool {
            override val name = "echo"
            override suspend fun execute(arguments: Map<String, String>): String {
                executed = true
                return "ok"
            }
            override suspend fun verify(arguments: Map<String, String>, output: String) = true
        }
        val result = AgentExecutor(listOf(tool), ActionApproval { false }).execute(listOf(action()))
        assertFalse(result.completed)
        assertFalse(executed)
    }

    @Test fun successRequiresIndependentVerification() = runBlocking {
        val tool = object : ActionTool {
            override val name = "echo"
            override suspend fun execute(arguments: Map<String, String>) = "done"
            override suspend fun verify(arguments: Map<String, String>, output: String) = false
        }
        val result = AgentExecutor(listOf(tool), ActionApproval { true }).execute(listOf(action()))
        assertFalse(result.completed)
        assertFalse(result.receipts.single().verified)
    }
}
