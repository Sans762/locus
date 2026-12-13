package com.doubleassistant.runtime

/**
 * Thin JNI boundary for the locally bundled llama.cpp inference backend.
 * Calls must be serialized on a dedicated worker; the native layer also guards model lifetime.
 */
object LlamaCppEngine {
    init { System.loadLibrary("doublellm") }

    external fun nativeLoadModel(modelPath: String, contextSize: Int, threads: Int): String
    external fun nativeGenerateChat(
        roles: Array<String>,
        contents: Array<String>,
        maxTokens: Int,
        temperature: Float,
        topP: Float,
        topK: Int,
        seed: Int
    ): String
    external fun nativeCancel()
    external fun nativeUnload()
}
