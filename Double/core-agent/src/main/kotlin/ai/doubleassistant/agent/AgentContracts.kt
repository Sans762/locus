package ai.doubleassistant.agent

enum class ActionRisk {
    SAFE,
    REQUIRES_APPROVAL,
}

enum class ReceiptState {
    VERIFIED,
    DENIED,
    FAILED,
    UNVERIFIED,
}

enum class RunStatus {
    COMPLETED,
    DENIED,
    FAILED,
}

data class PlannedAction(
    val id: String,
    val description: String,
    val toolName: String,
    val arguments: Map<String, String> = emptyMap(),
    /** A planner may request more caution, but cannot lower a tool's declared risk. */
    val risk: ActionRisk = ActionRisk.SAFE,
)

data class AgentPlan(
    val summary: String,
    val actions: List<PlannedAction>,
)

sealed interface ToolOutcome {
    data class Success(val output: String) : ToolOutcome
    data class Failure(val reason: String) : ToolOutcome
}

data class ActionReceipt(
    val actionId: String,
    val toolName: String,
    val state: ReceiptState,
    val output: String? = null,
    val reason: String? = null,
)

data class AgentRunResult(
    val status: RunStatus,
    val planSummary: String,
    val receipts: List<ActionReceipt>,
    val reason: String? = null,
)

fun interface AgentPlanner {
    suspend fun plan(goal: String): AgentPlan
}

interface AgentTool {
    val name: String

    /** Defaults to approval-required; a tool implementation must explicitly declare itself safe. */
    val risk: ActionRisk
        get() = ActionRisk.REQUIRES_APPROVAL

    suspend fun execute(arguments: Map<String, String>): ToolOutcome
}

fun interface ApprovalGate {
    /** Returns true only after the user explicitly approves this exact action. */
    suspend fun approve(action: PlannedAction): Boolean
}

fun interface OutputVerifier {
    suspend fun verify(action: PlannedAction, output: String): Boolean
}

fun interface AgentJournal {
    suspend fun append(receipt: ActionReceipt)
}

object NoOpAgentJournal : AgentJournal {
    override suspend fun append(receipt: ActionReceipt) = Unit
}
