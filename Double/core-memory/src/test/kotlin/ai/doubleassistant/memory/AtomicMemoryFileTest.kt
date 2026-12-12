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

    @Test fun roundTripsTabsNewlinesAndThaiText() {
        val dir = Files.createTempDirectory("double-memory-utf8").toFile()
        val store = AtomicMemoryFile(dir.resolve("memory.dbtxt"))
        val record = MemoryRecord(
            id = "thai-1",
            kind = MemoryKind.LESSON,
            key = "รูปแบบ\tข้อมูล",
            value = "ภาษาไทย\nบรรทัดที่สอง — Double",
            createdAtEpochMs = 100,
        )

        store.put(record)

        assertEquals(listOf(record), store.all())
    }

    @Test fun rejectsCorruptBackupWithoutChangingExistingMemory() {
        val dir = Files.createTempDirectory("double-memory-corrupt").toFile()
        val live = AtomicMemoryFile(dir.resolve("memory.dbtxt"))
        val original = MemoryRecord("safe", MemoryKind.FACT, "state", "intact", 1)
        live.put(original)
        val corrupt = dir.resolve("corrupt.doublemem")
        corrupt.writeText("DOUBLE_MEMORY_V1\nnot-a-valid-record\n")

        try {
            live.importFrom(corrupt, replace = true)
            fail("Corrupt backup must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected: a failed import must not replace the live store.
        }

        assertEquals(listOf(original), live.all())
    }

    @Test fun mergeImportLetsImportedRecordReplaceSameId() {
        val dir = Files.createTempDirectory("double-memory-merge").toFile()
        val live = AtomicMemoryFile(dir.resolve("memory.dbtxt"))
        val backupStore = AtomicMemoryFile(dir.resolve("backup-source.dbtxt"))
        live.put(MemoryRecord("same", MemoryKind.FACT, "source", "old", 1))
        backupStore.put(MemoryRecord("same", MemoryKind.FACT, "source", "new", 2))
        backupStore.put(MemoryRecord("extra", MemoryKind.PROJECT, "project", "Double", 3))
        val backup = dir.resolve("backup.doublemem")
        backupStore.exportTo(backup)

        live.importFrom(backup)

        assertEquals(setOf("new", "Double"), live.all().map { it.value }.toSet())
    }

    @Test fun encryptedBackupRestoresRecordsAndRejectsWrongPassphrase() {
        val dir = Files.createTempDirectory("double-memory-encrypted").toFile()
        val live = AtomicMemoryFile(dir.resolve("live.dbtxt"))
        val original = MemoryRecord("private", MemoryKind.PROJECT, "project", "ข้อมูลส่วนตัว", 10)
        live.put(original)
        val backup = dir.resolve("memory.doublemem")
        val passphrase = "correct horse battery".toCharArray()

        live.exportEncryptedTo(backup, passphrase)
        live.clear()
        live.importEncryptedFrom(backup, passphrase, replace = true)

        assertEquals(listOf(original), live.all())

        live.clear()
        try {
            live.importEncryptedFrom(backup, "wrong passphrase here".toCharArray(), replace = true)
            fail("Wrong passphrase must be rejected")
        } catch (_: IllegalArgumentException) {
            // A failed restore must not change the current store.
        }
        assertTrue(live.all().isEmpty())
    }
}
