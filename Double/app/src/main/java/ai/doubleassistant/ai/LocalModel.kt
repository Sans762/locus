package ai.doubleassistant.ai

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.security.MessageDigest

object LocalModel {
    const val FILE_NAME = "gemma-4-E2B-it.litertlm"
    const val MODEL_URL =
        "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm?download=true"

    const val EXPECTED_SIZE_BYTES = 2_588_147_712L
    const val EXPECTED_SHA256 = "181938105e0eefd105961417e8da75903eacda102c4fce9ce90f50b97139a63c"

    fun file(context: Context): File {
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads").apply { mkdirs() }
        return File(directory, FILE_NAME)
    }

    private fun marker(context: Context) = File(file(context).parentFile, "$FILE_NAME.sha256")

    /** A model is trusted only after full SHA-256 verification and exact-size validation. */
    fun isInstalled(context: Context): Boolean {
        val model = file(context)
        return model.isFile &&
            model.length() == EXPECTED_SIZE_BYTES &&
            runCatching { marker(context).readText().trim() == EXPECTED_SHA256 }.getOrDefault(false)
    }

    /** Hashes the completed multi-gigabyte download off the main thread. */
    suspend fun verify(context: Context): Boolean = withContext(Dispatchers.IO) {
        val model = file(context)
        val hashMarker = marker(context)
        if (!model.isFile || model.length() != EXPECTED_SIZE_BYTES) {
            hashMarker.delete()
            return@withContext false
        }

        val digest = MessageDigest.getInstance("SHA-256")
        BufferedInputStream(model.inputStream()).use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (actual != EXPECTED_SHA256) {
            model.delete()
            hashMarker.delete()
            return@withContext false
        }

        val temporary = File(hashMarker.parentFile, hashMarker.name + ".tmp")
        temporary.writeText(EXPECTED_SHA256)
        if (!temporary.renameTo(hashMarker)) {
            temporary.delete()
            hashMarker.writeText(EXPECTED_SHA256)
        }
        true
    }
}
