package ai.doubleassistant.ai

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.OpenApiTool
import com.google.ai.edge.litertlm.tool
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class LocalToolCall(
    val name: String,
    val arguments: Map<String, Any?>,
)

data class LocalToolResponse(
    val name: String,
    val response: Any?,
)

sealed interface LocalRuntimeEvent {
    data class Text(val value: String) : LocalRuntimeEvent
    data class ToolCalls(val calls: List<LocalToolCall>) : LocalRuntimeEvent
}

/**
 * Owns one local LiteRT-LM engine and conversation.
 *
 * All native engine operations share one dedicated thread. Automatic tool execution is disabled:
 * model requests are returned to the app and must pass through AgentRunner before execution.
 */
class LocalLlmRuntime(
    private val modelPath: String,
    private val toolDescriptors: List<OpenApiTool> = emptyList(),
) : AutoCloseable {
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
            conversation = created.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(
                        """
                        You are Double, a private on-device personal assistant.
                        Reply in the language used by the user. Use registered tools when they can
                        provide a factual answer or complete a permitted operation. A tool call is
                        only a request: never claim it succeeded until the app returns its result.
                        Do not invent tool outputs or pretend to have accessed files, apps or the web.
                        """.trimIndent(),
                    ),
                    tools = toolDescriptors.map { descriptor -> tool(descriptor) },
                    automaticToolCalling = false,
                ),
            )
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
            // LiteRT-LM cancellation is safe from any thread, but engine lifecycle remains
            // serialized on nativeDispatcher. Wait for the active Flow to unwind before closing
            // the cancelled conversation; LiteRT-LM conversations must not be reused after cancel.
            withContext(nativeDispatcher) { conversation?.cancelProcess() }
            turnMutex.withLock {
                withContext(nativeDispatcher) {
                    conversation?.close()
                    conversation = null
                }
            }
        }
    }

    fun reply(prompt: String): Flow<LocalRuntimeEvent> = flow {
        require(prompt.isNotBlank()) { "Prompt must not be blank" }
        check(!closing.get()) { "Local model runtime is closing" }

        turnMutex.withLock {
            val active = conversation ?: error("Local model is not initialized")
            try {
                active.sendMessageStream(prompt).collect { message -> emitMessage(message) }
            } catch (cancelled: CancellationException) {
                runCatching { active.cancelProcess() }
                throw cancelled
            }
        }
    }.flowOn(nativeDispatcher)

    /** Sends manually executed tool results back to the local model. */
    fun sendToolResponses(responses: List<LocalToolResponse>): Flow<LocalRuntimeEvent> = flow {
        require(responses.isNotEmpty()) { "At least one tool response is required" }
        check(!closing.get()) { "Local model runtime is closing" }

        turnMutex.withLock {
            val active = conversation ?: error("Local model is not initialized")
            val toolMessage = Message.tool(
                Contents.of(responses.map { Content.ToolResponse(it.name, it.response) }),
            )
            active.sendMessageStream(toolMessage).collect { message -> emitMessage(message) }
        }
    }.flowOn(nativeDispatcher)

    private suspend fun FlowCollector<LocalRuntimeEvent>.emitMessage(message: Message) {
        if (message.toolCalls.isNotEmpty()) {
            emit(
                LocalRuntimeEvent.ToolCalls(
                    message.toolCalls.map { LocalToolCall(it.name, it.arguments) },
                ),
            )
        }
        val chunk = message.contents.toString()
        if (chunk.isNotEmpty()) emit(LocalRuntimeEvent.Text(chunk))
    }

    /**
     * Queue shutdown on the same native thread. It never closes an engine while a reply is still
     * using it, and closes the conversation before the engine. UI disposal stays non-blocking.
     */
    override fun close() {
        if (!closing.compareAndSet(false, true)) return
        shutdownScope.launch {
            try {
                withContext(nativeDispatcher) { conversation?.cancelProcess() }
                turnMutex.withLock {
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
                }
            } finally {
                nativeDispatcher.close()
                shutdownScope.cancel()
            }
        }
    }
}
