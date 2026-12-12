package ai.doubleassistant.domain

/** Stable domain contracts shared by the local agent, memory and workspace. */
enum class TaskPhase { QUEUED, PLANNING, AWAITING_APPROVAL, EXECUTING, VERIFYING, COMPLETED, FAILED, CANCELLED }
enum class PermissionLevel { READ_ONLY, USER_APPROVED, PRIVILEGED }

data class TaskStep(
    val id: String,
    val title: String,
    val tool: String,
    val arguments: Map<String, String> = emptyMap(),
    val permission: PermissionLevel = PermissionLevel.READ_ONLY,
)

data class TaskSnapshot(
    val id: String,
    val goal: String,
    val phase: TaskPhase,
    val steps: List<TaskStep>,
    val completedStepIds: Set<String> = emptySet(),
    val failure: String? = null,
) {
    init {
        require(id.isNotBlank())
        require(goal.isNotBlank())
        require(steps.map { it.id }.distinct().size == steps.size)
        require(completedStepIds.all { id -> steps.any { it.id == id } })
    }
}
