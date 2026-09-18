package com.cangshu.viewmodel

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cangshu.ai.AiInsights
import com.cangshu.ai.Answer
import com.cangshu.ai.AssistantBrain
import com.cangshu.ai.ChatMessage
import com.cangshu.ai.HealthReport
import com.cangshu.ai.Persona
import com.cangshu.ai.Role
import com.cangshu.data.config.AiConfigStore
import com.cangshu.data.repository.AssetRepository
import com.cangshu.data.repository.BillRepository
import com.cangshu.util.AiTts
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * AI 助手 ViewModel：持有聊天消息流，读藏书/心愿/账单构建体检报告，
 * 交给 AssistantBrain 作答。写数据不在这里，只读 + 回答。
 */
class AiAssistantViewModel(
    private val assetRepo: AssetRepository,
    private val billRepo: BillRepository,
    private val config: AiConfigStore,
    private val brain: AssistantBrain
) : ViewModel() {

    /** 助手名字（用户自定义，响应式） */
    private val _name = MutableStateFlow(config.name)
    val name: StateFlow<String> = _name

    /** 助手人设 */
    val persona: Persona = Persona.from(config.personaId)

    /** 语音朗读开关 */
    private val _ttsEnabled = MutableStateFlow(config.ttsEnabled)
    val ttsEnabled: StateFlow<Boolean> = _ttsEnabled

    /** 音色（TTS Voice name，null = 系统默认） */
    private val _ttsVoiceName = MutableStateFlow(config.ttsVoiceName)
    val ttsVoiceName: StateFlow<String?> = _ttsVoiceName

    /** 云端大模型 API 配置（地址 / Key / 模型名） */
    private val _apiBaseUrl = MutableStateFlow(config.apiBaseUrl)
    val apiBaseUrl: StateFlow<String> = _apiBaseUrl
    private val _apiKey = MutableStateFlow(config.apiKey)
    val apiKey: StateFlow<String> = _apiKey
    private val _apiModel = MutableStateFlow(config.apiModel)
    val apiModel: StateFlow<String> = _apiModel

    /** 聊天消息流 */
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    /** 输入框文本 */
    val input = MutableStateFlow("")

    /** 是否正在「思考」（规则引擎毫秒级，但读库是异步的） */
    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking

    /**
     * 快捷问题（兜底：用户不用打字）
     *
     * 文案是口语化的，但必须仍能命中 AssistantBrain.detectIntent 的关键词表：
     * 「这个月」→BILL · 「有多少」→ASSET · 「最贵」→TOP · 「吃灰」→IDLE。
     * 改字时先回那张表核一遍，否则会退化成 FALLBACK 兜底回答。
     */
    val quickQuestions = listOf(
        "这个月花超了吗？",
        "我到底有多少家当？",
        "最贵的一件是啥？",
        "哪些东西在吃灰？"
    )

    init {
        _messages.value = listOf(ChatMessage(Role.ASSISTANT, persona.welcome(_name.value)))
    }

    /** 修改助手名字（空名忽略） */
    fun setName(value: String) {
        val clean = value.trim()
        if (clean.isEmpty()) return
        config.name = clean
        _name.value = clean
    }

    /** 语音朗读开关；关闭时立即停止朗读 */
    fun setTtsEnabled(enabled: Boolean) {
        config.ttsEnabled = enabled
        _ttsEnabled.value = enabled
        if (!enabled) AiTts.stop()
    }

    /** 切换音色（null = 系统默认） */
    fun setTtsVoice(voiceName: String?) {
        config.ttsVoiceName = voiceName
        _ttsVoiceName.value = voiceName
    }

    /** 云端 API 配置 */
    fun setApiBaseUrl(value: String) {
        config.apiBaseUrl = value
        _apiBaseUrl.value = value
    }

    fun setApiKey(value: String) {
        config.apiKey = value
        _apiKey.value = value
    }

    fun setApiModel(value: String) {
        config.apiModel = value
        _apiModel.value = value
    }

    /** 发送一条用户消息并异步作答 */
    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        _messages.value = _messages.value + ChatMessage(Role.USER, t)
        input.value = ""
        answer(t)
    }

    fun sendQuick(question: String) = send(question)

    private fun answer(question: String) {
        viewModelScope.launch {
            _thinking.value = true
            val startedAt = SystemClock.elapsedRealtime()
            val reply = try {
                val report = buildReport()
                brain.answer(question, report, persona, _name.value)
            } catch (e: Exception) {
                android.util.Log.e("AiAssistant", "回答失败", e)
                Answer("抱歉，我这边出错了，稍后再试试。")
            }
            try {
                // 本地规则命中时几乎零耗时；不兜一个最短可见时长，思考动画会一闪而过，
                // 反而像"没加载"。700ms 是能看清一轮worm起步的最低值。
                val held = SystemClock.elapsedRealtime() - startedAt
                if (held < MIN_THINKING_MS) delay(MIN_THINKING_MS - held)
                _messages.value = _messages.value + ChatMessage(Role.ASSISTANT, reply.text, reply.assetId)
                // 语音朗读（开关开启时）
                if (_ttsEnabled.value) AiTts.speak(reply.text)
            } finally {
                _thinking.value = false
            }
        }
    }

    /** 读全量数据构建体检报告（藏书 + 心愿 + 账单） */
    private suspend fun buildReport(): HealthReport {
        val assets = assetRepo.getAllOnce(true)
        val wishes = assetRepo.getAllOnce(false)
        val bills = billRepo.getAllOnce()
        return AiInsights.buildReport(assets, wishes, bills)
    }
}

/** 思考动画的最短可见时长，见 answer() */
private const val MIN_THINKING_MS = 700L
