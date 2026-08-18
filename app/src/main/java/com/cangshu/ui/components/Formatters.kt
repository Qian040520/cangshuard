package com.cangshu.ui.components

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 金额格式化：¥xx.xx */
fun formatCurrency(value: Double): String =
    String.format(Locale.CHINA, "¥%.2f", value)

/** 日期格式化：yyyy年MM月dd日 */
fun formatDate(ms: Long): String =
    SimpleDateFormat("yyyy年MM月dd日", Locale.CHINA).format(Date(ms))

/** 服役天数文案 */
fun formatServiceDays(days: Int): String = "${days}天"
