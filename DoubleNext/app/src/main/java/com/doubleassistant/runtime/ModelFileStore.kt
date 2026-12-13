package com.doubleassistant.runtime

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

data class ModelDescriptor(
    val displayName: String,
    val path: String,
    val sizeBytes: Long,
    val sha256: String
)

class ModelFileStore(context: Context) {
    private val app = context.applicationContext
    private val modelDir = File(app.filesDir, "models").apply { mkdirs() }
    private val prefs = app.getSharedPreferences("double_model_store", Context.MODE_PRIVATE)

    fun active(): ModelDescriptor? {
        val path = prefs.getString(KEY_PATH, null) ?: return null
        val file = File(path)
        if (!file.isFile || !file.name.endsWith(".gguf", ignoreCase = true)) return null
        return ModelDescriptor(
            displayName = prefs.getString(KEY_NAME, file.name) ?: file.name,
            path = file.absolutePath,
            sizeBytes = file.length(),
            sha256 = prefs.getString(KEY_HASH, "") ?: ""
        )
    }

    suspend fun importModel(uri: Uri): ModelDescriptor = withContext(Dispatchers.IO) {
        val metadata = app.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null, null, null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) null else {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
                name to size
            }
        }
        val displayName = (metadata?.first ?: uri.lastPathSegment ?: "local-model.gguf")
            .substringAfterLast('/')
            .take(160)
        require(ModelFilePolicy.isSupportedFile(displayName)) {
            "Choose a GGUF model file."
        }
        val expectedSize = metadata?.second ?: -1L
        ModelFilePolicy.requireReportedSize(expectedSize)
        val reserveBytes = ModelFilePolicy.MIN_FREE_BYTES_AFTER_IMPORT
        if (expectedSize > 0) {
            require(StatFs(modelDir.absolutePath).availableBytes >= expectedSize + reserveBytes) {
                "Not enough free storage. Keep at least 384 MB free after importing the model."
            }
        }

        val temporary = File(modelDir, "import-" + System.nanoTime() + ".tmp")
        val digest = MessageDigest.getInstance("SHA-256")
        var copied = 0L
        try {
            val source = app.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Could not open the selected model file.")
            source.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= ModelFilePolicy.MAX_MODEL_BYTES) { "Model file exceeds the 8 GB import limit." }
                        require(StatFs(modelDir.absolutePath).availableBytes >= reserveBytes) {
                            "Import stopped to preserve free storage."
                        }
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }
            ModelFilePolicy.requireCopiedSize(copied)
            if (expectedSize > 0) require(copied == expectedSize) { "Model file size changed during import." }
            val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
            val expectedHash = ModelFilePolicy.expectedSha256For(displayName)
            if (expectedHash != null) require(hash.equals(expectedHash, ignoreCase = true)) { "Qwen3.5 model checksum mismatch. The file may be incomplete or altered." }
            val destination = File(modelDir, hash + ".gguf")
            if (destination.exists()) {
                temporary.delete()
            } else {
                check(temporary.renameTo(destination)) { "Could not finalize the imported model file." }
            }
            prefs.edit()
                .putString(KEY_PATH, destination.absolutePath)
                .putString(KEY_NAME, displayName)
                .putString(KEY_HASH, hash)
                .apply()
            ModelDescriptor(displayName, destination.absolutePath, destination.length(), hash)
        } catch (error: Throwable) {
            temporary.delete()
            throw error
        }
    }

    companion object {
        private const val KEY_PATH = "active_model_path"
        private const val KEY_NAME = "active_model_name"
        private const val KEY_HASH = "active_model_sha256"
        private const val MAX_MODEL_BYTES = 8L * 1024L * 1024L * 1024L
    }
}


