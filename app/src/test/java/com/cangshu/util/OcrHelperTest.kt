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
}
