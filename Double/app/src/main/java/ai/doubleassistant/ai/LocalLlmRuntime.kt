package ai.doubleassistant.ai

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Owns one local LiteRT-LM engine and conversation.
 *
 * All native engine operations share one dedicated thread. The model is loaded only after the user
 * installs it and explicitly starts local inference; no network inference path exists here.
 */
class LocalLlmRuntime(private val modelPath: String) : AutoCloseable {
    private val nativeDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "double-litert").apply { isDaemon = true }
    }.asCoroutineDispatcher()
    private val shutdownScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val turnMutex = Mutex()
    private val closing = AtomicBoolean(false)

    // These fields are read and written only on nativeDispatcher.
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    suspend fun initialize() = withContext(nativeDispatcher) {
        check(!closing.get()) { "Local model runtime is closing" }
        if (conversation != null) return@withContext

        val created = Engine(EngineConfig(modelPath = modelPath, backend = Backend.CPU()))
        created.initialize()
        engine = created
        try {
            conversation = created.createConversation(ConversationConfig())
        } catch (error: Throwable) {
            engine = null
            created.close()
            throw error
        }
    }

    /** Requests native generation to stop; safe to call while the response Flow is suspended. */
    fun cancelCurrent() {
        if (closing.get()) return
        shutdownScope.launch {
            withContext(nativeDispatcher) { conversation?.cancelProcess() }
        }
    }

    fun reply(prompt: String): Flow<String> = flow {
        require(prompt.isNotBlank()) { "Prompt must not be blank" }
        check(!closing.get()) { "Local model runtime is closing" }

        turnMutex.withLock {
            val active = conversation ?: error("Local model is not initialized")
            try {
                active.sendMessageAsync(prompt).collect { message ->
                    val chunk = message.toString()
                    if (chunk.isNotEmpty()) emit(chunk)
                }
            } catch (cancelled: CancellationException) {
                // Stop native generation before the runtime can be closed.
                runCatching { active.cancelProcess() }
                throw cancelled
            }
        }
    }.flowOn(nativeDispatcher)

    /**
     * Queue shutdown on the same native thread. It never closes an engine while a reply is still
     * using it, and closes the conversation before the engine. UI disposal stays non-blocking.
     */
    override fun close() {
        if (!closing.compareAndSet(false, true)) return
        shutdownScope.launch {
            try {
                withContext(nativeDispatcher) {
                    try {
                        conversation?.close()
                    } finally {
                        conversation = null
                        try {
                            engine?.close()
                        } finally {
                            engine = null
                        }
                    }
                }
            } finally {
                nativeDispatcher.close()
                shutdownScope.cancel()
            }
        }
    }
}
