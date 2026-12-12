package ai.doubleassistant.skills

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SkillRegistryTest {
    private fun skill(version: Int = 1) = SkillDefinition(
        id = "organize_downloads",
        name = "Organize downloads",
        version = version,
        description = "Sort files into reviewed folders",
        steps = listOf(SkillStep("inspect", "file_list", "Inspect candidate files", setOf("directory"))),
    )

    @Test fun proposedSkillIsNotEnabledUntilApproved() {
        val registry = SkillRegistry()
        assertIs<SkillValidation.Valid>(registry.propose(skill()))
        assertTrue(registry.enabled().isEmpty())
        assertTrue(registry.approveAndEnable("organize_downloads"))
        assertEquals(1, registry.enabled().single().version)
    }

    @Test fun rejectsInvalidAndNonIncreasingVersions() {
        val registry = SkillRegistry()
        assertIs<SkillValidation.Invalid>(registry.propose(skill().copy(steps = emptyList())))
        assertIs<SkillValidation.Valid>(registry.propose(skill()))
        assertIs<SkillValidation.Invalid>(registry.propose(skill()))
        assertFalse(registry.approveAndEnable("missing_skill"))
    }

    @Test fun approvedSkillsSurviveRegistryRestart() {
        val file = File(System.getProperty("java.io.tmpdir"), "double-skills-${System.nanoTime()}.properties")
        val first = SkillRegistry(file)
        assertIs<SkillValidation.Valid>(first.propose(skill()))
        assertTrue(first.approveAndEnable("organize_downloads"))
        val reopened = SkillRegistry(file)
        assertEquals(1, reopened.enabled().single().version)
        assertEquals("Inspect candidate files", reopened.get("organize_downloads")!!.steps.single().purpose)
        file.delete()
    }

    @Test fun disabledSkillCannotRemainInEnabledList() {
        val registry = SkillRegistry()
        registry.propose(skill())
        assertTrue(registry.approveAndEnable("organize_downloads"))
        assertTrue(registry.disable("organize_downloads"))
        assertTrue(registry.enabled().isEmpty())
    }
}
