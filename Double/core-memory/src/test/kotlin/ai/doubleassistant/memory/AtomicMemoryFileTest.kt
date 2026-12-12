package ai.doubleassistant.memory

import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class AtomicMemoryFileTest {
    @Test fun persistsUpdatesDeletesAndRestores() {
        val dir = Files.createTempDirectory("double-memory").toFile()
        val file = AtomicMemoryFile(dir.resolve("memory.dbtxt"))
        val first = MemoryRecord("m1", MemoryKind.PREFERENCE, "language", "Thai", 10)
        file.put(first)
        file.put(first.copy(value = "Thai first", updatedAtEpochMs = 11))
        assertEquals("Thai first", file.all().single().value)
        val backup = dir.resolve("backup.doublemem")
        file.exportTo(backup)
        file.clear()
        assertTrue(file.all().isEmpty())
        file.importFrom(backup)
        assertEquals(first.copy(value = "Thai first", updatedAtEpochMs = 11), file.all().single())
        assertTrue(file.delete("m1"))
        assertFalse(file.delete("missing"))
    }
}
