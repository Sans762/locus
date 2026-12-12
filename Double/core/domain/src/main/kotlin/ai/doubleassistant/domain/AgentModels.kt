package ai.doubleassistant.domain

enum class ActionRisk { SAFE, SENSITIVE, DESTRUCTIVE }

data class AgentAction(
    val id: String,
    val tool: String,
    val summary: String,
    val arguments: Map<String, String>,
    val risk: ActionRisk,
) {
    init {
        require(id.isNotBlank())
        require(tool.matches(Regex("[a-z][a-z0-9_]{1,63}")))
        require(summary.isNotBlank())
    }
}

data class ActionReceipt(
    val actionId: String,
    val succeeded: Boolean,
    val output: String,
    val verified: Boolean,
)

enum class AgentPhase { IDLE, PLANNING, AWAITING_APPROVAL, EXECUTING, VERIFYING, COMPLETED, FAILED, CANCELLED }
