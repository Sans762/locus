package com.doubleassistant.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class MemoryBackupTest {
    private val backup = MemoryBackup()
    private val passphrase = "correct horse battery staple"

    @Test fun portableBackupRoundTripsAcrossInstances() {
        val plain = """{"schema":"double.memory","version":1,"memories":[{"title":"Double","content":"Local first"}]}"""
        val encrypted = backup.encrypt(plain, passphrase)
        assertEquals(plain, MemoryBackup().decrypt(encrypted, passphrase))
    }

    @Test fun wrongPassphraseCannotDecrypt() {
        val encrypted = backup.encrypt("private memory", passphrase)
        assertThrows(IllegalArgumentException::class.java) {
            backup.decrypt(encrypted, "incorrect passphrase")
        }
    }

    @Test fun tamperedCiphertextIsRejected() {
        val encrypted = backup.encrypt("private memory", passphrase)
        val tampered = encrypted.copyOf()
        tampered[tampered.lastIndex - 3] = if (tampered[tampered.lastIndex - 3].toInt() == 65) 66 else 65
        assertThrows(Exception::class.java) {
            backup.decrypt(tampered, passphrase)
        }
    }

    @Test fun shortPassphraseIsRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            backup.encrypt("data", "too-short")
        }
    }
}
