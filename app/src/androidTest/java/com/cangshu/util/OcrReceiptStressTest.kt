package com.cangshu.util

import android.graphics.Rect
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

/**
 * 记账「付款截图 → 字段」解析层 100 轮跑批。
 *
 * 五种版式按 2026-09-22 真机 ML Kit 实测的行序与坐标框复刻：
 * ① 微信支付成功页（无标签，商户名贴在大字金额上方，¥ 常被读成 *）
 * ② 支付宝支付成功页（整屏广告 + 状态栏「微信」干扰 + 左右两列）
 * ③ 支付宝转账成功页（左列标签，右侧同排既有名字也压着下一行的值）
 * ④ 微信支付凭证页（标签同行带值）
 * ⑤ 支付宝账单详情页（标签与值分行，靠相邻行回退）
 *
 * 每轮随机商户 / 金额 / 日期格式 / 支付方式 / 广告条数 / 货币符号误读形态，
 * 断言五个字段全部命中预期。同一批数据再去掉坐标跑一遍
 * （磁贴一键记账走无障碍文本，没有 boundingBox）。纯解析不含 OCR，毫秒级。
 */
@RunWith(AndroidJUnit4::class)
class OcrReceiptStressTest {

    private val rnd = Random(20260922L)

    private val merchants = listOf(
        "轻喜职校", "全家便利店", "华润万家超市（科兴店）", "美团外卖", "星巴克咖啡",
        "罗森便利店", "叮咚买菜", "滴滴出行", "山姆会员店", "盒马鲜生",
        "肯德基餐厅", "海底捞火锅", "奈雪的茶", "名创优品", "小米之家",
        "永辉超市", "COSTCO开市客", "链家地产", "蔚来超充站", "宠物诊所",
    )

    private val payValues = listOf(
        "账户余额" to "支付宝", "余额宝" to "支付宝", "花呗" to "支付宝",
        "零钱" to "微信", "储蓄卡(8823)" to "银行卡", "现金" to "现金",
    )

    private data class Round(
        val layout: String,
        val height: Int,
        val lines: List<OcrHelper.OcrLine>,
        val amount: Double,
        val merchant: String?,
        val payment: String?,
        val hasDate: Boolean,
    )

    // ---------------- 数据生成 ----------------

    private fun money(): Pair<Double, String> {
        val v = rnd.nextInt(1, 999_990) / 100.0
        val text = if (v >= 1000 && rnd.nextBoolean()) {
            String.format(Locale.US, "%,.2f", v)
        } else {
            String.format(Locale.US, "%.2f", v)
        }
        return v to text
    }

    private fun dateText(): String {
        val cal = Calendar.getInstance().apply {
            set(2026, rnd.nextInt(0, 12), rnd.nextInt(1, 29), rnd.nextInt(0, 24), rnd.nextInt(0, 60), 0)
        }
        val y = cal.get(Calendar.YEAR)
        val mo = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        val hh = cal.get(Calendar.HOUR_OF_DAY)
        val mm = cal.get(Calendar.MINUTE)
        return when (rnd.nextInt(0, 3)) {
            0 -> String.format(Locale.US, "%04d-%02d-%02d %02d:%02d", y, mo, d, hh, mm)
            1 -> String.format(Locale.US, "%04d年%02d月%02d日 %02d:%02d", y, mo, d, hh, mm)
            else -> String.format(Locale.US, "%02d月%02d日 %02d:%02d", mo, d, hh, mm)
        }
    }

    private fun line(text: String, l: Int, t: Int, r: Int, b: Int) =
        OcrHelper.OcrLine(text, Rect(l, t, r, b))

    // ---------------- 五种版式 ----------------

    /**
     * 大字货币符号的误读形态：真机实测同一张图 600px 档读成「¥1000.00」、
     * 1206px 全分辨率档读成「y1000.00」，字母与符号都得当成正常输入来跑。
     */
    private fun currencyGlyph(): String = listOf("¥", "￥", "*", "", "y", "Y ")[rnd.nextInt(0, 6)]

    /** ① 微信支付成功页：只有「支付成功 / 商户名 / ¥金额 / 完成」 */
    private fun wechatSuccess(): Round {
        val m = merchants.random(rnd)
        val (amount, aText) = money()
        val glyph = currencyGlyph()
        return Round(
            layout = "微信成功页",
            height = 2340,
            lines = listOf(
                line("16:39", 100, 40, 270, 90),
                line("令 5G 100", 760, 40, 1020, 90),
                line("支付成功", 430, 170, 650, 230),
                line(m, 400, 470, 680, 540),
                line("$glyph$aText", 300, 580, 780, 720),
                line("完成", 450, 1900, 630, 1970),
                line("小红书号：5400065526", 780, 2280, 1050, 2320),
            ),
            amount = amount, merchant = m, payment = null, hasDate = false,
        )
    }

    /** ② 支付宝支付成功页：状态栏「微信」+ 大字金额 + 同排商户 + 付款方式 + 整屏广告 */
    private fun alipaySuccess(): Round {
        val m = merchants.random(rnd)
        val (amount, aText) = money()
        val (payValue, payExpect) = payValues.random(rnd)
        val ads = (0 until rnd.nextInt(2, 6)).map { i ->
            val y = 800 + i * 110
            when (i % 3) {
                0 -> line("29.9元 益生菌美白去牙渍牙膏", 110, y, 700, y + 40)
                1 -> line("+20 支付宝积分", 110, y, 500, y + 40)
                else -> line("满30元可用 去领取红包", 110, y, 560, y + 40)
            }
        }
        return Round(
            layout = "支付宝成功页",
            height = 2340,
            lines = listOf(
                line("微信", 30, 90, 120, 140),
                line("00:48", 130, 50, 290, 110),
                line("支付成功", 460, 260, 620, 310),
                line("${currencyGlyph()}$aText", 280, 360, 800, 500),
                line(m, 60, 580, 260, 630),
                line("Y $aText", 820, 585, 1030, 635),
                line("付款方式", 60, 650, 210, 700),
                line(payValue, 860, 655, 1030, 705),
            ) + ads + listOf(
                line("完成", 470, 2100, 610, 2160),
            ),
            amount = amount, merchant = m, payment = payExpect, hasDate = false,
        )
    }

    /** ③ 支付宝转账成功页：左列标签、右列同排值，值区还压着下一行的值 */
    private fun alipayTransfer(): Round {
        val m = "明新(**" + rnd.nextInt(10, 99) + ")"
        val (amount, aText) = money()
        // 「余额宝」的真机高频误读形态，全部都要被认成支付方式而不是商户名
        val yue = listOf(
            "余额宝(转出资金付款)", "余领宝(转出资金付款)", "余額宝(转出资金付款)", "余颇宝(转出资金付款)"
        )[rnd.nextInt(0, 4)]
        return Round(
            layout = "支付宝转账页",
            height = 1920,
            lines = listOf(
                line("晚上9:51", 20, 10, 140, 40),
                line("令 62", 400, 8, 520, 30),
                line("转账成功", 225, 122, 312, 143),
                line("¥$aText", 147, 168, 388, 226),
                line("收款方", 38, 284, 96, 303),
                line("交易方式", 38, 325, 119, 344),
                line(yue, 297, 325, 500, 344),
                line(m, 405, 280, 497, 304),
                line("立即通知收款人", 30, 386, 168, 404),
                line("信息准确，对账无忧", 133, 482, 294, 500),
                line("+1支付宝积分", 100, 617, 231, 639),
                line("完成", 246, 885, 294, 907),
            ),
            amount = amount, merchant = m, payment = "支付宝", hasDate = false,
        )
    }

    /** ④ 微信支付凭证页：标签同行带值 */
    private fun wechatVoucher(): Round {
        val m = merchants.random(rnd)
        val (amount, aText) = money()
        val neg = if (rnd.nextBoolean()) "-" else ""
        return Round(
            layout = "微信支付凭证",
            height = 2340,
            lines = listOf(
                line("微信支付凭证", 380, 200, 700, 260),
                line("$neg¥$aText", 360, 320, 720, 420),
                line("当前状态 已支付", 80, 520, 420, 570),
                line("付款时间 ${dateText()}", 80, 620, 560, 670),
                line("付款方式 零钱", 80, 720, 420, 770),
                line("商户全称 $m", 80, 820, 520, 870),
                line("交易单号 4200002388202609081234", 80, 920, 800, 970),
            ),
            amount = amount, merchant = m, payment = "微信", hasDate = true,
        )
    }

    /** ⑤ 支付宝账单详情页：标签与值分行，靠同排坐标或相邻行取值 */
    private fun alipayDetail(): Round {
        val m = merchants.random(rnd)
        val (amount, aText) = money()
        val (payValue, payExpect) = payValues.random(rnd)
        return Round(
            layout = "支付宝账单详情",
            height = 2340,
            lines = listOf(
                line("账单详情", 440, 200, 640, 250),
                line("-$aText", 400, 320, 680, 420),
                line("付款方式", 80, 560, 240, 610),
                line(payValue, 800, 565, 1000, 615),
                line("付款时间", 80, 660, 240, 710),
                line(dateText(), 700, 665, 1000, 715),
                line("商家订单号", 80, 760, 280, 810),
                line("2026090822001423456789", 600, 765, 1000, 815),
                line("收款方", 80, 860, 200, 910),
                line(m, 760, 865, 1000, 915),
            ),
            amount = amount, merchant = m, payment = payExpect, hasDate = true,
        )
    }

    // ---------------- 跑批 ----------------

    private val builders = listOf(
        ::wechatSuccess, ::alipaySuccess, ::alipayTransfer, ::wechatVoucher, ::alipayDetail
    )

    private fun rounds(): List<Round> =
        (1..100).map { builders[(it - 1) % builders.size]() }

    @Test
    fun oneHundredRoundsWithCoordinates() {
        runRounds(rounds(), withBoxes = true)
    }

    /**
     * 无坐标 = 磁贴一键记账读无障碍文本：左右两列会被拉平，
     * 只有「标签 + 下一行值 / 标签同行值 / 金额上一行」三种版式取得到值，
     * 两个支付宝成功页版式在此路径下拿不到商户名，不参与断言。
     */
    @Test
    fun oneHundredRoundsWithoutCoordinates() {
        val flat = rounds()
            .filterNot { it.layout == "支付宝成功页" || it.layout == "支付宝转账页" }
            .map { Round(it.layout, it.height, it.lines.map { l -> OcrHelper.OcrLine(l.text, null) }, it.amount, it.merchant, it.payment, it.hasDate) }
        runRounds(flat, withBoxes = false)
    }

    private fun runRounds(rounds: List<Round>, withBoxes: Boolean) {
        val failures = mutableListOf<String>()
        val t0 = System.currentTimeMillis()
        rounds.forEachIndexed { i, r ->
            val res = OcrHelper.parseLines(r.lines, r.height)
            val tag = "#${i + 1} ${r.layout}"
            if (res.amount != r.amount) failures += "$tag 金额 期望 ${r.amount} 实际 ${res.amount}"
            if (res.merchant != r.merchant) failures += "$tag 商户 期望 ${r.merchant} 实际 ${res.merchant}"
            if (res.paymentMethod != r.payment) {
                failures += "$tag 支付方式 期望 ${r.payment} 实际 ${res.paymentMethod}"
            }
            if (r.hasDate != (res.dateMs != null)) {
                failures += "$tag 日期 期望有=${r.hasDate} 实际 ${res.dateMs}"
            }
            if (res.location != null) failures += "$tag 位置 期望 null 实际 ${res.location}"
        }
        val cost = System.currentTimeMillis() - t0
        Log.d("OcrStress", "${if (withBoxes) "有坐标" else "无坐标"} ${rounds.size} 轮，${cost}ms，失败 ${failures.size}")
        if (failures.isNotEmpty()) {
            throw AssertionError(
                "解析失败 ${failures.size}/${rounds.size} 轮：\n" + failures.take(30).joinToString("\n")
            )
        }
        assertTrue(failures.isEmpty())
    }
}
