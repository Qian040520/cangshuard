package com.cangshu.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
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
 * 付款截图 OCR（ML Kit 离线中文识别 + 坐标感知的字段提取）
 *
 * 提取策略（按优先级）：
 * - 金额：强标签锚定（实付款/付款金额…）→ ¥ 前缀 → 「元」后缀 → 负号小数兜底 → 行级回退
 * - 商户：标签同行值 → 「付款给X/向X付款」句式 → 标签行坐标右侧配对（左右两列布局）→ 标签下一行
 *   （微信/支付宝凭证页是左标签右值两列，ML Kit 会把两列拆成不同 block，
 *    按拼接顺序的「下一行」会错位到别的行，必须用 boundingBox 空间配对）
 * - OCR 错字先归一化再匹配标签（收歉方→收款方、余額宝→余额宝…），值保留原文
 */
object OcrHelper {

    /** 一行识别文本 + 坐标框（无障碍路径无坐标，box 为 null） */
    data class OcrLine(val text: String, val box: Rect?)

    /** ML Kit 高频错字归一化（只用于标签/关键词判定，捕获的值保留原文） */
    private val typos = listOf(
        "歉" to "款",   // 收歉方 → 收款方
        "戍" to "成",   // 支付戍功 → 支付成功
        "惰" to "情",   // 账单详惰 → 账单详情
        "使利" to "便利", // 使利店 → 便利店
        "狀" to "状",   // 当前狀态 → 当前状态
        "額" to "额",   // 余額宝 → 余额宝
        "帐" to "账",
        "佘" to "余"
    )

    private fun normalize(text: String): String =
        typos.fold(text) { acc, (from, to) -> acc.replace(from, to) }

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

    /** 识别付款截图并提取记账字段（保留 ML Kit 行结构与坐标，供空间配对） */
    suspend fun recognize(bitmap: Bitmap): OcrResult {
        val visionText = try {
            val recognizer = TextRecognition.getClient(
                ChineseTextRecognizerOptions.Builder().build()
            )
            try {
                val input = InputImage.fromBitmap(bitmap, 0)
                recognizer.process(input).awaitResult()
            } finally {
                recognizer.close()
            }
        } catch (e: Throwable) {
            null
        }
        val lines = visionText?.textBlocks.orEmpty()
            .flatMap { it.lines }
            .map { OcrLine(it.text, it.boundingBox) }
        if (lines.isEmpty()) return OcrResult()
        return try {
            parseLines(lines)
        } catch (e: Throwable) {
            OcrResult()
        }
    }

    /**
     * 无障碍屏幕文本行解析（磁贴一键记账）：无坐标，走整段正则 + 相邻行回退
     */
    fun parseScreenLines(lines: List<String>): OcrResult = try {
        parseLines(lines.map { OcrLine(it.trim(), null) })
    } catch (e: Throwable) {
        OcrResult()
    }

    internal fun parseLines(lines: List<OcrLine>): OcrResult {
        val rawText = lines.joinToString("\n") { it.text }
        val normText = normalize(rawText)
        return OcrResult(
            amount = extractAmount(rawText) ?: extractAmountFromLines(lines),
            merchant = extractMerchantAll(lines, normText),
            paymentMethod = extractPayment(normText),
            dateMs = extractDate(rawText),
            location = extractLocation(rawText)
        )
    }

    // ---------------- 金额 ----------------

    /**
     * 金额（整段文本）：
     * ① 标签锚定优先——「实付款 / 付款金额 / 合计」等强标签后的金额，
     *    避免优惠券页「商品 ¥30 / 优惠 -¥5 / 实付 ¥25」错取第一个 ¥
     * ② ¥/￥ 前缀（含前后负号、OCR 散落空格）
     * ③ 「xx 元」后缀
     * ④ 负号小数兜底（支付宝账单「-25.00」大字；要求带小数点，防吞日期「2026-09」）
     */
    private fun extractAmount(text: String): Double? {
        Regex(
            """(?:实付款?|付款金额|支付金额|应付金额|消费金额|交易金额|合计|总计|总额)[：:·•\s]*[-−–]?[¥￥]?\s*[-−–]?([0-9][0-9, ]*(?:[.．。] ?[0-9 ]{0,2})?)"""
        ).find(text)?.let { m ->
            amountValue(m.groupValues[1])?.let { return it }
        }
        Regex(
            """[-−–]?[¥￥]\s*[-−–]?([0-9][0-9, ]*(?:[.．。] ?[0-9 ]{0,2})?)"""
        ).find(text)?.let { m ->
            amountValue(m.groupValues[1])?.let { return it }
        }
        Regex(
            """([0-9][0-9, ]*(?:[.．。] ?[0-9 ]{0,2})?)\s*元"""
        ).find(text)?.let { m ->
            amountValue(m.groupValues[1])?.let { return it }
        }
        Regex("""[-−–]\s*([0-9][0-9,]*[.．。][0-9]{1,2})""").find(text)?.let { m ->
            amountValue(m.groupValues[1])?.let { return it }
        }
        return null
    }

    /** 金额串归一化：去千分位逗号、OCR 散落空格、全角小数点；>0 且 <10 亿才有效 */
    private fun amountValue(raw: String): Double? {
        val v = raw
            .replace(Regex("""[\s,，]"""), "")
            .replace('．', '.')
            .replace('。', '.')
            .toDoubleOrNull()
        return if (v != null && v > 0 && v < 1_000_000_000.0) v else null
    }

    /** 行级金额回退：① 金额标签同行 ② 标签下一行 ③ 独立金额行（带小数，支持 ¥ / 负号） */
    private fun extractAmountFromLines(lines: List<OcrLine>): Double? {
        val texts = lines.map { it.text }
        for (line in texts) {
            Regex(
                """(?:实付款?|付款金额|支付金额|应付金额|消费金额|交易金额|合计|总计|金额|应付|实付)[：:·•\s]*[-−–]?[¥￥]?\s*[-−–]?([0-9][0-9, ]*(?:[.．。] ?[0-9 ]{0,2})?)"""
            ).find(line)?.let { m ->
                amountValue(m.groupValues[1])?.let { return it }
            }
        }
        for (i in texts.indices) {
            if (Regex("""(实付款?|付款金额|支付金额|应付金额|消费金额|交易金额|合计|总计|金额|应付|实付)""")
                    .containsMatchIn(texts[i])
            ) {
                val next = texts.getOrNull(i + 1)?.trim() ?: continue
                Regex(
                    """^[-−–]?\s*[¥￥]?\s*[-−–]?\s*([0-9][0-9, ]*(?:[.．。] ?[0-9 ]{0,2})?)\s*元?$"""
                ).find(next)?.let { m ->
                    amountValue(m.groupValues[1])?.let { return it }
                }
            }
        }
        for (raw in texts) {
            val line = raw.trim()
            Regex(
                """^[-−–]?\s*[¥￥]?\s*[-−–]?\s*([0-9][0-9,]*[.．。] ?[0-9]{1,2})\s*元?$"""
            ).find(line)?.let { m ->
                amountValue(m.groupValues[1])?.let { return it }
            }
        }
        return null
    }

    // ---------------- 商户 ----------------

    /** 商户标签（整行仅标签，值在同行右侧或下一行） */
    private val merchantLabelRegex = Regex(
        """^(?:商户全称|商户名称|商家名称|收款方|收款人|交易对方|对方名称|收款账户|收款单位|对方|商户|商家)[：:]?\s*$"""
    )

    /** 标签同行带值（云闪付「商户全称 XX便利店」样式）；裸「商户/商家」过宽会误吞「商家订单号」，故不收录 */
    private val merchantLabelInlineRegex = Regex(
        """^(?:商户全称|商户名称|商家名称|收款方|收款人|交易对方|对方名称|收款账户|收款单位)[：:·•\s]+([^\n]{2,24})$"""
    )

    /** 商户总入口：① 标签同行值 ② 付款句式 ③ 坐标右侧配对 ④ 标签下一行（跳过金额噪声） */
    private fun extractMerchantAll(lines: List<OcrLine>, normText: String): String? {
        // ① 标签与值同行（无跨行错位风险，最可靠）
        normText.lineSequence().forEach { line ->
            merchantLabelInlineRegex.find(line)?.let { m ->
                cleanName(m.groupValues[1])?.let { return it }
            }
        }
        // ② 明确句式：「付款给X」「向X付款」
        extractMerchantPhrases(normText)?.let { return it }
        // ③ 坐标配对：标签行右侧同一水平线的行（微信/支付宝左右两列布局）
        for (i in lines.indices) {
            if (merchantLabelRegex.matches(normalize(lines[i].text))) {
                pairedRight(i, lines)?.let { raw ->
                    cleanName(raw)?.let { return it }
                }
            }
        }
        // ④ 相邻行回退（无坐标路径）：标签下一行，跳过金额/日期噪声行
        for (i in lines.indices) {
            if (merchantLabelRegex.matches(normalize(lines[i].text))) {
                for (j in 1..3) {
                    val next = lines.getOrNull(i + j)?.text ?: break
                    if (isNoiseLine(next)) continue
                    cleanName(next)?.let { return it }
                    break
                }
            }
        }
        return null
    }

    /** 「付款给X / 向X付款」句式（整段文本） */
    private fun extractMerchantPhrases(text: String): String? {
        Regex(
            """(?:已支付给|付款给|支付给|转账给|转给)[：:·•\s]*([^\n]{2,24})"""
        ).find(text)?.let { cleanName(it.groupValues[1])?.let { n -> return n } }
        Regex("""向[：:·•\s]*([^\n]{2,24}?)[：:·•\s]*(?:付款|转账|收钱)""").find(text)?.let {
            cleanName(it.groupValues[1])?.let { n -> return n }
        }
        return null
    }

    /** 坐标右侧配对：候选行需在标签行右侧（x 左界 ≥ 标签右界-8）且垂直中心差 ≤ 3 倍最大行高 */
    private fun pairedRight(labelIdx: Int, lines: List<OcrLine>): String? {
        val lb = lines[labelIdx].box ?: return null
        return lines.withIndex()
            .filter { (i, l) ->
                i != labelIdx && l.box != null && l.box!!.left >= lb.right - 8 &&
                    abs(l.box!!.centerY() - lb.centerY()) <=
                    maxOf(lb.height(), l.box!!.height()) * 3f
            }
            .minByOrNull { it.value.box!!.left }
            ?.value?.text
    }

    /** 金额 / 日期 / 订单号等噪声行（标签下方扫值时跳过） */
    private fun isNoiseLine(line: String): Boolean {
        val t = line.trim()
        if (t.isEmpty()) return true
        if (Regex("""^[-−–\s]*[¥￥]?[\d,.\s]+元?$""").matches(t)) return true
        if (Regex("""\d{4}[-/年]\d{1,2}""").containsMatchIn(t)) return true
        if (Regex("""(订单号|单号|编号|流水号)""").containsMatchIn(t)) return true
        return false
    }

    /** 商户名清理：去装饰符；纯数字/金额/日期/订单号/状态词/支付方式值视为无效 */
    private fun cleanName(raw: String): String? {
        val name = raw.substringBefore('\n').trim()
            .trimStart('·', '•', '・', ':', '：', '-', '−', ' ')
            .trim()
        if (name.length !in 2..24) return null
        if (name.contains("¥") || name.contains("￥")) return null
        if (Regex("""^[-−–\s]*[\d,.\s]+$""").matches(name)) return null
        if (Regex("""\d{4}[-/年]\d{1,2}""").containsMatchIn(name)) return null
        if (Regex("""(订单号|单号|编号|流水号)""").containsMatchIn(name)) return null
        if (name in setOf("支付成功", "付款成功", "交易成功", "已支付", "等待付款", "处理中")) return null
        // 支付方式/状态的值不可能是商户名（零钱、余额宝、花呗…；用归一化文本拦「余額额宝」类错字）
        val n = normalize(name)
        if (listOf("零钱", "余额", "花呗", "储蓄卡", "信用卡", "微信支付", "支付宝", "已收钱").any { n.contains(it) }) {
            return null
        }
        return name
    }

    // ---------------- 支付方式 / 日期 / 位置 ----------------

    /** 支付方式：页面标识（微信/支付宝）优先，其次付款方式的值（零钱→微信、余额宝/花呗→支付宝） */
    private fun extractPayment(normText: String): String? = when {
        normText.contains("微信") -> "微信"
        normText.contains("支付宝") || normText.contains("Alipay") -> "支付宝"
        normText.contains("零钱") -> "微信"
        normText.contains("余额宝") || normText.contains("余额") || normText.contains("花呗") -> "支付宝"
        normText.contains("银行卡") || normText.contains("储蓄卡") || normText.contains("信用卡") || normText.contains("银行") -> "银行卡"
        normText.contains("现金") -> "现金"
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

    /**
     * 地理位置：优先「地点/位置/地址」字段；
     * 城市模式要求「市」后跟行政区划/道路后缀（或行尾），
     * 避免把「超市(科兴店)」里的「市」当行政区划
     */
    private fun extractLocation(text: String): String? {
        Regex("""(?:地点|位置|地址|商户地址)[：:\s]*([^\n]{2,40})""").find(text)?.let {
            val loc = it.groupValues[1].trim()
            if (loc.isNotBlank()) return loc
        }
        Regex(
            """(?:[\u4e00-\u9fa5]{2,6}省)?[\u4e00-\u9fa5]{2,6}市(?:[\u4e00-\u9fa5]{1,10}?(?:区|县|镇|路|街|道|巷|号))?$""",
            RegexOption.MULTILINE
        ).find(text)?.let {
            val loc = it.groupValues[0].trim()
            if (loc.isNotBlank()) return loc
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
