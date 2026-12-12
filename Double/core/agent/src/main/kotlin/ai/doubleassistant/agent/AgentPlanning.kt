package ai.doubleassistant.agent

import ai.doubleassistant.domain.AgentAction

data class AgentPlan(
    val objective: String,
    val rationale: String,
    val actions: List<AgentAction>,
)

fun interface AgentPlanner {
    suspend fun createPlan(request: String): AgentPlan
}

sealed interface PlanValidation {
    data object Valid : PlanValidation
    data class Invalid(val reason: String) : PlanValidation
}

object AgentPlanValidator {
    fun validate(plan: AgentPlan, maxActions: Int = 8): PlanValidation {
        if (plan.objective.isBlank() || plan.objective.length > 500) {
            return PlanValidation.Invalid("Plan objective is missing or too long")
        }
        if (plan.rationale.length > 1200) return PlanValidation.Invalid("Plan rationale is too long")
        if (plan.actions.isEmpty()) return PlanValidation.Invalid("Plan contains no actions")
        if (plan.actions.size > maxActions) return PlanValidation.Invalid("Plan exceeds action limit")
        if (plan.actions.map { it.id }.toSet().size != plan.actions.size) {
            return PlanValidation.Invalid("Action identifiers must be unique")
        }
        return PlanValidation.Valid
    }
}

data class AgentRunResult(
    val plan: AgentPlan?,
    val outcome: AgentOutcome,
)

class AgentCoordinator(
    private val planner: AgentPlanner,
    private val executor: AgentExecutor,
    private val maxActions: Int = 8,
) {
    suspend fun run(request: String): AgentRunResult {
        if (request.isBlank() || request.length > 4000) {
            return AgentRunResult(null, AgentOutcome(emptyList(), false, "Request is empty or too long"))
        }
        val plan = try {
            planner.createPlan(request)
        } catch (cancelled: kotlin.coroutines.cancellation.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return AgentRunResult(null, AgentOutcome(emptyList(), false, error.message ?: "Planning failed"))
        }
        val validation = AgentPlanValidator.validate(plan, maxActions)
        if (validation is PlanValidation.Invalid) {
            return AgentRunResult(plan, AgentOutcome(emptyList(), false, validation.reason))
        }
        return AgentRunResult(plan, executor.execute(plan.actions))
    }
}
