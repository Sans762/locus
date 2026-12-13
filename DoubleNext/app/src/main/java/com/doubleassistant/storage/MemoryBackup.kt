package com.doubleassistant.storage

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Portable, password-encrypted memory backup.
 * No Android Keystore key is required, so a backup can be restored after reinstall
 * or on another Android device. The passphrase is never persisted by the app.
 */
class MemoryBackup {
    fun encrypt(plainText: String, passphrase: String): ByteArray {
        validatePassphrase(passphrase)
        val plain = plainText.toByteArray(Charsets.UTF_8)
        require(plain.size <= MAX_PLAINTEXT_BYTES) { "Memory data exceeds the 12 MB backup limit." }
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val nonce = ByteArray(GCM_NONCE_BYTES).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(AUTHENTICATED_HEADER)
        val ciphertext = cipher.doFinal(plain)
        val envelope = buildJsonObject {
            put("format", FORMAT)
            put("version", VERSION)
            put("kdf", KDF)
            put("iterations", PBKDF2_ITERATIONS)
            put("salt", Base64.getEncoder().encodeToString(salt))
            put("nonce", Base64.getEncoder().encodeToString(nonce))
            put("ciphertext", Base64.getEncoder().encodeToString(ciphertext))
        }
        return envelope.toString().toByteArray(Charsets.UTF_8).also {
            require(it.size <= MAX_BACKUP_BYTES) { "Encrypted backup exceeds the 17 MB file limit." }
        }
    }

    fun decrypt(payload: ByteArray, passphrase: String): String {
        validatePassphrase(passphrase)
        require(payload.size in 1..MAX_BACKUP_BYTES) { "Invalid backup size." }
        val root = Json.parseToJsonElement(payload.toString(Charsets.UTF_8)) as? JsonObject
            ?: throw IllegalArgumentException("Backup envelope must be a JSON object.")
        fun field(name: String): String = root[name]?.jsonPrimitive?.contentOrNull
            ?: throw IllegalArgumentException("Backup is missing $name.")
        require(field("format") == FORMAT) { "Unsupported backup format." }
        require(field("version").toIntOrNull() == VERSION) { "Unsupported backup version." }
        require(field("kdf") == KDF) { "Unsupported backup key derivation function." }
        require(field("iterations").toIntOrNull() == PBKDF2_ITERATIONS) { "Unsupported backup KDF parameters." }
        val salt = Base64.getDecoder().decode(field("salt"))
        val nonce = Base64.getDecoder().decode(field("nonce"))
        val ciphertext = Base64.getDecoder().decode(field("ciphertext"))
        require(salt.size == SALT_BYTES && nonce.size == GCM_NONCE_BYTES) { "Corrupt backup parameters." }
        require(ciphertext.size in (GCM_TAG_BITS / 8)..(MAX_PLAINTEXT_BYTES + GCM_TAG_BITS / 8)) {
            "Corrupt backup payload."
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(GCM_TAG_BITS, nonce))
        cipher.updateAAD(AUTHENTICATED_HEADER)
        return try {
            cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
        } catch (_: AEADBadTagException) {
            throw IllegalArgumentException("Incorrect passphrase or damaged backup.")
        }
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val passwordChars = passphrase.toCharArray()
        val spec = PBEKeySpec(passwordChars, salt, PBKDF2_ITERATIONS, KEY_BITS)
        passwordChars.fill(0.toChar())
        return try {
            val bytes = SecretKeyFactory.getInstance(KDF).generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun validatePassphrase(passphrase: String) {
        require(passphrase.length in MIN_PASSPHRASE_LENGTH..MAX_PASSPHRASE_LENGTH) {
            "Passphrase must contain 12 to 128 characters."
        }
    }

    companion object {
        private const val FORMAT = "double-memory-portable"
        private const val VERSION = 1
        private const val KDF = "PBKDF2WithHmacSHA256"
        private const val PBKDF2_ITERATIONS = 310_000
        private const val KEY_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val SALT_BYTES = 16
        private const val GCM_NONCE_BYTES = 12
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val MIN_PASSPHRASE_LENGTH = 12
        private const val MAX_PASSPHRASE_LENGTH = 128
        private const val MAX_PLAINTEXT_BYTES = 12 * 1024 * 1024
        const val MAX_BACKUP_BYTES = 17 * 1024 * 1024
        private val random = SecureRandom()
        private val AUTHENTICATED_HEADER =
            "double-memory-portable|1|PBKDF2WithHmacSHA256|310000".toByteArray(Charsets.UTF_8)
    }
}
