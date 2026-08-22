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
        val recognizer = TextRecognition.getClient(
            ChineseTextRecognizerOptions.Builder().build()
        )
        val text = try {
            val input = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(input).awaitResult()?.text ?: ""
        } catch (e: Exception) {
            ""
        } finally {
            recognizer.close()
        }
        if (text.isBlank()) return OcrResult()
        return parse(text)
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

    /** 金额：优先 ¥/￥ 前缀，其次"xx 元" */
    private fun extractAmount(text: String): Double? {
        Regex("""[¥￥]\s*([0-9]+(?:\.[0-9]{1,2})?)""").find(text)?.let {
            return it.groupValues[1].toDoubleOrNull()
        }
        Regex("""([0-9]+(?:\.[0-9]{1,2})?)\s*元""").find(text)?.let {
            return it.groupValues[1].toDoubleOrNull()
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
        // 常见支付文案行："已支付给 XXX"
        Regex("""(?:已支付给|付款给|向)[：:\s]*([^\n]{2,20})""").find(text)?.let {
            val name = it.groupValues[1].trim()
            if (name.isNotBlank()) return name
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
