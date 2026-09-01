package com.cangshu.ai

/**
 * 助手「大脑」抽象接口。
 *
 * 当前只有一个实现 RuleBasedBrain（纯本地规则引擎，零联网）。
 * 将来想接真模型（DeepSeek / 通义等），新增 CloudLlmBrain 实现同一接口即可，
 * UI 与数据层零改动——这是「现在不上真模型、未来能无痛升级」的关键。
 */
interface AssistantBrain {
    suspend fun answer(
        question: String,
        report: HealthReport,
        persona: Persona,
        name: String
    ): Answer
}

enum class Role { USER, ASSISTANT }

/** 一条聊天消息（assetId 非空表示可点击跳转对应资产详情） */
data class ChatMessage(
    val role: Role,
    val text: String,
    val assetId: String? = null
)

data class Answer(val text: String, val assetId: String? = null)

/**
 * 规则引擎实现：关键词 / 正则把自然语言映射到分析函数，再把 HealthReport
 * 翻译成自然语言。不是真 NLP，但覆盖高频问法，够用且零成本零联网。
 */
class RuleBasedBrain : AssistantBrain {

    private enum class Intent {
        GREETING, REPORT, BILL, ASSET, TOP, LOSS, IDLE, WISH, FALLBACK
    }

    override suspend fun answer(
        question: String,
        report: HealthReport,
        persona: Persona,
        name: String
    ): Answer {
        val q = question.trim()
        val intent = detectIntent(q)

        val raw: Pair<String, String?> = when (intent) {
            Intent.GREETING -> persona.welcome(name) to null
            Intent.REPORT -> reportAnswer(report)
            Intent.BILL -> billAnswer(report)
            Intent.ASSET -> assetAnswer(report)
            Intent.TOP -> topAnswer(report)
            Intent.LOSS -> insightAnswer(report, InsightType.LOSS, "没发现亏钱的，放心。")
            Intent.IDLE -> insightAnswer(report, InsightType.IDLE, "没发现吃灰的，都还勤快。")
            Intent.WISH -> wishAnswer(report)
            Intent.FALLBACK -> fallback() to null
        }

        return Answer(persona.flavor(raw.first), raw.second)
    }

    private fun detectIntent(q: String): Intent {
        fun has(vararg keys: String) = keys.any { q.contains(it) }
        return when {
            // 纯问候（短句 + 问候词），避免「你好，我花了多少」被误判
            q.length <= 5 && has("你好", "hi", "hello", "嗨", "在吗", "在不在") -> Intent.GREETING
            has("最贵", "最值钱", "值钱", "贵的") -> Intent.TOP
            has("买亏", "亏钱", "亏了", "亏不亏", "亏") -> Intent.LOSS
            has("吃灰", "闲置", "没用", "积灰", "放着") -> Intent.IDLE
            has("心愿", "想买", "想要", "购物车", "愿望") -> Intent.WISH
            has("体检", "报告", "总结", "汇总", "分析", "怎么样", "情况", "看看") -> Intent.REPORT
            has("花了", "支出", "花多少", "账单", "花销", "消费", "用了多少", "这个月", "开销") -> Intent.BILL
            has("资产", "藏书", "值多少", "有多少", "书", "东西") -> Intent.ASSET
            else -> Intent.FALLBACK
        }
    }

    private fun reportAnswer(report: HealthReport): Pair<String, String?> {
        val sb = StringBuilder()
        sb.append("给你做个体检：\n")
        sb.append("· 藏书 ${report.assetCount} 件，总值 ${money(report.totalValue)}，日均成本 ${money(report.totalDailyCost)}\n")
        sb.append("· 本月支出 ${money(report.monthExpense)}")
        if (report.monthIncome > 0) sb.append("，收入 ${money(report.monthIncome)}")
        sb.append("\n· 心愿 ${report.wishCount} 件，合计 ${money(report.wishTotalValue)}")

        val insights = report.insights
        if (insights.isNotEmpty()) {
            sb.append("\n\n需要注意的：")
            insights.take(3).forEach { sb.append("\n· ${it.title}：${it.detail}") }
        } else {
            sb.append("\n\n没发现需要提醒的，账面很干净。")
        }
        return sb.toString() to null
    }

    private fun billAnswer(report: HealthReport): Pair<String, String?> {
        val sb = StringBuilder()
        sb.append("本月记账 ${report.billCount} 笔：支出 ${money(report.monthExpense)}")
        if (report.monthIncome > 0) sb.append("，收入 ${money(report.monthIncome)}")

        val top = report.expenseByMerchant.firstOrNull()
        if (top != null) sb.append("。花得最多的是「${top.first}」${money(top.second)}")

        if (report.lastMonthExpense > 0) {
            val diff = report.monthExpense - report.lastMonthExpense
            sb.append("；比上月").append(if (diff >= 0) "多 ${money(diff)}" else "少 ${money(-diff)}")
        }
        sb.append("。")
        return sb.toString() to null
    }

    private fun assetAnswer(report: HealthReport): Pair<String, String?> {
        val sb = StringBuilder()
        sb.append("你现有藏书 ${report.assetCount} 件，总价值 ${money(report.totalValue)}，日均成本合计 ${money(report.totalDailyCost)}。")
        if (report.topByValue.isNotEmpty()) {
            sb.append("最值钱的是「${report.topByValue.first().first}」${money(report.topByValue.first().second)}。")
        }
        return sb.toString() to null
    }

    private fun topAnswer(report: HealthReport): Pair<String, String?> {
        if (report.topByValue.isEmpty()) return "还没有藏书，先去记一笔吧。" to null
        val sb = StringBuilder("按价值排，你最值钱的：\n")
        report.topByValue.forEachIndexed { i, (name, v) ->
            sb.append("${i + 1}. $name  ${money(v)}\n")
        }
        return sb.toString().trimEnd() to null
    }

    private fun insightAnswer(
        report: HealthReport,
        type: InsightType,
        noneText: String
    ): Pair<String, String?> {
        val hits = report.insights.filter { it.type == type }
        if (hits.isEmpty()) return noneText to null
        val sb = StringBuilder()
        hits.forEach { sb.append("· ${it.title}：${it.detail}\n") }
        return sb.toString().trimEnd() to hits.first().assetId
    }

    private fun wishAnswer(report: HealthReport): Pair<String, String?> {
        if (report.wishCount == 0) return "心愿单还是空的，看到喜欢的东西记一笔吧。" to null
        return "心愿单里躺了 ${report.wishCount} 件，合计 ${money(report.wishTotalValue)}。攒够就入手，别犹豫太久。" to null
    }

    private fun fallback(): String =
        "这个我还没学会。你可以问我：花了多少 / 总资产 / 最贵 / 买亏 / 吃灰 / 心愿，或者点下面的快捷问题。"
}
