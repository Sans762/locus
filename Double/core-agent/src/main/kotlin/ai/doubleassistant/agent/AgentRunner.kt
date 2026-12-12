package ai.doubleassistant.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/**
 * Bounded plan -> approve -> execute -> verify loop.
 *
 * A plan can come from a local model's native tool calls or another planner. This module has no
 * Android dependencies. Missing approval, verification or journal dependencies fail closed.
 */
class AgentRunner(
    private val tools: ToolRegistry,
    private val approvals: ApprovalGate,
    private val verifier: OutputVerifier,
    private val journal: AgentJournal,
    private val maxActions: Int = 12,
    private val actionTimeoutMs: Long = 30_000,
) {
    init {
        require(maxActions in 1..64)
        require(actionTimeoutMs in 1..300_000)
    }

    suspend fun run(goal: String, planner: AgentPlanner): AgentRunResult {
        if (goal.isBlank()) return failed("Goal is blank", emptyList())
        val plan = try {
            planner.plan(goal.trim())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return failed("Planning failed: ${error.message ?: "unknown error"}", emptyList())
        }
        return execute(plan)
    }

    /** Executes a validated plan, including one built directly from local model tool calls. */
    suspend fun execute(plan: AgentPlan): AgentRunResult {
        if (plan.actions.size > maxActions) {
            return failed("Plan exceeds the action limit ($maxActions)", emptyList(), plan.summary)
        }
        if (plan.actions.isEmpty()) {
            return failed("Planner returned no executable actions", emptyList(), plan.summary)
        }
        if (plan.actions.any { it.id.isBlank() || it.toolName.isBlank() }) {
            return failed("Plan contains an action without an id or tool name", emptyList(), plan.summary)
        }
        if (plan.actions.map { it.id }.distinct().size != plan.actions.size) {
            return failed("Plan contains duplicate action ids", emptyList(), plan.summary)
        }

        val receipts = mutableListOf<ActionReceipt>()
        for (action in plan.actions) {
            val tool = tools[action.toolName]
                ?: return failed("Unknown tool: ${action.toolName}", receipts, plan.summary)

            // Tool code is authoritative. A model cannot downgrade a dangerous tool by labelling
            // the planned action SAFE. The approval UI receives the elevated risk too.
            val needsApproval = action.risk == ActionRisk.REQUIRES_APPROVAL ||
                tool.risk == ActionRisk.REQUIRES_APPROVAL
            if (needsApproval) {
                val approvalRequest = action.copy(risk = ActionRisk.REQUIRES_APPROVAL)
                val approved = try {
                    approvals.approve(approvalRequest)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    return failed("Approval check failed: ${error.message ?: "unknown error"}", receipts, plan.summary)
                }
                if (!approved) {
                    val receipt = ActionReceipt(
                        actionId = action.id,
                        toolName = action.toolName,
                        state = ReceiptState.DENIED,
                        reason = "User did not approve this action",
                    )
                    if (!record(receipt, receipts)) {
                        return failed("Could not save the action receipt", receipts, plan.summary)
                    }
                    return AgentRunResult(RunStatus.DENIED, plan.summary, receipts.toList(), receipt.reason)
                }
            }

            val outcome = try {
                withTimeout(actionTimeoutMs) { tool.execute(action.arguments) }
            } catch (timeout: TimeoutCancellationException) {
                ToolOutcome.Failure("Tool timed out after ${actionTimeoutMs}ms")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                ToolOutcome.Failure(error.message ?: "Tool execution failed")
            }

            when (outcome) {
                is ToolOutcome.Failure -> {
                    val receipt = ActionReceipt(
                        actionId = action.id,
                        toolName = action.toolName,
                        state = ReceiptState.FAILED,
                        reason = outcome.reason,
                    )
                    if (!record(receipt, receipts)) {
                        return failed("Could not save the action receipt", receipts, plan.summary)
                    }
                    return failed(outcome.reason, receipts, plan.summary)
                }

                is ToolOutcome.Success -> {
                    val verified = try {
                        withTimeout(actionTimeoutMs) { verifier.verify(action, outcome.output) }
                    } catch (timeout: TimeoutCancellationException) {
                        false
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        false
                    }

                    val receipt = ActionReceipt(
                        actionId = action.id,
                        toolName = action.toolName,
                        state = if (verified) ReceiptState.VERIFIED else ReceiptState.UNVERIFIED,
                        output = outcome.output,
                        reason = if (verified) null else "Output could not be verified",
                    )
                    if (!record(receipt, receipts)) {
                        return failed("Could not save the action receipt", receipts, plan.summary)
                    }
                    if (!verified) {
                        return failed("Action output could not be verified", receipts, plan.summary)
                    }
                }
            }
        }

        return AgentRunResult(RunStatus.COMPLETED, plan.summary, receipts.toList())
    }

    private suspend fun record(receipt: ActionReceipt, receipts: MutableList<ActionReceipt>): Boolean {
        receipts += receipt
        return try {
            journal.append(receipt)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun failed(
        reason: String,
        receipts: List<ActionReceipt>,
        summary: String = "",
    ) = AgentRunResult(RunStatus.FAILED, summary, receipts.toList(), reason)
}
