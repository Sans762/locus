package ai.doubleassistant.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskTest {
    @Test fun snapshotKeepsProgressAndPhase() {
        val step = TaskStep("s1", "Read project", "workspace.read")
        val task = TaskSnapshot("t1", "Inspect project", TaskPhase.EXECUTING, listOf(step), setOf("s1"))
        assertEquals(TaskPhase.EXECUTING, task.phase)
        assertEquals(setOf("s1"), task.completedStepIds)
    }
}
