package com.cangshu.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.coroutines.resume

/**
 * OCR 识别结果（付款截图自动提取的字段；识别失败字段为 null，交由用户手动补录）
 */
data class OcrResult(
    val amount: Double? = null,
    val merchant: String? = null,
    val paymentMethod: String? = null,
    val dateMs: Long? = null,
    val location: String? = null
)

/**
 * 付款截图 OCR（ML Kit 离线中文识别 + 正则字段提取）
 */
object OcrHelper {

    /**
     * 从图片 URI 解码 Bitmap（按需采样压缩，防止大图 OOM）
     * 最大边不超过约 1600px（OCR 精度足够）
     */
    fun decode(context: Context, uri: Uri): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val w = bounds.outWidth
            val h = bounds.outHeight
            var sample = 1
            while (w / sample > 1600 || h / sample > 1600) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (e: Exception) {
            null
        }
    }

    /** 识别付款截图并提取记账字段 */
    suspend fun recognize(bitmap: Bitmap): OcrResult {
        val text = try {
            val recognizer = TextRecognition.getClient(
                ChineseTextRecognizerOptions.Builder().build()
            )
            try {
                val input = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(input).awaitResult()?.text ?: ""
            } finally {
                recognizer.close()
            }
        } catch (e: Exception) {
            ""
        }
        if (text.isBlank()) return OcrResult()
        return try {
            parse(text)
        } catch (e: Exception) {
            OcrResult()
        }
    }

    private fun parse(text: String): OcrResult {
        val amount = extractAmount(text)
        val paymentMethod = extractPayment(text)
        val dateMs = extractDate(text)
        val merchant = extractMerchant(text)
        val location = extractLocation(text)
        return OcrResult(
            amount = amount,
            merchant = merchant,
            paymentMethod = paymentMethod,
            dateMs = dateMs,
            location = location
        )
    }

    /**
     * 无障碍屏幕文本行解析（磁贴一键记账）：
     * 先对整页文本跑通用正则；金额 / 商户识别不到时按行级规则回退
     * （「金额」关键字邻行、独立数字行、向X付款等界面文案）。
     */
    fun parseScreenLines(lines: List<String>): OcrResult {
        val base = parse(lines.joinToString("\n"))
        return base.copy(
            amount = base.amount ?: extractAmountFromLines(lines),
            merchant = base.merchant ?: extractMerchantFromLines(lines)
        )
    }

    /** 金额：优先 ¥/￥ 前缀，其次"xx 元"；支持千分位逗号（¥1,234.56 → 1234.56） */
    private fun extractAmount(text: String): Double? {
        Regex("""[¥￥]\s*([0-9,]+(?:\.[0-9]{1,2})?)""").find(text)?.let {
            return it.groupValues[1].replace(",", "").toDoubleOrNull()
        }
        Regex("""([0-9,]+(?:\.[0-9]{1,2})?)\s*元""").find(text)?.let {
            return it.groupValues[1].replace(",", "").toDoubleOrNull()
        }
        return null
    }

    /** 支付方式：微信 / 支付宝 / 银行卡 / 现金 */
    private fun extractPayment(text: String): String? = when {
        text.contains("微信") -> "微信"
        text.contains("支付宝") || text.contains("Alipay") -> "支付宝"
        text.contains("银行卡") || text.contains("储蓄卡") || text.contains("信用卡") || text.contains("银行") -> "银行卡"
        text.contains("现金") -> "现金"
        else -> null
    }

    /** 时间：支持 yyyy年MM月dd日 HH:mm / yyyy-MM-dd HH:mm / MM月dd日 HH:mm */
    private fun extractDate(text: String): Long? {
        val patterns = listOf(
            """(\d{4})年(\d{1,2})月(\d{1,2})日\s*(\d{1,2}):(\d{2})""",
            """(\d{4})-(\d{1,2})-(\d{1,2})\s*(\d{1,2}):(\d{2})""",
            """(\d{4})/(\d{1,2})/(\d{1,2})\s*(\d{1,2}):(\d{2})""",
            """(\d{1,2})月(\d{1,2})日\s*(\d{1,2}):(\d{2})"""
        )
        for (p in patterns) {
            val m = Regex(p).find(text) ?: continue
            val g = m.groupValues
            val cal = Calendar.getInstance().apply {
                if (g.size == 6) {
                    set(Calendar.YEAR, g[1].toInt())
                    set(Calendar.MONTH, g[2].toInt() - 1)
                    set(Calendar.DAY_OF_MONTH, g[3].toInt())
                    set(Calendar.HOUR_OF_DAY, g[4].toInt())
                    set(Calendar.MINUTE, g[5].toInt())
                } else {
                    set(Calendar.MONTH, g[1].toInt() - 1)
                    set(Calendar.DAY_OF_MONTH, g[2].toInt())
                    set(Calendar.HOUR_OF_DAY, g[3].toInt())
                    set(Calendar.MINUTE, g[4].toInt())
                }
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        // 兜底：纯日期 2026-08-22
        Regex("""(\d{4})-(\d{1,2})-(\d{1,2})""").find(text)?.let { m ->
            val g = m.groupValues
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, g[1].toInt())
                set(Calendar.MONTH, g[2].toInt() - 1)
                set(Calendar.DAY_OF_MONTH, g[3].toInt())
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        return null
    }

    /** 收款方 / 交易对方：优先"收款方/收款人/对方"后 4-20 字符，其次常见关键字行 */
    private fun extractMerchant(text: String): String? {
        Regex("""(?:收款方|收款人|交易对方|商户|对方名称)[：:\s]*([^\n]{2,20})""").find(text)?.let {
            val name = it.groupValues[1].trim()
            if (name.isNotBlank()) return name
        }
        // 常见支付文案行："已支付给 XXX" / "付款给 XXX"
        Regex("""(?:已支付给|付款给|支付给|转账给)[：:\s]*([^\n]{2,20})""").find(text)?.let {
            val name = it.groupValues[1].trim()
            if (name.isNotBlank()) return name
        }
        // "向 XXX 付款/转账/收钱"（惰性匹配，避免把"付款"吞进名字）
        Regex("""向[：:\s]*([^\n]{2,20}?)[：:\s]*(?:付款|转账|收钱)""").find(text)?.let {
            val name = it.groupValues[1].trim()
            if (name.length >= 2) return name
        }
        return null
    }

    /** 行级金额回退：①「金额/应付/实付」同行 ② 关键字下一行 ③ 独立金额数字行（带小数） */
    private fun extractAmountFromLines(lines: List<String>): Double? {
        for (line in lines) {
            Regex("""(?:金额|应付|实付)[：:\s]*[¥￥]?\s*([0-9,]+(?:\.[0-9]{1,2})?)""")
                .find(line)?.let { m ->
                    m.groupValues[1].replace(",", "").toDoubleOrNull()?.let { v ->
                        if (v > 0) return v
                    }
                }
        }
        for (i in lines.indices) {
            if (Regex("""(金额|应付|实付)""").containsMatchIn(lines[i])) {
                val next = lines.getOrNull(i + 1)?.trim() ?: continue
                Regex("""^[¥￥]?\s*([0-9,]+(?:\.[0-9]{1,2})?)\s*元?$""").find(next)?.let { m ->
                    m.groupValues[1].replace(",", "").toDoubleOrNull()?.let { v ->
                        if (v > 0) return v
                    }
                }
            }
        }
        lines.map { it.trim() }
            .firstOrNull { Regex("""^[0-9,]+\.[0-9]{1,2}$""").matches(it) }
            ?.replace(",", "")?.toDoubleOrNull()?.let { v ->
                if (v > 0) return v
            }
        return null
    }

    /** 行级商户回退：「付款给X/向X付款」同行，或「收款方」标签的下一行 */
    private fun extractMerchantFromLines(lines: List<String>): String? {
        val patterns = listOf(
            Regex("""^(?:付款给|支付给|转账给)\s*(.{2,20})$"""),
            Regex("""^向\s*(.+?)\s*(?:付款|转账|收钱)$"""),
            Regex("""^向\s*([\u4e00-\u9fa5A-Za-z0-9·]{2,20})$""")
        )
        for (i in lines.indices) {
            val line = lines[i].trim()
            for (p in patterns) {
                p.find(line)?.let { m ->
                    val name = m.groupValues[1].trim()
                    if (name.length >= 2) return name
                }
            }
            if (Regex("""^(收款方|收款人|交易对方|对方|商户|商家)[：:]?\s*$""").matches(line)) {
                val next = lines.getOrNull(i + 1)?.trim() ?: continue
                if (next.length in 2..24 && !next.contains("¥") && !next.contains("￥")) {
                    return next
                }
            }
        }
        return null
    }

    /** 地理位置：优先"地点/位置/地址"字段，其次省市区关键字组合 */
    private fun extractLocation(text: String): String? {
        Regex("""(?:地点|位置|地址|商户地址)[：:\s]*([^\n]{2,40})""").find(text)?.let {
            val loc = it.groupValues[1].trim()
            if (loc.isNotBlank()) return loc
        }
        Regex("""((?:[^\n]{0,6}省)?[^\n]{0,6}市[^\n]{0,10})""").find(text)?.let {
            return it.groupValues[1].trim()
        }
        return null
    }

    /** 将 Task 转为可挂起的返回值 */
    private suspend fun <T> Task<T>.awaitResult(): T? = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resume(null) }
    }

    /** 供 UI 展示时间 */
    fun formatOcrDate(ms: Long): String =
        SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA).format(ms)
}
