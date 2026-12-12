package ai.doubleassistant.agent

import ai.doubleassistant.domain.ActionRisk
import ai.doubleassistant.domain.AgentAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class AgentPlanningTest {
    private fun action(id: String = "step_1") =
        AgentAction(id, "echo", "Echo a value", mapOf("value" to "ok"), ActionRisk.SAFE)

    @Test fun coordinatorPlansThenExecutesAndVerifies() = runBlocking {
        var planned = false
        var verified = false
        val tool = object : ActionTool {
            override val name = "echo"
            override suspend fun execute(arguments: Map<String, String>) = arguments.getValue("value")
            override suspend fun verify(arguments: Map<String, String>, output: String): Boolean {
                verified = output == "ok"
                return verified
            }
        }
        val coordinator = AgentCoordinator(
            AgentPlanner { request ->
                planned = request == "do a test"
                AgentPlan("test", "single safe action", listOf(action()))
            },
            AgentExecutor(listOf(tool), ActionApproval { true }),
        )
        val result = coordinator.run("do a test")
        assertTrue(planned)
        assertTrue(verified)
        assertTrue(result.outcome.completed)
        assertEquals("test", result.plan?.objective)
    }

    @Test fun invalidPlanNeverExecutesActions() = runBlocking {
        var executed = false
        val tool = object : ActionTool {
            override val name = "echo"
            override suspend fun execute(arguments: Map<String, String>): String {
                executed = true
                return "bad"
            }
            override suspend fun verify(arguments: Map<String, String>, output: String) = true
        }
        val coordinator = AgentCoordinator(
            AgentPlanner { AgentPlan("invalid", "", listOf(action("same"), action("same"))) },
            AgentExecutor(listOf(tool), ActionApproval { true }),
        )
        val result = coordinator.run("test")
        assertFalse(result.outcome.completed)
        assertFalse(executed)
    }

    @Test fun blankRequestIsRejectedBeforePlanner() = runBlocking {
        var called = false
        val coordinator = AgentCoordinator(
            AgentPlanner { called = true; AgentPlan("unused", "", listOf(action())) },
            AgentExecutor(emptyList(), ActionApproval { true }),
        )
        val result = coordinator.run(" ")
        assertFalse(called)
        assertNull(result.plan)
    }
}
