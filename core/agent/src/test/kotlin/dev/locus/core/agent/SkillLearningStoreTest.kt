package dev.locus.core.agent

import dev.locus.core.agent.home.SkillLearningStore
import dev.locus.core.agent.home.SkillOutcome
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SkillLearningStoreTest {
    private val dir = Files.createTempDirectory("skill-learning").toFile()
    private val file = dir.resolve("skill-learning.json")
    private val store = SkillLearningStore(file) { 1234L }

    @AfterTest
    fun cleanup() { dir.deleteRecursively() }

    @Test
    fun `records evidence and restores it from disk`() {
        store.record("Build Android app", SkillOutcome.VERIFIED_SUCCESS, "gradlew assembleDebug: BUILD SUCCESSFUL", "android-build", "app-debug.apk")
        store.record("Fix Gradle failure", SkillOutcome.FAILURE, "test task failed: unresolved symbol", "android-build")

        val restored = SkillLearningStore(file) { 9999L }
        assertEquals(2, restored.all().size)
        assertEquals(1234L, restored.all().first().recordedAt)
        assertTrue("verified successes: 1" in restored.report("android-build"))
        assertTrue("failures: 1" in restored.report("android-build"))
        assertTrue("BUILD SUCCESSFUL" in restored.report("android-build"))
        assertTrue("no skill was changed" !in restored.report("android-build"))
    }

    @Test
    fun `requires concrete verification and validates skill names`() {
        assertFailsWith<IllegalArgumentException> { store.record("Task", SkillOutcome.VERIFIED_SUCCESS, "") }
        assertFailsWith<IllegalArgumentException> { store.record("Task", SkillOutcome.VERIFIED_SUCCESS, "passed", "../unsafe") }
        assertFailsWith<IllegalArgumentException> { store.record("", SkillOutcome.FAILURE, "error output") }
    }

    @Test
    fun `bounds retained evidence and reports empty state`() {
        assertEquals("No skill evidence has been recorded yet.", store.report())
        repeat(205) { store.record("Task $it", SkillOutcome.PARTIAL, "not finished") }
        assertEquals(200, store.all().size)
        assertEquals("Task 5", store.all().first().task)
    }
    @Test
    fun `corrupt ledger is not silently overwritten`() {
        file.writeText("not valid json")
        assertFailsWith<Exception> { store.record("Task", SkillOutcome.VERIFIED_SUCCESS, "passed") }
        assertEquals("not valid json", file.readText())
    }
}
