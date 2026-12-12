package ai.doubleassistant.agent

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentRunnerTest {
    @Test
    fun `approved action executes and requires verified output`() = runBlocking {
        var executions = 0
        val action = PlannedAction("a1", "Read a note", "read_note", risk = ActionRisk.REQUIRES_APPROVAL)
        val runner = AgentRunner(
            tools = ToolRegistry(listOf(object : AgentTool {
                override val name = "read_note"
                override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
                    executions++
                    return ToolOutcome.Success("note contents")
                }
            })),
            approvals = ApprovalGate { true },
            verifier = OutputVerifier { _, output -> output == "note contents" },
            journal = NoOpAgentJournal,
        )

        val result = runner.execute(AgentPlan("Read note", listOf(action)))

        assertEquals(RunStatus.COMPLETED, result.status)
        assertEquals(1, executions)
        assertEquals(ReceiptState.VERIFIED, result.receipts.single().state)
    }

    @Test
    fun `denied action never executes`() = runBlocking {
        var executions = 0
        val action = PlannedAction("a1", "Write a file", "write_file", risk = ActionRisk.REQUIRES_APPROVAL)
        val runner = AgentRunner(
            tools = ToolRegistry(listOf(object : AgentTool {
                override val name = "write_file"
                override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
                    executions++
                    return ToolOutcome.Success("written")
                }
            })),
            approvals = ApprovalGate { false },
            verifier = OutputVerifier { _, _ -> true },
            journal = NoOpAgentJournal,
        )

        val result = runner.execute(AgentPlan("Write file", listOf(action)))

        assertEquals(RunStatus.DENIED, result.status)
        assertEquals(0, executions)
        assertEquals(ReceiptState.DENIED, result.receipts.single().state)
    }

    @Test
    fun `tool declared risk cannot be downgraded by planner`() = runBlocking {
        var executions = 0
        var approvalRisk: ActionRisk? = null
        val action = PlannedAction("a1", "Delete files", "delete_files", risk = ActionRisk.SAFE)
        val runner = AgentRunner(
            tools = ToolRegistry(listOf(object : AgentTool {
                override val name = "delete_files"
                override val risk = ActionRisk.REQUIRES_APPROVAL
                override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
                    executions++
                    return ToolOutcome.Success("deleted")
                }
            })),
            approvals = ApprovalGate { requested ->
                approvalRisk = requested.risk
                false
            },
            verifier = OutputVerifier { _, _ -> true },
            journal = NoOpAgentJournal,
        )

        val result = runner.execute(AgentPlan("Delete files", listOf(action)))

        assertEquals(RunStatus.DENIED, result.status)
        assertEquals(0, executions)
        assertEquals(ActionRisk.REQUIRES_APPROVAL, approvalRisk)
    }

    @Test
    fun `unverified output stops the plan`() = runBlocking {
        var secondActionRan = false
        val first = PlannedAction("a1", "Run first", "first")
        val second = PlannedAction("a2", "Run second", "second")
        val runner = AgentRunner(
            tools = ToolRegistry(
                listOf(
                    object : AgentTool {
                        override val name = "first"
                        override val risk = ActionRisk.SAFE
                        override suspend fun execute(arguments: Map<String, Any?>) = ToolOutcome.Success("uncertain")
                    },
                    object : AgentTool {
                        override val name = "second"
                        override val risk = ActionRisk.SAFE
                        override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
                            secondActionRan = true
                            return ToolOutcome.Success("done")
                        }
                    },
                ),
            ),
            approvals = ApprovalGate { true },
            verifier = OutputVerifier { _, output -> output == "verified" },
            journal = NoOpAgentJournal,
        )

        val result = runner.execute(AgentPlan("Two steps", listOf(first, second)))

        assertEquals(RunStatus.FAILED, result.status)
        assertFalse(secondActionRan)
        assertEquals(ReceiptState.UNVERIFIED, result.receipts.single().state)
    }

    @Test
    fun `plan over action budget is rejected before execution`() = runBlocking {
        var executions = 0
        val actions = (1..3).map { PlannedAction("a$it", "Action $it", "safe") }
        val runner = AgentRunner(
            tools = ToolRegistry(listOf(object : AgentTool {
                override val name = "safe"
                override val risk = ActionRisk.SAFE
                override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
                    executions++
                    return ToolOutcome.Success("ok")
                }
            })),
            approvals = ApprovalGate { true },
            verifier = OutputVerifier { _, _ -> true },
            journal = NoOpAgentJournal,
            maxActions = 2,
        )

        val result = runner.execute(AgentPlan("Too long", actions))

        assertEquals(RunStatus.FAILED, result.status)
        assertEquals(0, executions)
        assertTrue(result.reason?.contains("action limit") == true)
    }

    @Test
    fun `run asks planner for a plan before executing`() = runBlocking {
        val runner = AgentRunner(
            tools = ToolRegistry(listOf(object : AgentTool {
                override val name = "clock"
                override val risk = ActionRisk.SAFE
                override suspend fun execute(arguments: Map<String, Any?>) = ToolOutcome.Success("12:00")
            })),
            approvals = ApprovalGate { true },
            verifier = OutputVerifier { _, output -> output == "12:00" },
            journal = NoOpAgentJournal,
        )

        val result = runner.run("What time is it?", AgentPlanner {
            AgentPlan("Read clock", listOf(PlannedAction("a1", "Get time", "clock")))
        })

        assertEquals(RunStatus.COMPLETED, result.status)
    }

    @Test
    fun `journal failure stops subsequent actions and reports failure`() = runBlocking {
        var executions = 0
        val actions = listOf(
            PlannedAction("a1", "First", "safe"),
            PlannedAction("a2", "Second", "safe"),
        )
        val runner = AgentRunner(
            tools = ToolRegistry(listOf(object : AgentTool {
                override val name = "safe"
                override val risk = ActionRisk.SAFE
                override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
                    executions++
                    return ToolOutcome.Success("ok")
                }
            })),
            approvals = ApprovalGate { true },
            verifier = OutputVerifier { _, output -> output == "ok" },
            journal = AgentJournal { error("storage unavailable") },
        )

        val result = runner.execute(AgentPlan("Journal failure", actions))

        assertEquals(RunStatus.FAILED, result.status)
        assertEquals(1, executions)
        assertEquals("Could not save the action receipt", result.reason)
    }

    @Test
    fun `duplicate action identifiers are rejected before any tool runs`() = runBlocking {
        var executions = 0
        val runner = AgentRunner(
            tools = ToolRegistry(listOf(object : AgentTool {
                override val name = "safe"
                override val risk = ActionRisk.SAFE
                override suspend fun execute(arguments: Map<String, Any?>): ToolOutcome {
                    executions++
                    return ToolOutcome.Success("ok")
                }
            })),
            approvals = ApprovalGate { true },
            verifier = OutputVerifier { _, _ -> true },
            journal = NoOpAgentJournal,
        )

        val result = runner.execute(
            AgentPlan(
                "Duplicate ids",
                listOf(
                    PlannedAction("same", "First", "safe"),
                    PlannedAction("same", "Second", "safe"),
                ),
            ),
        )

        assertEquals(RunStatus.FAILED, result.status)
        assertEquals(0, executions)
    }
}
