package ai.doubleassistant.memory

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets.UTF_8
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Passphrase-encrypted portable backup envelope.
 *
 * Format: magic header || 16-byte random salt || 12-byte random GCM nonce || AES-GCM ciphertext.
 * The header is authenticated as AAD. The passphrase is never persisted.
 */
object EncryptedMemoryBackup {
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val MAX_INPUT_BYTES = 32 * 1024 * 1024
    private val magic = "DOUBLE_MEMORY_BACKUP_V1\n".toByteArray(UTF_8)
    private val random = SecureRandom()

    fun encrypt(plainText: ByteArray, passphrase: CharArray): ByteArray {
        require(plainText.size <= MAX_INPUT_BYTES) { "Memory backup is too large" }
        validatePassphrase(passphrase)
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(NONCE_BYTES).also(random::nextBytes)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(magic)
        val encrypted = cipher.doFinal(plainText)
        return ByteArrayOutputStream(magic.size + salt.size + nonce.size + encrypted.size).use { output ->
            output.write(magic)
            output.write(salt)
            output.write(nonce)
            output.write(encrypted)
            output.toByteArray()
        }
    }

    fun decrypt(backup: ByteArray, passphrase: CharArray): ByteArray {
        validatePassphrase(passphrase)
        require(backup.size <= MAX_INPUT_BYTES + 128) { "Memory backup is too large" }
        require(backup.size >= magic.size + SALT_BYTES + NONCE_BYTES + 16) {
            "Memory backup is truncated"
        }
        require(backup.copyOfRange(0, magic.size).contentEquals(magic)) {
            "Unsupported memory backup format"
        }
        val saltStart = magic.size
        val nonceStart = saltStart + SALT_BYTES
        val encryptedStart = nonceStart + NONCE_BYTES
        val salt = backup.copyOfRange(saltStart, nonceStart)
        val nonce = backup.copyOfRange(nonceStart, encryptedStart)
        val encrypted = backup.copyOfRange(encryptedStart, backup.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(magic)
        return try {
            cipher.doFinal(encrypted)
        } catch (error: AEADBadTagException) {
            throw IllegalArgumentException("Wrong passphrase or corrupted backup", error)
        }
    }

    private fun validatePassphrase(passphrase: CharArray) {
        require(passphrase.size >= 12) { "Passphrase must contain at least 12 characters" }
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, ITERATIONS, KEY_BITS)
        return try {
            val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
            try {
                SecretKeySpec(encoded, "AES")
            } finally {
                encoded.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }
}
