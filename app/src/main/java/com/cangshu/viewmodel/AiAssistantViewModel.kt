package com.cangshu.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cangshu.ai.AiInsights
import com.cangshu.ai.AssistantBrain
import com.cangshu.ai.ChatMessage
import com.cangshu.ai.HealthReport
import com.cangshu.ai.Persona
import com.cangshu.ai.Role
import com.cangshu.ai.RuleBasedBrain
import com.cangshu.data.config.AiConfigStore
import com.cangshu.data.repository.AssetRepository
import com.cangshu.data.repository.BillRepository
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
    private val brain: AssistantBrain = RuleBasedBrain()
) : ViewModel() {

    /** 助手名字（用户自定义） */
    val name: String = config.name

    /** 助手人设 */
    val persona: Persona = Persona.from(config.personaId)

    /** 聊天消息流 */
    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    /** 输入框文本 */
    val input = MutableStateFlow("")

    /** 是否正在「思考」（规则引擎毫秒级，但读库是异步的） */
    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking

    /** 快捷问题（兜底：用户不用打字） */
    val quickQuestions = listOf(
        "我这个月花了多少？",
        "我的藏书值多少钱？",
        "最贵的是哪几件？",
        "有没有买亏的东西？",
        "有没有吃灰的？",
        "我的愿望单怎么样？"
    )

    init {
        _messages.value = listOf(ChatMessage(Role.ASSISTANT, persona.welcome(name)))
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
            try {
                val report = buildReport()
                val answer = brain.answer(question, report, persona, name)
                _messages.value = _messages.value + ChatMessage(Role.ASSISTANT, answer.text, answer.assetId)
            } catch (e: Exception) {
                android.util.Log.e("AiAssistant", "回答失败", e)
                _messages.value = _messages.value + ChatMessage(
                    Role.ASSISTANT, "抱歉，我这边出错了，稍后再试试。"
                )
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
