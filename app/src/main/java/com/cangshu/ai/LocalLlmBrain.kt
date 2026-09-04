package com.cangshu.ai

import android.content.Context

/**
 * 本地 LLM 大脑：把 AiInsights 算好的数据快照作为上下文喂给本地小模型，
 * 让模型「读懂问题 + 用中文组织回答」。
 *
 * 关键设计：模型不自己做算术（小模型算术不可靠），精确数字由 HealthReport
 * 提供，模型只负责照着快照复述 + 简单点评。这样 0.5B 的小模型也能给出准确答案。
 */
class LocalLlmBrain(private val appContext: Context) : AssistantBrain {

    /** 供 ViewModel 在进入页面时预加载模型 */
    suspend fun ensureLoaded(): Boolean = LocalLlmEngine.ensureLoaded(appContext)

    override suspend fun answer(
        question: String,
        report: HealthReport,
        persona: Persona,
        name: String
    ): Answer {
        if (!LocalLlmEngine.ensureLoaded(appContext)) {
            val err = LocalLlmEngine.error.value ?: "本地模型加载失败"
            return Answer("本地模型还没就绪：$err", null)
        }
        val system = buildSystemPrompt(persona, name)
        val data = buildContextBlock(report)
        val text = LocalLlmEngine.generate(system, data, question)
        return Answer(text.trim(), null)
    }

    private fun buildSystemPrompt(persona: Persona, name: String): String =
        "你是「藏书」App 里的私人助理，名字叫 $name，${persona.tagline}。" +
            "下面会给你一份用户的藏书与记账数据快照。请只依据这份快照，用中文简洁回答用户的问题。" +
            "金额、数量、日期等数字必须严格照抄快照，不要自己计算或编造。回答控制在 120 字以内。"

    private fun buildContextBlock(report: HealthReport): String {
        val sb = StringBuilder()
        sb.append("藏书 ${report.assetCount} 件，总价值 ${money(report.totalValue)}，日均成本合计 ${money(report.totalDailyCost)}。")
        if (report.topByValue.isNotEmpty()) {
            sb.append("最值钱的几件：")
            sb.append(report.topByValue.take(5).joinToString("、") { "${it.first}（${money(it.second)}）" })
            sb.append("。")
        }
        sb.append("心愿 ${report.wishCount} 件，合计 ${money(report.wishTotalValue)}。")
        sb.append("本月记账 ${report.billCount} 笔，支出 ${money(report.monthExpense)}")
        if (report.monthIncome > 0) sb.append("，收入 ${money(report.monthIncome)}")
        if (report.lastMonthExpense > 0) sb.append("，上月支出 ${money(report.lastMonthExpense)}")
        sb.append("。")
        if (report.expenseByMerchant.isNotEmpty()) {
            sb.append("本月消费分布：")
            sb.append(report.expenseByMerchant.joinToString("、") { "${it.first}（${money(it.second)}）" })
            sb.append("。")
        }
        if (report.insights.isNotEmpty()) {
            sb.append("需要注意：")
            sb.append(report.insights.take(5).joinToString("；") { "${it.title}：${it.detail}" })
            sb.append("。")
        }
        return sb.toString()
    }
}
