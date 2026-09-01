package com.cangshu.ai

import com.cangshu.domain.Asset
import com.cangshu.domain.Bill
import com.cangshu.domain.dailyCost
import com.cangshu.domain.isActuallySold
import com.cangshu.domain.serviceDays
import com.cangshu.domain.shouldCountInDaily
import com.cangshu.domain.shouldCountInTotal
import java.time.YearMonth
import java.util.Locale

/**
 * AI 助手「体检报告」数据快照（纯函数，无 Android 依赖，可直接 JVM 单测）
 *
 * 统计口径复用 domain/AssetStats 的规则（shouldCountInTotal / shouldCountInDaily / dailyCost），
 * 保证与趋势页、藏书页总览的数字完全一致——助手绝不自己另算一套。
 */
data class HealthReport(
    // 藏书（isAsset=true）
    val assetCount: Int,
    val totalValue: Double,
    val totalDailyCost: Double,
    val topByValue: List<Pair<String, Double>>,
    val topByDailyCost: List<Pair<String, Double>>,
    // 心愿（isAsset=false）
    val wishCount: Int,
    val wishTotalValue: Double,
    // 账单（本月）
    val billCount: Int,
    val monthExpense: Double,
    val monthIncome: Double,
    val lastMonthExpense: Double,
    val expenseByMerchant: List<Pair<String, Double>>,
    val maxExpense: Double,
    // 洞察
    val insights: List<Insight>
)

enum class InsightType { LOSS, IDLE, BIG_SPEND, CATEGORY_SPIKE }

data class Insight(
    val type: InsightType,
    val title: String,
    val detail: String,
    val assetId: String? = null
)

/** 金额格式化（AI 回答文本用，统一两位小数 + 人民币符号） */
internal fun money(v: Double): String =
    "¥" + String.format(Locale.CHINA, "%.2f", v)

object AiInsights {

    /** 大额支出阈值（元），后续可做成设置项 */
    const val BIG_SPEND_THRESHOLD = 500.0

    /** 吃灰判定：服役天数超过该值且无收益记录 */
    const val IDLE_DAYS = 30

    fun buildReport(
        assets: List<Asset>,
        wishes: List<Asset>,
        bills: List<Bill>
    ): HealthReport {
        val counted = assets.filter { it.shouldCountInTotal }
        val inService = assets.filter { it.shouldCountInDaily }

        val month = YearMonth.now()
        val thisMonth = bills.filter { it.year == month.year && it.month == month.monthValue }
        val lastYm = month.minusMonths(1)
        val lastMonth = bills.filter { it.year == lastYm.year && it.month == lastYm.monthValue }

        val monthExpense = thisMonth.filter { it.isExpense }.sumOf { it.amount }
        val monthIncome = thisMonth.filter { !it.isExpense }.sumOf { it.amount }
        val lastMonthExpense = lastMonth.filter { it.isExpense }.sumOf { it.amount }

        val expenseBills = thisMonth.filter { it.isExpense }
        val expenseByMerchant = expenseBills
            .groupBy { it.merchant?.takeIf { m -> m.isNotBlank() } ?: "未标注商户" }
            .map { (k, v) -> k to v.sumOf { it.amount } }
            .sortedByDescending { it.second }
            .take(5)

        val bigBills = expenseBills.filter { it.amount >= BIG_SPEND_THRESHOLD }
            .sortedByDescending { it.amount }

        return HealthReport(
            assetCount = counted.size,
            totalValue = counted.sumOf { it.price },
            totalDailyCost = inService.sumOf { it.dailyCost },
            topByValue = counted.sortedByDescending { it.price }.take(5)
                .map { it.name.ifBlank { "未命名" } to it.price },
            topByDailyCost = inService.sortedByDescending { it.dailyCost }.take(5)
                .map { it.name.ifBlank { "未命名" } to it.dailyCost },
            wishCount = wishes.size,
            wishTotalValue = wishes.sumOf { it.price },
            billCount = thisMonth.size,
            monthExpense = monthExpense,
            monthIncome = monthIncome,
            lastMonthExpense = lastMonthExpense,
            expenseByMerchant = expenseByMerchant,
            maxExpense = expenseBills.maxOfOrNull { it.amount } ?: 0.0,
            insights = buildInsights(
                assets, bigBills,
                monthExpense, lastMonthExpense, expenseByMerchant
            )
        )
    }

    private fun buildInsights(
        assets: List<Asset>,
        bigBills: List<Bill>,
        monthExpense: Double,
        lastMonthExpense: Double,
        expenseByMerchant: List<Pair<String, Double>>
    ): List<Insight> {
        val list = mutableListOf<Insight>()

        // ① 买亏：日均成本高于目标（仅 targetDailyValue > 0 时比较）
        assets.filter {
            !it.isActuallySold && it.targetDailyValue > 0 && it.dailyCost > it.targetDailyValue
        }.sortedByDescending { it.dailyCost }.take(3).forEach { a ->
            list.add(
                Insight(
                    InsightType.LOSS,
                    "「${a.name}」在亏钱",
                    "日均成本 ${money(a.dailyCost)}，高于你定的目标 ${money(a.targetDailyValue)}",
                    a.id
                )
            )
        }

        // ② 吃灰：服役超阈值且无收益记录
        assets.filter {
            !it.isActuallySold && it.serviceDays > IDLE_DAYS && it.revenueRecords.isEmpty()
        }.sortedByDescending { it.serviceDays }.take(3).forEach { a ->
            list.add(
                Insight(
                    InsightType.IDLE,
                    "「${a.name}」吃灰了",
                    "已经服役 ${a.serviceDays} 天，还没记过一笔收益",
                    a.id
                )
            )
        }

        // ③ 大额支出
        bigBills.take(3).forEach { b ->
            list.add(
                Insight(
                    InsightType.BIG_SPEND,
                    "单笔大额支出 ${money(b.amount)}",
                    "${b.merchant ?: "未知商户"} · ${formatDateShort(b.date)}" +
                        (b.note?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    null
                )
            )
        }

        // ④ 分类环比异常
        if (lastMonthExpense > 0 && monthExpense > lastMonthExpense * 1.5) {
            val growth = ((monthExpense - lastMonthExpense) / lastMonthExpense * 100).toInt()
            val top = expenseByMerchant.firstOrNull()
            list.add(
                Insight(
                    InsightType.CATEGORY_SPIKE,
                    "这个月花得比上月猛",
                    "本月支出 ${money(monthExpense)}，比上月涨了约 $growth%" +
                        (top?.let { "，大头是「${it.first}」${money(it.second)}" } ?: ""),
                    null
                )
            )
        }

        return list
    }

    /** 简短日期（洞察文本用），如 09/01 */
    private fun formatDateShort(ms: Long): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = ms }
        return "%02d/%02d".format(cal.get(java.util.Calendar.MONTH) + 1, cal.get(java.util.Calendar.DAY_OF_MONTH))
    }
}
