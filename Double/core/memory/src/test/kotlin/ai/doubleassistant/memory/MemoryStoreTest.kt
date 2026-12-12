package ai.doubleassistant.memory

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MemoryStoreTest {
    private fun tempFile(name: String) = File(System.getProperty("java.io.tmpdir"), "double-$name-${System.nanoTime()}.properties")

    @Test fun persistsSearchesAndDeletesRecords() {
        val file = tempFile("memory")
        val first = MemoryStore(file)
        val saved = first.put("preference", "ตอบภาษาไทย", 10L)
        val reopened = MemoryStore(file)
        assertEquals(saved, reopened.all().single())
        assertEquals(saved, reopened.search("ภาษาไทย").single())
        assertTrue(reopened.delete(saved.id))
        assertFalse(reopened.delete(saved.id))
        assertTrue(reopened.all().isEmpty())
        file.delete()
    }

    @Test fun exportsAndImportsPortableMemory() {
        val sourceFile = tempFile("source")
        val backupFile = tempFile("backup")
        val restoredFile = tempFile("restored")
        val source = MemoryStore(sourceFile)
        source.put("project", "Double runs on phone", 20L)
        source.exportTo(backupFile)
        MemoryStore(restoredFile).importFrom(backupFile, replace = true)
        assertEquals("Double runs on phone", MemoryStore(restoredFile).all().single().content)
        sourceFile.delete(); backupFile.delete(); restoredFile.delete()
    }
}
