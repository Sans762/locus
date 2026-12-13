package com.doubleassistant.runtime

import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.util.concurrent.Executors

data class ChatTurn(val role: String, val content: String)

fun interface ChatGenerator {
    suspend fun generate(turns: List<ChatTurn>, maxTokens: Int): String
}

class LocalModelSession : Closeable, ChatGenerator {
    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "Double-Local-Inference").apply { isDaemon = true }
    }
    private val dispatcher = executor.asCoroutineDispatcher()
    @Volatile private var loaded = false
    @Volatile private var libraryReady = false

    suspend fun load(path: String, contextSize: Int = 4096, threads: Int = 6) {
        withContext(dispatcher) {
            val result = LlamaCppEngine.nativeLoadModel(path, contextSize, threads)
            libraryReady = true
            if (result.isNotEmpty()) throw IllegalStateException(result)
            loaded = true
        }
    }

    override suspend fun generate(turns: List<ChatTurn>, maxTokens: Int): String =
        withContext(dispatcher) {
            check(loaded) { "No local model is loaded." }
            require(turns.isNotEmpty() && turns.size <= 64)
            LlamaCppEngine.nativeGenerateChat(
                roles = turns.map { it.role }.toTypedArray(),
                contents = turns.map { it.content }.toTypedArray(),
                maxTokens = maxTokens.coerceIn(1, 1024),
                temperature = 0.7f,
                topP = 0.9f,
                topK = 40,
                seed = System.nanoTime().toInt()
            )
        }

    fun cancel() {
        if (libraryReady) runCatching { LlamaCppEngine.nativeCancel() }
    }

    override fun close() {
        cancel()
        runCatching {
            executor.submit {
                if (loaded) LlamaCppEngine.nativeUnload()
                loaded = false
            }.get()
        }
        dispatcher.close()
    }
}


