package dev.locus.core.agent.home

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** A bounded, inspectable record of a skill being used on a real task. */
@Serializable
data class SkillEvidence(
    val task: String,
    val outcome: SkillOutcome,
    val verification: String,
    val skill: String? = null,
    val artifact: String? = null,
    val recordedAt: Long,
)

@Serializable
enum class SkillOutcome { VERIFIED_SUCCESS, FAILURE, PARTIAL }

/**
 * Persistent evidence ledger for improving reusable skills. It never activates or edits a skill:
 * evidence is only a signal for the agent and the user to review. Stored in agent-home so normal
 * backup/restore carries it with the user's memories and skills.
 */
class SkillLearningStore(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Synchronized
    fun record(
        task: String,
        outcome: SkillOutcome,
        verification: String,
        skill: String? = null,
        artifact: String? = null,
    ): SkillEvidence {
        require(task.isNotBlank() && task.length <= 500) { "Task must be 1–500 characters." }
        require(verification.isNotBlank() && verification.length <= 1200) { "Verification evidence must be 1–1200 characters." }
        require(skill == null || SKILL_NAME.matches(skill)) { "Skill name must use lowercase letters, digits and single hyphens." }
        require(artifact == null || artifact.length <= 500) { "Artifact reference is too long." }
        val entry = SkillEvidence(task.trim(), outcome, verification.trim(), skill, artifact?.trim()?.takeIf { it.isNotEmpty() }, clock())
        val next = (readAll() + entry).takeLast(MAX_ENTRIES)
        write(next)
        return entry
    }

    @Synchronized
    fun all(): List<SkillEvidence> = readAll()

    @Synchronized
    fun report(skill: String? = null): String {
        val entries = readAll().filter { skill == null || it.skill == skill }
        if (entries.isEmpty()) return if (skill == null) "No skill evidence has been recorded yet." else "No evidence for skill '$skill' yet."
        val successes = entries.count { it.outcome == SkillOutcome.VERIFIED_SUCCESS }
        val failures = entries.count { it.outcome == SkillOutcome.FAILURE }
        val partial = entries.count { it.outcome == SkillOutcome.PARTIAL }
        return buildString {
            append("Evidence records: ${entries.size}; verified successes: $successes; failures: $failures; partial: $partial.\n")
            entries.takeLast(REPORT_LIMIT).asReversed().forEach { e ->
                append("- ").append(e.outcome.name).append(" | ")
                    .append(e.skill ?: "unassigned skill").append(" | ").append(e.task)
                    .append(" | verification: ").append(e.verification)
                e.artifact?.let { append(" | artifact: ").append(it) }
                append('\n')
            }
            append("Evidence is advisory, not proof of general competence. A skill is not promoted or changed automatically.")
        }
    }

    private fun readAll(): List<SkillEvidence> {
        if (!file.isFile) return emptyList()
        // Do not silently treat a corrupt ledger as empty: that could overwrite recoverable evidence.
        return json.decodeFromString<List<SkillEvidence>>(file.readText()).takeLast(MAX_ENTRIES)
    }

    private fun write(entries: List<SkillEvidence>) {
        val parent = file.parentFile ?: throw IllegalStateException("Skill evidence has no parent directory.")
        parent.mkdirs()
        val temp = File(parent, "${file.name}.tmp")
        temp.writeText(json.encodeToString(entries))
        try {
            java.nio.file.Files.move(
                temp.toPath(), file.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            java.nio.file.Files.move(temp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    private companion object {
        const val MAX_ENTRIES = 200
        const val REPORT_LIMIT = 12
        val SKILL_NAME = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    }
}
