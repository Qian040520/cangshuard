package com.cangshu.ai

import com.cangshu.data.config.AiConfigStore
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * 云端 LLM 大脑：调 OpenAI 兼容接口（DeepSeek / 通义 / 智谱 / Kimi 等）。
 *
 * 把 AiInsights 算好的数据快照作为上下文喂给云端大模型，让模型「读懂问题 + 用中文回答」。
 * 精确数字由快照提供，模型只负责组织语言，避免它自己算错。
 */
class CloudLlmBrain(private val config: AiConfigStore) : AssistantBrain {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
    private val gson = Gson()

    override suspend fun answer(
        question: String,
        report: HealthReport,
        persona: Persona,
        name: String
    ): Answer = withContext(Dispatchers.IO) {
        val system = buildSystemPrompt(persona, name)
        val data = buildContextBlock(report)
        val text = callChat(system, data, question)
        Answer(text, null)
    }

    /** 调 chat/completions（OpenAI 兼容） */
    private fun callChat(system: String, data: String, user: String): String {
        val base = config.apiBaseUrl.trimEnd('/')
        val url = "$base/chat/completions"

        val payload = mapOf(
            "model" to config.apiModel,
            "messages" to listOf(
                mapOf("role" to "system", "content" to system),
                mapOf("role" to "user", "content" to "$data\n\n用户问题：$user")
            ),
            "temperature" to 0.7,
            "max_tokens" to 256,
            "stream" to false
        )

        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer ${config.apiKey}")
            .addHeader("Content-Type", "application/json")
            .post(gson.toJson(payload).toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string() ?: ""
            if (!response.isSuccessful) {
                throw IllegalStateException("API 请求失败 (${response.code})")
            }
            return parseContent(body)
        }
    }

    private fun parseContent(body: String): String {
        val root = runCatching { gson.fromJson(body, JsonObject::class.java) }.getOrNull()
        val content = root
            ?.getAsJsonArray("choices")
            ?.firstOrNull()
            ?.asJsonObject
            ?.getAsJsonObject("message")
            ?.get("content")
            ?.asString
        return content?.trim()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("API 返回为空")
    }

    private fun buildSystemPrompt(persona: Persona, name: String): String =
        "你是「藏书」App 私人助理「$name」，${persona.tagline}。下面是用户的藏书与记账数据。" +
            "只依据数据用中文简洁回答，数字照抄不要重算，回答控制在 120 字内。"

    private fun buildContextBlock(report: HealthReport): String {
        val sb = StringBuilder()
        sb.append("藏书 ${report.assetCount} 件，总值 ${money(report.totalValue)}，日均 ${money(report.totalDailyCost)}。")
        if (report.topByValue.isNotEmpty()) {
            sb.append("最值钱：")
            sb.append(report.topByValue.take(3).joinToString("、") { "${it.first}${money(it.second)}" })
            sb.append("。")
        }
        sb.append("心愿 ${report.wishCount} 件，合计 ${money(report.wishTotalValue)}。")
        sb.append("本月账单 ${report.billCount} 笔，支出 ${money(report.monthExpense)}")
        if (report.monthIncome > 0) sb.append("，收入 ${money(report.monthIncome)}")
        if (report.lastMonthExpense > 0) sb.append("，上月支出 ${money(report.lastMonthExpense)}")
        sb.append("。")
        if (report.expenseByMerchant.isNotEmpty()) {
            sb.append("消费分布：")
            sb.append(report.expenseByMerchant.take(3).joinToString("、") { "${it.first}${money(it.second)}" })
            sb.append("。")
        }
        if (report.insights.isNotEmpty()) {
            sb.append("提醒：")
            sb.append(report.insights.take(3).joinToString("；") { "${it.title}：${it.detail}" })
            sb.append("。")
        }
        return sb.toString()
    }
}

/**
 * 自适应大脑：填了 API Key 走云端大模型，没填（或云端调用失败）时回退本地规则引擎。
 * 保证没配置也能用，云端挂了也不至于整个 AI 助手瘫痪。
 */
class AdaptiveBrain(private val config: AiConfigStore) : AssistantBrain {

    private val cloud = CloudLlmBrain(config)
    private val rule = RuleBasedBrain()

    override suspend fun answer(
        question: String,
        report: HealthReport,
        persona: Persona,
        name: String
    ): Answer {
        if (config.apiKey.isBlank()) {
            return rule.answer(question, report, persona, name)
        }
        return try {
            cloud.answer(question, report, persona, name)
        } catch (e: Exception) {
            android.util.Log.e("AdaptiveBrain", "云端调用失败，回退规则引擎", e)
            rule.answer(question, report, persona, name)
        }
    }
}
