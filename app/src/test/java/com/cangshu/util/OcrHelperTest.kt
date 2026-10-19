package com.cangshu.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/**
 * OcrHelper.parseScreenLines 纯字符串解析单测：
 * 金额 / 商户 / 支付方式 / 日期 / 位置 五类字段。
 */
class OcrHelperTest {

    @Test
    fun amount_withYuanPrefix() {
        assertEquals(25.5, OcrHelper.parseScreenLines(listOf("实付 ¥25.50")).amount!!, 0.001)
    }

    @Test
    fun amount_withYuanSuffix() {
        assertEquals(36.8, OcrHelper.parseScreenLines(listOf("消费 36.80元")).amount!!, 0.001)
    }

    @Test
    fun amount_withThousandsSeparator() {
        assertEquals(1234.56, OcrHelper.parseScreenLines(listOf("实付 ¥1,234.56")).amount!!, 0.001)
    }

    @Test
    fun amount_withThousandsSeparatorAndYuan() {
        assertEquals(1234.0, OcrHelper.parseScreenLines(listOf("消费 1,234元")).amount!!, 0.001)
    }

    @Test
    fun amount_fromKeywordNextLine() {
        assertEquals(88.0, OcrHelper.parseScreenLines(listOf("应付金额", "88.00")).amount!!, 0.001)
    }

    @Test
    fun amount_ignoresNonAmountText() {
        assertNull(OcrHelper.parseScreenLines(listOf("欢迎使用")).amount)
    }

    // ---- 金额缺陷回归（2026-09 修复）----

    @Test
    fun amount_prefersLabeledTotalOverFirstYuan() {
        // 优惠券页：第一个 ¥ 是商品价 30，应取「实付款」标签后的 25
        assertEquals(
            25.0,
            OcrHelper.parseScreenLines(listOf("商品金额 ¥30.00", "优惠 -¥5.00", "实付款 ¥25.00")).amount!!,
            0.001
        )
    }

    @Test
    fun amount_negativeStandalone() {
        // 支付宝账单详情大字「-25.00」（无 ¥ 无「元」）
        assertEquals(25.0, OcrHelper.parseScreenLines(listOf("账单详情", "-25.00")).amount!!, 0.001)
    }

    @Test
    fun amount_negativeWithYuanPrefix() {
        assertEquals(25.0, OcrHelper.parseScreenLines(listOf("微信支付凭证", "-¥25.00")).amount!!, 0.001)
    }

    @Test
    fun amount_ocrSpacesInsideNumber() {
        // OCR 把大字金额拆成「¥2 5.00」
        assertEquals(25.0, OcrHelper.parseScreenLines(listOf("实付款 ¥2 5.00")).amount!!, 0.001)
    }

    @Test
    fun amount_decimalPointWithSpaces() {
        assertEquals(25.0, OcrHelper.parseScreenLines(listOf("¥25 . 00")).amount!!, 0.001)
    }

    @Test
    fun amount_dateNotMistakenAsNegative() {
        // 日期「2026-09-08」里的 -09 不能被当成负号金额
        assertNull(OcrHelper.parseScreenLines(listOf("付款时间 2026-09-08 14:30")).amount)
    }

    @Test
    fun amount_labeledNextLine() {
        // 「付款金额」标签与金额分行（云闪付样式）
        assertEquals(
            25.0,
            OcrHelper.parseScreenLines(listOf("支付金额", "¥25.00")).amount!!,
            0.001
        )
    }

    @Test
    fun merchant_fromPayToLine() {
        assertEquals("星巴克咖啡", OcrHelper.parseScreenLines(listOf("付款给 星巴克咖啡")).merchant)
    }

    @Test
    fun merchant_fromXiangXPayLine() {
        assertEquals("京东商城", OcrHelper.parseScreenLines(listOf("向 京东商城 付款")).merchant)
    }

    @Test
    fun merchant_fromCollectorNextLine() {
        assertEquals("美团外卖", OcrHelper.parseScreenLines(listOf("收款方", "美团外卖")).merchant)
    }

    // ---- 商户缺陷回归（2026-09 修复）----

    @Test
    fun merchant_fullNameLabelNotPolluted() {
        // 微信支付凭证「商户全称 XX店」：不能把「全称 XX店」当名字
        assertEquals("XX便利店", OcrHelper.parseScreenLines(listOf("商户全称 XX便利店")).merchant)
    }

    @Test
    fun merchant_fullNameLabelNextLine() {
        // 「商户全称」标签与名字分行（云闪付样式）
        assertEquals("XX便利店", OcrHelper.parseScreenLines(listOf("商户全称", "XX便利店")).merchant)
    }

    @Test
    fun merchant_payToWithDotDecorator() {
        // 微信成功页「付款给 · 星巴克」：去掉 · 前缀
        assertEquals("星巴克咖啡", OcrHelper.parseScreenLines(listOf("付款给 · 星巴克咖啡")).merchant)
    }

    @Test
    fun merchant_orderNumberLineIgnored() {
        // 「商家订单号」纯数字行不能被当成商户名
        assertEquals(
            "美团外卖",
            OcrHelper.parseScreenLines(listOf("商家订单号 2026090812345678", "收款方", "美团外卖")).merchant
        )
    }

    @Test
    fun merchant_alipayDetailPage() {
        // 支付宝账单详情：负号大字金额 + 收款方分行 + 商家订单号
        val result = OcrHelper.parseScreenLines(
            listOf(
                "账单详情",
                "-25.00",
                "付款方式 余额宝",
                "付款时间 2026-09-08 14:30",
                "商家订单号 20260908220014",
                "收款方",
                "华润万家超市（科兴店）"
            )
        )
        assertEquals(25.0, result.amount!!, 0.001)
        assertEquals("华润万家超市（科兴店）", result.merchant)
    }

    @Test
    fun merchant_wechatVoucherPage() {
        // 微信支付凭证：-¥ 金额 + 商户全称 + 交易单号
        val result = OcrHelper.parseScreenLines(
            listOf(
                "微信支付凭证",
                "-¥25.00",
                "当前状态 已支付",
                "付款时间 2026-09-08 14:30:25",
                "付款方式 零钱",
                "商户全称 深圳全家便利店",
                "交易单号 420000238820260908"
            )
        )
        assertEquals(25.0, result.amount!!, 0.001)
        assertEquals("深圳全家便利店", result.merchant)
    }

    // ---- E2E 实测缺陷回归（2026-09-08 二轮：坐标配对 / OCR 错字 / 位置误判）----

    @Test
    fun merchant_ocrTypoLabel() {
        // OCR 把「收款方」识别成「收歉方」——标签判定需容错
        assertEquals(
            "华润万家超市",
            OcrHelper.parseScreenLines(listOf("收歉方", "华润万家超市")).merchant
        )
    }

    @Test
    fun merchant_labelNextLineAmountSkipped() {
        // 左右两列布局下拼接顺序错乱：标签下一行是别的行的金额，应跳过噪声行再取
        val result = OcrHelper.parseScreenLines(
            listOf("收歉方", "-25.00", "2026-09-08 14:30", "华润万家超市（科兴店）")
        )
        assertEquals("华润万家超市（科兴店）", result.merchant)
    }

    @Test
    fun merchant_phrasePreferredOverColumnLabels() {
        // 微信成功页：句式「付款给·星巴克咖啡」优先于左右列标签配对
        // （拼接顺序下「商户全称」的下一行是标题「支付戍功」，不能取它）
        val result = OcrHelper.parseScreenLines(
            listOf(
                "支付戍功",
                "25.00",
                "付款给·星巴克咖啡",
                "当前狀态",
                "商户全称",
                "已支付"
            )
        )
        assertEquals("星巴克咖啡", result.merchant)
    }

    @Test
    fun merchant_orderNumberValueRejected() {
        // 标签下一行是订单号数字串，必须拒绝而非当商户名
        assertEquals(
            "美团外卖",
            OcrHelper.parseScreenLines(
                listOf("收款方", "202609082200142345678", "美团外卖")
            ).merchant
        )
    }

    @Test
    fun paymentMethod_lingqian() {
        // 付款方式的值：零钱 → 微信
        assertEquals("微信", OcrHelper.parseScreenLines(listOf("付款方式 零钱")).paymentMethod)
    }

    @Test
    fun paymentMethod_yuebao() {
        // 付款方式的值：余额宝 → 支付宝（含「余額宝」繁体错字归一化）
        assertEquals("支付宝", OcrHelper.parseScreenLines(listOf("付款方式 余額宝")).paymentMethod)
    }

    @Test
    fun location_supermarketNameNotLocation() {
        // 「华润万家超市(科兴店)」里的「市」不是行政区划，不能当位置
        assertNull(
            OcrHelper.parseScreenLines(listOf("华润万家超市(科兴店)", "收款方")).location
        )
    }

    @Test
    fun paymentMethod_wechat() {
        assertEquals("微信", OcrHelper.parseScreenLines(listOf("微信支付 25.00")).paymentMethod)
    }

    @Test
    fun paymentMethod_alipay() {
        assertEquals("支付宝", OcrHelper.parseScreenLines(listOf("支付宝")).paymentMethod)
    }

    @Test
    fun paymentMethod_bankCard() {
        assertEquals("银行卡", OcrHelper.parseScreenLines(listOf("招商银行储蓄卡")).paymentMethod)
    }

    @Test
    fun date_fullChineseFormat() {
        val result = OcrHelper.parseScreenLines(listOf("交易时间 2026年08月22日 14:30"))
        assertNotNull(result.dateMs)
        val cal = Calendar.getInstance().apply { timeInMillis = result.dateMs!! }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(7, cal.get(Calendar.MONTH)) // 0-based 8月
        assertEquals(22, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun date_dashFormat() {
        val result = OcrHelper.parseScreenLines(listOf("2026-08-22 14:30:05"))
        assertNotNull(result.dateMs)
        val cal = Calendar.getInstance().apply { timeInMillis = result.dateMs!! }
        assertEquals(2026, cal.get(Calendar.YEAR))
    }

    @Test
    fun location_fromAddressField() {
        assertEquals(
            "新疆昌吉市",
            OcrHelper.parseScreenLines(listOf("地址 新疆昌吉市")).location
        )
    }

    @Test
    fun location_fromCityPattern() {
        val result = OcrHelper.parseScreenLines(listOf("新疆维吾尔自治区昌吉市延安北路"))
        assertTrue(!result.location.isNullOrBlank())
    }

    // ---- 2026-09-22 真机三张付款截图暴露的缺陷（无坐标路径同样要成立）----

    @Test
    fun amount_yuanGlyphMisreadAsAsterisk() {
        // ML Kit 把大字「¥」读成「*」：不能因此整页丢金额
        assertEquals(
            600.0,
            OcrHelper.parseScreenLines(listOf("支付成功", "轻喜职校", "*600.00", "完成")).amount!!,
            0.001
        )
    }

    @Test
    fun amount_adYuanSuffixNeverWins() {
        // 支付宝成功页下方整屏广告：「29.9元 …」「满30元可用」都不能当实付
        val r = OcrHelper.parseScreenLines(
            listOf("支付成功", "哒哒", "1000.00", "29.9元 益生菌美白去牙渍牙膏", "满30元可用")
        )
        assertEquals(1000.0, r.amount!!, 0.001)
    }

    @Test
    fun merchant_wechatSuccessPageAboveAmount() {
        // 微信成功页没有「收款方」标签，商户名就在大字金额上一行
        assertEquals(
            "轻喜职校",
            OcrHelper.parseScreenLines(listOf("支付成功", "轻喜职校", "¥600.00", "完成")).merchant
        )
    }

    @Test
    fun payment_labelValueBeatsStrayBrandWord() {
        // 页面里飘着「微信」字样时，付款方式标签的值优先
        val r = OcrHelper.parseScreenLines(listOf("领微信红包", "支付成功", "¥1000.00", "付款方式 账户余额"))
        assertEquals("支付宝", r.paymentMethod)
    }

    @Test
    fun payment_skipsSiblingLabel() {
        // 「付款方式」下一行是「交易方式」这种兄弟标签时要继续往下找值
        assertEquals(
            "银行卡",
            OcrHelper.parseScreenLines(listOf("付款方式", "交易方式", "储蓄卡(8823)")).paymentMethod
        )
    }

    @Test
    fun location_supermarketMerchantNotCity() {
        // 「永辉超市」行尾的「市」是店名用字，不能当地理位置
        val r = OcrHelper.parseScreenLines(listOf("支付成功", "永辉超市", "¥88.00"))
        assertEquals("永辉超市", r.merchant)
        assertNull(r.location)
    }

    // ---- 2026-10-19 真机第二轮反馈：微信转账截图读不到金额 ----

    @Test
    fun amount_yuanGlyphMisreadAsLetterY() {
        // 同一张支付宝截图：600px 档 ML Kit 读成「¥1000.00」，1206px 全分辨率读成「y1000.00」。
        // 字母 y 是合法字符，光放行首装饰符过不了，整页金额就丢了
        val r = OcrHelper.parseScreenLines(
            listOf("支付成功", "哒哒", "y1000.00", "付款方式", "账户余额")
        )
        assertEquals(1000.0, r.amount!!, 0.001)
        assertEquals("哒哒", r.merchant)
    }

    @Test
    fun merchant_paymentValueWithOcrTypoSkipped() {
        // 「余额宝」被读成「余领宝」时不能当商户名，要继续往下找真名
        assertEquals(
            "明新(**新)",
            OcrHelper.parseScreenLines(
                listOf("转账成功", "¥100.00", "收款方", "余领宝(转出资金付款)", "明新(**新)")
            ).merchant
        )
    }
}
