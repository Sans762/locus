package ai.doubleassistant.ai

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

/**
 * Owns one local LiteRT-LM engine and conversation.
 *
 * The model is loaded only after the user installs it and explicitly starts local inference.
 * The stream API emits Message chunks; their string representation is the generated text.
 */
class LocalLlmRuntime(private val modelPath: String) : AutoCloseable {
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    suspend fun initialize() {
        if (conversation != null) return
        withContext(Dispatchers.IO) {
            val created = Engine(EngineConfig(modelPath = modelPath, backend = Backend.CPU()))
            created.initialize()
            engine = created
            conversation = created.createConversation(ConversationConfig())
        }
    }

    fun reply(prompt: String): Flow<String> = flow {
        require(prompt.isNotBlank()) { "Prompt must not be blank" }
        val active = conversation ?: error("Local model is not initialized")
        active.sendMessageStream(prompt).collect { message ->
            val chunk = message.toString()
            if (chunk.isNotEmpty()) emit(chunk)
        }
    }.flowOn(Dispatchers.IO)

    override fun close() {
        conversation?.close()
        conversation = null
        engine?.close()
        engine = null
    }
}
