package ai.doubleassistant.memory

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.fail
import org.junit.Test

class EncryptedMemoryBackupTest {
    @Test
    fun `encrypted backup round trips UTF8 memory data`() {
        val plain = "ภาษาไทย\nDouble memory — project note".toByteArray(Charsets.UTF_8)
        val passphrase = "correct horse battery".toCharArray()

        val encrypted = EncryptedMemoryBackup.encrypt(plain, passphrase)
        val restored = EncryptedMemoryBackup.decrypt(encrypted, passphrase)

        assertArrayEquals(plain, restored)
        assertNotEquals(String(plain, Charsets.UTF_8), String(encrypted, Charsets.UTF_8))
    }

    @Test
    fun `wrong passphrase is rejected`() {
        val encrypted = EncryptedMemoryBackup.encrypt(
            "private memory".toByteArray(),
            "correct horse battery".toCharArray(),
        )

        try {
            EncryptedMemoryBackup.decrypt(encrypted, "wrong passphrase here".toCharArray())
            fail("Wrong passphrase must not decrypt the backup")
        } catch (_: IllegalArgumentException) {
            // Expected authentication failure.
        }
    }

    @Test
    fun `tampered backup is rejected`() {
        val encrypted = EncryptedMemoryBackup.encrypt(
            "private memory".toByteArray(),
            "correct horse battery".toCharArray(),
        )
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()

        try {
            EncryptedMemoryBackup.decrypt(encrypted, "correct horse battery".toCharArray())
            fail("Modified ciphertext must not decrypt")
        } catch (_: IllegalArgumentException) {
            // Expected authentication failure.
        }
    }

    @Test
    fun `weak passphrases are rejected`() {
        try {
            EncryptedMemoryBackup.encrypt(byteArrayOf(1, 2, 3), "short".toCharArray())
            fail("Short passphrase must be rejected")
        } catch (_: IllegalArgumentException) {
            // Expected validation failure.
        }
    }
}
