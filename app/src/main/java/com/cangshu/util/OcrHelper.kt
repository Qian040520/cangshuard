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

    /** 解码长边上限：快档（常规截图一次过）与补跑档（全分辨率，见 [recognizeFromUri]） */
    private const val DECODE_PRIMARY_SIDE = 1600
    private const val DECODE_FULL_SIDE = 3200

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

    private fun normalize(text: String): String {
        var t = typos.fold(text) { acc, (from, to) -> acc.replace(from, to) }
        fuzzyWords.forEach { (re, to) -> t = t.replace(re, to) }
        return t
    }

    /**
     * 整词形近字兜底：「余额宝」被读成「余领宝 / 余颇宝 / 余額宝」时，
     * 单字错字表补不全（领/颇/颜/颖都是合法字），而它一旦漏网就会被当成商户名
     * （真机实测：全分辨率支付宝转账截图的商户位填进了「余领宝(转出资金付款)」）。
     */
    private val fuzzyWords = listOf(
        Regex("""余[领颇颜颖額類]宝""") to "余额宝",
    )

    /**
     * 从图片 URI 解码 Bitmap（按需采样压缩，防止大图 OOM）。
     *
     * @param maxSide 长边上限。默认 [DECODE_PRIMARY_SIDE]（快档）；
     *   [recognizeFromUri] 在认不出金额时会用 [DECODE_FULL_SIDE] 补跑一次，
     *   因为 ML Kit 在不同缩放下读到的字符并不相同（见那里的实测说明）。
     */
    fun decode(context: Context, uri: Uri, maxSide: Int = DECODE_PRIMARY_SIDE): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val w = bounds.outWidth
            val h = bounds.outHeight
            var sample = 1
            while (w / sample > maxSide || h / sample > maxSide) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 从相册 URI 识别付款截图：先跑快的降采样档，**金额或商户缺一项就用全分辨率补跑一次**。
     *
     * 依据是同一张支付宝截图的真机/模拟器实测：600px 档 ML Kit 读到「¥1000.00」，
     * 1206px 档读到「y1000.00」——大字货币符号的识别结果跟缩放强相关，
     * 单档必然各有漏网，这正是用户反馈「付多少钱看不到」的直接原因。
     * 反过来中文商户名是全分辨率读得更准（「轻喜职校」在低档被读成「轻喜駅校」），
     * 所以补跑结果按字段覆盖快档，缺什么补什么。两档都跑只在有缺口时发生。
     */
    suspend fun recognizeFromUri(context: Context, uri: Uri): OcrResult {
        var best = OcrResult()
        for (side in intArrayOf(DECODE_PRIMARY_SIDE, DECODE_FULL_SIDE)) {
            val bmp = decode(context, uri, side) ?: continue
            val longest = maxOf(bmp.width, bmp.height)
            val parsed = try {
                recognize(bmp)
            } finally {
                bmp.recycle()
            }
            best = merge(best, parsed)
            if (best.amount != null && best.merchant != null) return best
            // 第一档就已经是原图（没被降采样），再跑一遍同样的位图没有意义
            if (side == DECODE_PRIMARY_SIDE && longest <= DECODE_PRIMARY_SIDE) break
        }
        return best
    }

    /** 合并两档结果：后跑的高分辨率档优先，只补前一档缺的字段 */
    private fun merge(earlier: OcrResult, later: OcrResult) = OcrResult(
        amount = later.amount ?: earlier.amount,
        merchant = later.merchant ?: earlier.merchant,
        paymentMethod = later.paymentMethod ?: earlier.paymentMethod,
        dateMs = later.dateMs ?: earlier.dateMs,
        location = later.location ?: earlier.location,
    )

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
            parseLines(lines, bitmap.height)
        } catch (e: Throwable) {
            OcrResult()
        }
    }

    /**
     * 状态栏噪声：图片顶部窄带里的时间 / 运营商 / 电量碎片。
     * iOS 截图从微信聊天里点开支付宝时，状态栏左上角会写「微信」，
     * 整段文本匹配会把支付方式误判成微信（2026-09-22 真机实测）。
     * 带金额的行一律保留，避免裁掉贴顶的凭证。
     */
    private fun isStatusBarNoise(line: OcrLine, imageHeight: Int): Boolean {
        val box = line.box ?: return false
        if (box.top > imageHeight * 0.06f) return false
        return !Regex("""[¥￥]\s*[-−–]?\d|\d+[.．。]\d{1,2}""").containsMatchIn(line.text)
    }

    /**
     * 无障碍屏幕文本行解析（磁贴一键记账）：无坐标，走整段正则 + 相邻行回退
     */
    fun parseScreenLines(lines: List<String>): OcrResult = try {
        parseLines(lines.map { OcrLine(it.trim(), null) })
    } catch (e: Throwable) {
        OcrResult()
    }

    /**
     * 行 → 字段。
     * @param imageHeight 截图高度，用于圈定顶部状态栏窄带；
     *                    缺省时用所有行的最大 bottom 近似（跑批/单测路径）。
     */
    internal fun parseLines(lines: List<OcrLine>, imageHeight: Int? = null): OcrResult {
        val height = imageHeight ?: lines.maxOfOrNull { it.box?.bottom ?: 0 } ?: 0
        val kept = if (height > 0) lines.filterNot { isStatusBarNoise(it, height) } else lines
        val rawText = kept.joinToString("\n") { it.text }
        val normText = normalize(rawText)
        val amount = extractAmount(rawText) ?: extractAmountFromLines(kept)
        return OcrResult(
            amount = amount,
            merchant = extractMerchantAll(kept, normText, amount),
            paymentMethod = extractPayment(kept, normText),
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
     * ③ 「xx 元」后缀：要求金额在行尾，且跳过营销行
     *    （支付宝成功页下方一整屏广告，「29.9元 益生菌牙膏」「满30元可用」会被当成实付）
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
        val yuanSuffix = Regex(
            """(?:消费|共计|合计|实付|应付|支付|金额)?[：:·•\s]*[-−–]?([0-9][0-9, ]*(?:[.．。] ?[0-9 ]{0,2})?)\s*元\s*$"""
        )
        text.lineSequence()
            .filterNot { adNoiseRegex.containsMatchIn(it) }
            .forEach { line ->
                yuanSuffix.find(line)?.let { m ->
                    amountValue(m.groupValues[1])?.let { return it }
                }
            }
        Regex("""[-−–]\s*([0-9][0-9,]*[.．。][0-9]{1,2})""").find(text)?.let { m ->
            amountValue(m.groupValues[1])?.let { return it }
        }
        return null
    }

    /** 营销 / 推荐位行：出现在凭证页下半屏，价格不是本次实付 */
    private val adNoiseRegex = Regex("""(领|赠|红包|积分|优惠|免费|兑|可用|满\d|折扣|金币)""")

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
            // 行首装饰符：ML Kit 会把大字「¥」读成「*」；
            // 另外字母形态的误读要单独剥 —— 全分辨率支付宝截图实测读成「y1000.00」，
            // y 是合法字母，光靠「非字母数字」那条过不了，整页金额就丢了
            val line = raw.trim()
                .replaceFirst(Regex("""^[^\p{Alnum}\u4e00-\u9fa5]{0,3}"""), "")
                .replaceFirst(Regex("""^[yYvV¥￥]\s*"""), "")
                .trim()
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

    /** 商户总入口：① 标签同行值 ② 付款句式 ③ 坐标右侧配对 ④ 标签下一行 ⑤ 贴着金额的无标签版式 */
    private fun extractMerchantAll(
        lines: List<OcrLine>,
        normText: String,
        amount: Double?,
    ): String? {
        // ① 标签与值同行（无跨行错位风险，最可靠）
        normText.lineSequence().forEach { line ->
            merchantLabelInlineRegex.find(line)?.let { m ->
                cleanName(m.groupValues[1])?.let { return it }
            }
        }
        // ② 明确句式：「付款给X」「向X付款」
        extractMerchantPhrases(normText)?.let { return it }
        // ③ 坐标配对：标签行右侧同一水平线的行（微信/支付宝左右两列布局）
        //    右侧可能有多个候选（「收款方」右边既有名字也有下一行的值），按 x 从小到大逐个试，
        //    第一个通不过 cleanName 的不能直接放弃（实测会把「余额宝(转出资金付款)」挡掉真名）
        for (i in lines.indices) {
            if (merchantLabelRegex.matches(normalize(lines[i].text))) {
                pairedRightCandidates(i, lines).forEach { raw ->
                    cleanName(raw)?.let { return it }
                }
            }
        }
        // ④ 相邻行回退（无坐标路径）：标签下一行，跳过金额/日期/其他字段标签噪声
        for (i in lines.indices) {
            if (merchantLabelRegex.matches(normalize(lines[i].text))) {
                for (j in 1..3) {
                    val next = lines.getOrNull(i + j)?.text ?: break
                    if (isNoiseLine(next)) continue
                    // 通不过 cleanName 的（比如「余领宝(转出资金付款)」这种被误读的支付方式值）
                    // 不能就此收手，继续往下找真正的名字行
                    cleanName(next)?.let { return it }
                }
            }
        }
        // ⑤ 「支付成功」页无标签版式：商户名靠与金额的空间关系定位
        merchantNearAmount(lines, amount)?.let { return it }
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

    /** 坐标右侧候选：标签行右侧同一水平线的行，按 x 由近到远排（左列标签 → 右列值布局） */
    private fun pairedRightCandidates(labelIdx: Int, lines: List<OcrLine>): List<String> {
        val lb = lines[labelIdx].box ?: return emptyList()
        return lines.withIndex()
            .filter { (i, l) ->
                i != labelIdx && l.box != null && l.box!!.left >= lb.right - 8 &&
                    abs(l.box!!.centerY() - lb.centerY()) <=
                    maxOf(lb.height(), l.box!!.height()) * 3f
            }
            .sortedBy { it.value.box!!.left }
            .map { it.value.text }
    }

    /**
     * 无标签版式的商户名（微信/支付宝「支付成功」页只写名字不写「收款方」）：
     * ① 大字金额正上方、水平重叠的那一行 —— 微信「轻喜职校 / ¥600.00」
     * ② 与同值金额同一水平线且居左的行 —— 支付宝「哒哒 …… ¥1000.00」
     * 无坐标（无障碍一键记账路径）退化为「金额行的上一行」。
     */
    private fun merchantNearAmount(lines: List<OcrLine>, amount: Double?): String? {
        if (amount == null) return null
        val amountIdx = lines.indices.filter { lineValueOf(lines[it].text) == amount }
        if (amountIdx.isEmpty()) return null
        if (lines.all { it.box == null }) {
            return lines.getOrNull(amountIdx.first() - 1)?.text?.let { cleanName(it) }
        }
        // ① 正上方最近行（间距不超过 3 倍金额行高，避免抓到页头的「支付成功」）
        val above = amountIdx.mapNotNull { i ->
            val a = lines[i].box ?: return@mapNotNull null
            lines.withIndex()
                .filter { (j, l) ->
                    j != i && l.box != null &&
                        l.box!!.bottom in (a.top - a.height() * 3f).toInt()..(a.top + 2) &&
                        horizontalOverlap(l.box!!, a) >= 0.4f
                }
                .maxByOrNull { it.value.box!!.bottom }
                ?.value?.text
        }.firstNotNullOfOrNull { cleanName(it) }
        above?.let { return it }
        // ② 同排居左：找到「值等于金额」的行，取它左边同一水平线上最靠右的那一行
        val left = amountIdx.mapNotNull { i ->
            val a = lines[i].box ?: return@mapNotNull null
            lines.withIndex()
                .filter { (j, l) ->
                    j != i && l.box != null && l.box!!.right <= a.left + 2 &&
                        abs(l.box!!.centerY() - a.centerY()) <= maxOf(a.height(), l.box!!.height()) * 1.5f
                }
                .maxByOrNull { it.value.box!!.right }
                ?.value?.text
        }.firstNotNullOfOrNull { cleanName(it) }
        return left
    }

    /** 行内最后一个数字（用于把「¥1000.00」「Y 1000.00」这类行与已识别金额对齐） */
    private fun lineValueOf(text: String): Double? =
        Regex("""[0-9][0-9,]*[.．。]?[0-9]{0,2}""").findAll(text).lastOrNull()
            ?.groupValues?.get(0)?.let { amountValue(it) }

    private fun horizontalOverlap(a: Rect, b: Rect): Float {
        val inter = minOf(a.right, b.right) - maxOf(a.left, b.left)
        val narrow = minOf(a.width(), b.width()).coerceAtLeast(1)
        return (if (inter < 0) 0 else inter) / narrow.toFloat()
    }

    /** 金额 / 日期 / 订单号 / 其他字段标签等噪声行（标签下方扫值时跳过） */
    private fun isNoiseLine(line: String): Boolean {
        val t = normalize(line).trim()
        if (t.isEmpty()) return true
        if (Regex("""^[-−–\s]*[¥￥]?[\d,.\s]+元?$""").matches(t)) return true
        if (Regex("""\d{4}[-/年]\d{1,2}""").containsMatchIn(t)) return true
        if (Regex("""(订单号|单号|编号|流水号)""").containsMatchIn(t)) return true
        // 左右两列布局下「收款方」的下一行往往是「付款方式」这类兄弟标签，不能当值
        if (fieldLabelRegex.matches(t)) return true
        return false
    }

    /** 付款方式类标签（整行只有标签），值是渠道名；「付款时间」不在此列 */
    private val paymentLabelRegex = Regex("""^(?:付款方式|付款渠道|支付渠道|交易方式|支付方式)$""")

    /** 凭证页的字段标签（整行只有标签），值在同排右侧或下一行 */
    private val fieldLabelRegex = Regex(
        "^(?:付款方式|付款渠道|支付渠道|交易方式|支付方式|付款时间|支付时间|交易时间|下单时间|" +
            "收款方|收款人|商户|商品说明|服务说明|服务内容|账单详情|当前状态|地点|位置|备注|账户|币种)$"
    )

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

    /**
     * 支付方式：
     * ① 先认「付款方式 / 交易方式」标签的值（零钱→微信、余额宝/账户余额→支付宝、卡→银行卡），
     *    这是页面上最强的证据；
     * ② 再退回页面标识词（微信/支付宝…）。
     * 顺序不能反：支付宝成功页顶部状态栏可能写着「微信」（从聊天里点开），
     * 广告位里也会出现「支付宝积分」，只按关键词优先级会选错（2026-09-22 真机实测）。
     */
    private fun extractPayment(lines: List<OcrLine>, normText: String): String? {
        paymentLabelValue(lines)?.let { return it }
        return paymentFromBrandWords(normText)
    }

    /** 「付款方式」标签的值：同行写法 → 坐标右侧 → 下一行（无坐标路径） */
    private fun paymentLabelValue(lines: List<OcrLine>): String? {
        for (i in lines.indices) {
            val t = normalize(lines[i].text).trim()
            Regex("""^(?:付款方式|付款渠道|支付渠道|交易方式|支付方式)[：:·•\s]+(.+)$""").find(t)?.let { m ->
                paymentFromValue(m.groupValues[1])?.let { return it }
            }
            if (!paymentLabelRegex.matches(t)) continue
            if (lines[i].box != null) {
                pairedRightCandidates(i, lines).forEach { raw ->
                    paymentFromValue(normalize(raw))?.let { return it }
                }
            } else {
                for (j in 1..2) {
                    val next = lines.getOrNull(i + j)?.text?.trim() ?: break
                    if (isNoiseLine(next)) continue
                    paymentFromValue(normalize(next))?.let { return it }
                    break
                }
            }
        }
        return null
    }

    /** 付款方式的值 → 渠道；纯数字（余额金额）不算值 */
    private fun paymentFromValue(raw: String): String? {
        val v = raw.trim()
        if (v.isEmpty()) return null
        if (Regex("""^[\d,.]+\s*元?$""").matches(v)) return null
        return paymentFromBrandWords(v)
    }

    private fun paymentFromBrandWords(text: String): String? = when {
        text.contains("微信") -> "微信"
        text.contains("支付宝") || text.contains("Alipay") -> "支付宝"
        text.contains("零钱") -> "微信"
        text.contains("余额宝") || text.contains("余额") || text.contains("花呗") -> "支付宝"
        text.contains("银行卡") || text.contains("储蓄卡") || text.contains("信用卡") ||
            text.contains("银行") -> "银行卡"
        text.contains("云闪付") -> "云闪付"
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
            // 「永辉超市」「…超市(科兴店)」行尾的「市」是店名用字，不是行政区划；
            // 只有带省/自治区前缀，或「市」后还跟着区县路号的才算位置
            val isRegion = loc.contains("省") || loc.contains("自治区") || loc.contains("自治州") ||
                Regex("""市[\u4e00-\u9fa5]{1,10}(?:区|县|镇|路|街|道|巷|号)""").containsMatchIn(loc)
            if (loc.isNotBlank() && isRegion) return loc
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
