package ai.doubleassistant.agent

import ai.doubleassistant.domain.ActionReceipt
import ai.doubleassistant.domain.AgentAction

fun interface ActionApproval {
    suspend fun approve(action: AgentAction): Boolean
}

interface ActionTool {
    val name: String
    suspend fun execute(arguments: Map<String, String>): String
    suspend fun verify(arguments: Map<String, String>, output: String): Boolean
}

data class AgentOutcome(
    val receipts: List<ActionReceipt>,
    val completed: Boolean,
    val message: String,
)

/** Small fail-closed executor. Planning and model integration are deliberately separate. */
class AgentExecutor(
    tools: List<ActionTool>,
    private val approval: ActionApproval,
    private val maxActions: Int = 8,
) {
    private val toolsByName = tools.associateBy { it.name }

    init {
        require(maxActions in 1..32)
        require(toolsByName.size == tools.size) { "Tool names must be unique" }
    }

    suspend fun execute(actions: List<AgentAction>): AgentOutcome {
        if (actions.size > maxActions) return AgentOutcome(emptyList(), false, "Action limit exceeded")
        val receipts = mutableListOf<ActionReceipt>()
        for (action in actions) {
            val tool = toolsByName[action.tool]
                ?: return AgentOutcome(receipts, false, "Unknown tool: ${action.tool}")
            if (!approval.approve(action)) {
                return AgentOutcome(receipts, false, "Action denied: ${action.id}")
            }
            try {
                val output = tool.execute(action.arguments)
                val verified = tool.verify(action.arguments, output)
                receipts += ActionReceipt(action.id, verified, output, verified)
                if (!verified) return AgentOutcome(receipts, false, "Verification failed: ${action.id}")
            } catch (cancelled: kotlin.coroutines.cancellation.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                return AgentOutcome(receipts, false, error.message ?: "Action failed")
            }
        }
        return AgentOutcome(receipts, true, "All actions verified")
    }
}
