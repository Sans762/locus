package com.doubleassistant

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DoubleModelState(
    val modelInstalled: Boolean = false,
    val loading: Boolean = false,
    val ready: Boolean = false,
    val busy: Boolean = false,
    val reply: String = "",
    val error: String? = null
)

/**
 * Owns exactly one LiteRT-LM Engine and Conversation on a dedicated thread.
 * Model weights remain in app-private storage and are never bundled in the APK.
 */
class DoubleModelViewModel(app: Application) : AndroidViewModel(app) {
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var loadedPath: String? = null

    private val modelFile = File(app.filesDir, "double-model.litertlm")
    private val _state = MutableStateFlow(
        DoubleModelState(modelInstalled = modelFile.isFile && modelFile.length() > 0L)
    )
    val state: StateFlow<DoubleModelState> = _state.asStateFlow()

    fun loadModel() {
        scope.launch {
            if (_state.value.loading) return@launch
            if (!modelFile.isFile || modelFile.length() == 0L) {
                _state.update { it.copy(error = "ยังไม่ได้เลือกไฟล์โมเดล .litertlm") }
                return@launch
            }
            if (loadedPath == modelFile.absolutePath && conversation != null) return@launch

            _state.update { it.copy(loading = true, ready = false, error = null) }
            closeRuntime()
            var candidate: Engine? = null
            try {
                candidate = Engine(
                    EngineConfig(
                        modelPath = modelFile.absolutePath,
                        backend = Backend.CPU(),
                        cacheDir = getApplication<Application>().cacheDir.absolutePath
                    )
                )
                candidate.initialize()
                engine = candidate
                candidate = null

                conversation = checkNotNull(engine).createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(
                            "You are Double, a private on-device assistant. " +
                                "Reply in the same language as the user. Be accurate; " +
                                "never claim to have performed an action unless it was executed."
                        )
                    )
                )
                loadedPath = modelFile.absolutePath
                _state.update {
                    it.copy(modelInstalled = true, loading = false, ready = true, error = null)
                }
            } catch (error: Exception) {
                // Release a partially initialized native engine rather than leaking it.
                candidate?.let { runCatching { it.close() } }
                closeRuntime()
                _state.update {
                    it.copy(
                        loading = false,
                        ready = false,
                        error = error.message ?: "โหลดโมเดลไม่สำเร็จ"
                    )
                }
            }
        }
    }

    fun send(text: String) {
        val prompt = text.trim()
        if (prompt.isEmpty()) return
        scope.launch {
            if (conversation == null || _state.value.busy) return@launch
            _state.update { it.copy(busy = true, reply = "", error = null) }
            try {
                checkNotNull(conversation).sendMessageAsync(prompt).collect { chunk ->
                    val piece = chunk.toString()
                    _state.update { it.copy(reply = it.reply + piece) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(error = error.message ?: "เกิดข้อผิดพลาดระหว่างประมวลผล")
                }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }

    /** Called after a validated model file has been copied into filesDir. */
    fun onModelImported() {
        scope.launch {
            closeRuntime()
            _state.update { it.copy(modelInstalled = true, ready = false, error = null) }
            loadModel()
        }
    }

    private fun closeRuntime() {
        conversation?.let { runCatching { it.close() } }
        conversation = null
        engine?.let { runCatching { it.close() } }
        engine = null
        loadedPath = null
    }

    override fun onCleared() {
        scope.launch {
            closeRuntime()
            dispatcher.close()
            executor.shutdown()
        }.invokeOnCompletion { scope.cancel() }
    }
}
