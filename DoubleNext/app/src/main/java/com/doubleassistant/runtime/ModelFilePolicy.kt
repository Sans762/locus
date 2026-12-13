package com.doubleassistant.runtime

object ModelFilePolicy {
    const val MAX_MODEL_BYTES = 8L * 1024L * 1024L * 1024L
    const val MIN_FREE_BYTES_AFTER_IMPORT = 384L * 1024L * 1024L
    const val QWEN35_4B_Q4KM_SHA256 = "217002fa8008ef4fc6d548353a3aebef055a96e6ff8e0e2c0953ef8254a89c14"

    fun isSupportedFile(name: String): Boolean =
        name.trim().lowercase().endsWith(".gguf")

    fun expectedSha256For(name: String): String? =
        if (name.equals("Qwen3.5-4B-Q4_K_M.gguf", ignoreCase = true)) QWEN35_4B_Q4KM_SHA256 else null

    fun requireReportedSize(size: Long) {
        require(size == -1L || size in 1..MAX_MODEL_BYTES) {
            "Model file exceeds the 8 GB import limit or has an invalid size."
        }
    }

    fun requireCopiedSize(size: Long) {
        require(size in 1..MAX_MODEL_BYTES) {
            "The imported model is empty or exceeds the 8 GB limit."
        }
    }
}
