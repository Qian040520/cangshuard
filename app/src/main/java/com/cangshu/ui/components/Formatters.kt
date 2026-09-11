package com.cangshu.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/** 金额格式化：¥xx.xx；负号在货币符号前（-¥50.00） */
fun formatCurrency(value: Double): String {
    val v = if (value < 0 && value > -0.005) 0.0 else value
    val text = String.format(Locale.CHINA, "¥%.2f", abs(v))
    return if (v < 0) "-$text" else text
}

/**
 * 窄列金额字号缩放档位：按字符数降档，
 * 避免大额金额在 weight 列 / 固定宽卡片里被截断（¥6000.…）或换行（¥6000.0↵0）
 */
fun amountFontScale(text: String): Float = when {
    text.length <= 8 -> 1f
    text.length <= 10 -> 0.78f
    text.length <= 12 -> 0.66f
    else -> 0.55f
}

/** 日均单价胶囊文案：小额两位（¥0.05/天）、常规一位（¥3.2/天）、大额取整（¥1204/天） */
fun formatDailyCost(value: Double): String {
    val v = abs(value)
    val num = when {
        v < 1 -> String.format(Locale.CHINA, "%.2f", v)
        v < 1000 -> String.format(Locale.CHINA, "%.1f", v)
        else -> String.format(Locale.CHINA, "%.0f", v)
    }
    return "¥$num/天"
}

/** 日期格式化：yyyy年MM月dd日 */
fun formatDate(ms: Long): String =
    SimpleDateFormat("yyyy年MM月dd日", Locale.CHINA).format(Date(ms))

/** 服役天数文案 */
fun formatServiceDays(days: Int): String = "${days}天"
