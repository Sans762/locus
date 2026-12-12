package ai.doubleassistant

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LocalModelState(
    val modelName: String? = null,
    val loading: Boolean = false,
    val ready: Boolean = false,
    val busy: Boolean = false,
    val reply: String = "",
    val error: String? = null,
)

class LocalModelRuntime(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("double_local_model", Context.MODE_PRIVATE)
    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "Double-OnDevice-LLM")
    }
    private val dispatcher = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedPath: String? = null

    private val mutableState = MutableStateFlow(LocalModelState())
    val state: StateFlow<LocalModelState> = mutableState.asStateFlow()

    fun load(modelFile: File) {
        scope.launch {
            if (!modelFile.isFile || modelFile.extension.lowercase() != "litertlm") {
                mutableState.update { it.copy(error = "เลือกไฟล์โมเดล .litertlm ที่ถูกต้อง") }
                return@launch
            }
            if (loadedPath == modelFile.absolutePath && engine != null && conversation != null) {
                return@launch
            }

            val previousPath = loadedPath
            mutableState.update { it.copy(loading = true, ready = false, error = null, reply = "") }
            try {
                if (mutableState.value.busy) {
                    conversation?.cancelProcess()
                    while (mutableState.value.busy) delay(50)
                }
                conversation?.close()
                conversation = null
                engine?.close()
                engine = null
                loadedPath = null

                val candidate = Engine(
                    EngineConfig(
                        modelPath = modelFile.absolutePath,
                        backend = Backend.CPU(),
                        maxNumTokens = 4096,
                        cacheDir = File(appContext.cacheDir, "double-litert").absolutePath,
                    ),
                )
                var initialized = false
                try {
                    candidate.initialize()
                    initialized = true
                    val nextConversation = candidate.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of(
                                "You are Double, a private on-device personal AI assistant. " +
                                    "Reply in the user's language. If the user writes Thai, use Thai only; " +
                                    "if the user writes English, use English. Be accurate and admit uncertainty. " +
                                    "Do not claim to have performed actions or used tools. The host app " +
                                    "will separately validate and approve any future tool execution.",
                            ),
                            automaticToolCalling = false,
                        ),
                    )
                    engine = candidate
                    conversation = nextConversation
                    loadedPath = modelFile.absolutePath
                    preferences.edit().putString("model_path", modelFile.absolutePath).apply()
                    previousPath?.takeIf { it != modelFile.absolutePath }?.let { oldPath ->
                        val modelsRoot = File(appContext.filesDir, "double/models").canonicalFile
                        val oldFile = File(oldPath).canonicalFile
                        if (oldFile.toPath().startsWith(modelsRoot.toPath()) && oldFile.isFile) oldFile.delete()
                    }
                    mutableState.update {
                        it.copy(
                            modelName = modelFile.name,
                            loading = false,
                            ready = true,
                            error = null,
                        )
                    }
                } catch (error: Exception) {
                    if (initialized) {
                        try { candidate.close() } catch (_: Exception) { }
                    }
                    throw error
                }
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(
                        loading = false,
                        ready = false,
                        error = error.message ?: "ไม่สามารถเปิดโมเดลนี้ได้",
                    )
                }
            }
        }
    }

    fun send(prompt: String) {
        if (prompt.isBlank()) return
        scope.launch {
            val activeConversation = conversation ?: return@launch
            if (mutableState.value.busy || !mutableState.value.ready) return@launch
            mutableState.update { it.copy(busy = true, reply = "", error = null) }
            try {
                activeConversation.sendMessageStream(prompt, maxOutputToken = 512).collect { message ->
                    if (message.finishReason == null) {
                        val chunk = message.toString()
                        if (chunk.isNotEmpty()) {
                            mutableState.update { it.copy(reply = it.reply + chunk) }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                // Native cancelProcess() is surfaced as a cancellation exception.
            } catch (error: Exception) {
                mutableState.update { it.copy(error = error.message ?: "การสร้างคำตอบล้มเหลว") }
            } finally {
                mutableState.update { it.copy(busy = false) }
            }
        }
    }

    fun stop() {
        scope.launch {
            try {
                conversation?.cancelProcess()
            } catch (error: Exception) {
                mutableState.update { it.copy(error = error.message ?: "ยกเลิกงานไม่สำเร็จ") }
            }
        }
    }

    fun reportImportError(message: String) {
        mutableState.update { it.copy(error = message) }
    }
}
