package ai.doubleassistant.skills

/** A skill is a reviewed workflow description, never arbitrary executable code. */
data class SkillStep(
    val id: String,
    val tool: String,
    val purpose: String,
    val requiredArguments: Set<String>,
)

data class SkillDefinition(
    val id: String,
    val name: String,
    val version: Int,
    val description: String,
    val steps: List<SkillStep>,
    val approved: Boolean = false,
    val enabled: Boolean = false,
)

sealed interface SkillValidation {
    data object Valid : SkillValidation
    data class Invalid(val reasons: List<String>) : SkillValidation
}

object SkillValidator {
    private val idPattern = Regex("[a-z][a-z0-9_-]{2,47}")
    private val toolPattern = Regex("[a-z][a-z0-9_]{1,63}")

    fun validate(skill: SkillDefinition): SkillValidation {
        val errors = mutableListOf<String>()
        if (!idPattern.matches(skill.id)) errors += "Skill id must be 3-48 lowercase characters"
        if (skill.name.isBlank() || skill.name.length > 80) errors += "Skill name is required and limited to 80 characters"
        if (skill.description.isBlank() || skill.description.length > 500) errors += "Skill description is required and limited to 500 characters"
        if (skill.version < 1) errors += "Skill version must be positive"
        if (skill.steps.isEmpty() || skill.steps.size > 24) errors += "A skill must contain 1-24 steps"
        if (skill.steps.map { it.id }.toSet().size != skill.steps.size) errors += "Step ids must be unique"
        skill.steps.forEachIndexed { index, step ->
            if (!step.id.matches(Regex("[a-z][a-z0-9_-]{1,31}"))) errors += "Step ${index + 1} has an invalid id"
            if (!toolPattern.matches(step.tool)) errors += "Step ${index + 1} has an invalid tool name"
            if (step.purpose.isBlank() || step.purpose.length > 160) errors += "Step ${index + 1} needs a concise purpose"
            if (step.requiredArguments.any { !it.matches(Regex("[a-z][a-zA-Z0-9_]{0,47}")) }) errors += "Step ${index + 1} has an invalid argument name"
        }
        return if (errors.isEmpty()) SkillValidation.Valid else SkillValidation.Invalid(errors)
    }
}

/** Registry only activates a skill after explicit approval and validation. */
class SkillRegistry {
    private val skills = linkedMapOf<String, SkillDefinition>()

    @Synchronized
    fun propose(skill: SkillDefinition): SkillValidation {
        val validation = SkillValidator.validate(skill)
        if (validation !is SkillValidation.Valid) return validation
        val current = skills[skill.id]
        if (current != null && skill.version <= current.version) {
            return SkillValidation.Invalid(listOf("A new version must be greater than the installed version"))
        }
        skills[skill.id] = skill.copy(approved = false, enabled = false)
        return SkillValidation.Valid
    }

    @Synchronized
    fun approveAndEnable(id: String): Boolean {
        val current = skills[id] ?: return false
        if (SkillValidator.validate(current) !is SkillValidation.Valid) return false
        skills[id] = current.copy(approved = true, enabled = true)
        return true
    }

    @Synchronized
    fun disable(id: String): Boolean {
        val current = skills[id] ?: return false
        skills[id] = current.copy(enabled = false)
        return true
    }

    @Synchronized
    fun get(id: String): SkillDefinition? = skills[id]

    @Synchronized
    fun enabled(): List<SkillDefinition> = skills.values.filter { it.approved && it.enabled }.toList()

    @Synchronized
    fun all(): List<SkillDefinition> = skills.values.toList()
}
