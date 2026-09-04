package com.cangshu.ai

import android.content.Context
import com.llamatik.library.platform.LlamaBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 本地 LLM 引擎：管理 Qwen 模型的准备（assets → 私有目录）、加载与推理。
 *
 * 单例，模型只加载一次、全程复用。加载 / 推理都是阻塞的 native 调用，
 * 必须跑在协程后台线程（这里用 Dispatchers.IO / Default 包住）。
 */
object LocalLlmEngine {

    private const val MODEL_ASSET = "qwen2.5-0.5b-instruct-q4_k_m.gguf"

    enum class State { IDLE, LOADING, READY, FAILED }

    private val _state = MutableStateFlow(State.IDLE)
    val state: StateFlow<State> = _state

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    /** 串行化加载，避免并发重复加载同一模型 */
    private val loadMutex = Mutex()

    /** 确保模型就绪（幂等，可安全多次调用） */
    suspend fun ensureLoaded(context: Context): Boolean {
        if (_state.value == State.READY) return true
        return loadMutex.withLock {
            if (_state.value == State.READY) return@withLock true
            if (_state.value == State.LOADING) return@withLock false
            _state.value = State.LOADING
            _error.value = null
            try {
                val ok = withContext(Dispatchers.IO) {
                    val path = prepareModel(context.applicationContext)
                    // 影响加载的参数必须在 initGenerateModel 之前设置
                    LlamaBridge.updateGenerateParams(
                        temperature = 0.7f,
                        maxTokens = 512,
                        topP = 0.95f,
                        topK = 40,
                        repeatPenalty = 1.1f,
                        contextLength = 2048,
                        numThreads = 4,
                        useMmap = true,
                        flashAttention = false,
                        batchSize = 256
                    )
                    LlamaBridge.initGenerateModel(path)
                }
                if (ok) {
                    _state.value = State.READY
                    true
                } else {
                    _state.value = State.FAILED
                    _error.value = "模型加载失败"
                    false
                }
            } catch (e: Exception) {
                _state.value = State.FAILED
                _error.value = e.message ?: "加载异常"
                false
            }
        }
    }

    /**
     * 从 assets 拷贝模型到私有目录（仅首次），返回绝对路径。
     * Llamatik 1.10.1 的 getModelPath 只返回文件名、不负责拷贝，这里自己做。
     */
    private fun prepareModel(context: Context): String {
        val dest = File(context.filesDir, MODEL_ASSET)
        // 简单完整性校验：大小明显偏小说明上次没拷完，重拷
        if (!dest.exists() || dest.length() < 400_000_000L) {
            context.assets.open(MODEL_ASSET).use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
        }
        return dest.absolutePath
    }

    /** 生成文本（CPU 密集的阻塞 native 调用，跑在 Default 线程池） */
    suspend fun generate(system: String, context: String, user: String): String =
        withContext(Dispatchers.Default) {
            LlamaBridge.generateWithContext(system, context, user)
        }
}
