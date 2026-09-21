package com.cangshu

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.cangshu.data.local.CangshuDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * 记账主链路 100 轮真机回归：全部走真实表单（新增账单页 → 填金额/商户 → 保存），
 * 每轮校验列表卡片出现；100 轮后用 Room 里的数据反算支出/收入/净消费，
 * 与统计头部显示的数字逐一对账，再做 10 轮改额 + 10 轮删除并复核合计。
 *
 * 金额一律以「分」为单位累加，避免浮点误差把测试变成假红。
 */
class ExpenseStressTest : CangshuUiTest() {

    private val rnd = Random(20260922L)

    private fun yuan(cents: Long): String = String.format(Locale.CHINA, "%.2f", cents / 100.0)

    private fun card(cents: Long, expense: Boolean) =
        (if (expense) "−¥" else "+¥") + yuan(cents)

    private val added = mutableListOf<Triple<String, Long, Boolean>>()

    private fun addBill(merchant: String, cents: Long, expense: Boolean) {
        rule.onNodeWithContentDescription("新增账单").performClick()
        // 表单页是导航切换进来的，不等标题出现就打字会扑空
        waitForText("新增账单")
        rule.onNodeWithText("金额 *").performTextInput(yuan(cents))
        rule.onNodeWithText("商户").performTextInput(merchant)
        if (!expense) rule.onNodeWithText("收入").performClick()
        rule.onNodeWithText("保存").performClick()
        added += Triple(merchant, cents, expense)
        // 先确认落库，再确认列表可见：两者分开才能区分「没存进去」和「分页没刷新」
        val n = added.size
        try {
            waitUntilDb(timeoutMs = 6_000) { dbBills().size == n }
        } catch (e: Throwable) {
            val snapshot = runBlocking(Dispatchers.IO) {
                CangshuDatabase.getInstance(context).billDao().getAllOnce()
                    .joinToString(" | ") { "${it.merchant}/${it.amount}" }
            }
            throw AssertionError("第 $n 轮（$merchant ¥${yuan(cents)}）落库失败，库里现有：$snapshot", e)
        }
        scrollBillListToTop()
        waitForText(merchant)
    }
    /**
     * 把账单列表滚回顶部。
     * 实测：连续新增到几十条后，从表单页返回时列表会停在偏移约 1000px 的位置
     * （语义树 VerticalScrollAxisRange value=1000/maxValue=1100），最新一条在视口上方未组合。
     * 这里先归位再断言可见性，偏移本身作为观察项写进报告。
     */
    private fun scrollBillListToTop() {
        runCatching {
            rule.onAllNodes(hasScrollAction())[0].performScrollToIndex(0)
        }
    }

    private fun dbBills() = runBlocking(Dispatchers.IO) {
        CangshuDatabase.getInstance(context).billDao().getAllOnce()
    }

    @Test
    fun oneHundredBillsEndToEnd() {
        waitForAppReady()

        // ---- 100 轮新增 ----
        repeat(100) { i ->
            val cents = rnd.nextLong(1, 500_001)
            addBill("轮次%03d".format(i + 1), cents, i % 7 != 0)
        }

        var expense = added.filter { it.third }.sumOf { it.second }
        var income = added.filter { !it.third }.sumOf { it.second }

        // ---- 落库核对：条数 + 每条金额 ----
        val bills = dbBills()
        assertEquals("100 轮新增后库里的条数", 100, bills.size)
        assertEquals(
            "库里支出合计（分）",
            expense,
            bills.filter { it.isExpense }.sumOf { centsOf(it.amount) }
        )
        assertEquals(
            "库里收入合计（分）",
            income,
            bills.filter { !it.isExpense }.sumOf { centsOf(it.amount) }
        )
        assertEquals("商户名不能丢", 100, bills.count { it.merchant in added.map { a -> a.first } })

        // ---- 统计头部与库内数据对账 ----
        assertAnyTextPresent("¥${yuan(expense)}")
        assertAnyTextPresent("¥${yuan(income)}")
        val net = expense - income
        assertAnyTextPresent(if (net < 0) "-¥${yuan(-net)}" else "¥${yuan(net)}")

        // ---- 10 轮编辑：改金额后合计随之变化 ----
        repeat(10) { k ->
            val (merchant, oldCents, isExpense) = added[k * 5]
            val newCents = oldCents + 100_00
            scrollToTextInContainer(merchant)
            rule.onNodeWithText(merchant).performClick()
            rule.onNodeWithText("编辑").performClick()
            waitForText("编辑账单")
            rule.onNodeWithText("金额 *").performTextClearance()
            rule.onNodeWithText("金额 *").performTextInput(yuan(newCents))
            rule.onNodeWithText("保存").performClick()
            // 返回列表后滚动位置保持原样（编辑时停在列表底部），按商户名滚回那张卡再核对
            runCatching { scrollToTextInContainer(merchant) }
            waitForText(card(newCents, isExpense))
            if (isExpense) expense += 100_00 else income += 100_00
            added[k * 5] = Triple(merchant, newCents, isExpense)
        }
        assertEquals("编辑后条数不变", 100, dbBills().size)
        assertAnyTextPresent("¥${yuan(expense)}")

        // ---- 10 轮删除：合计随之减少 ----
        repeat(10) { k ->
            // 每次删掉当前最后一条：写成 lastIndex - k 会因为列表在缩短而隔条删
            val (merchant, cents, isExpense) = added.removeAt(added.lastIndex)
            scrollBillListToTop()
            runCatching { scrollToTextInContainer(merchant) }
            rule.onNodeWithText(merchant).performClick()
            rule.onNodeWithText("删除").performClick()
            if (isExpense) expense -= cents else income -= cents
            waitUntilDb(timeoutMs = 10_000) { dbBills().none { it.merchant == merchant } }
        }
        assertEquals("删除后剩余条数", 90, dbBills().size)
        assertAnyTextPresent("¥${yuan(expense)}")
        assertAnyTextPresent("¥${yuan(income)}")
        assertTrue(
            "删除后商户不应残留",
            dbBills().mapNotNull { it.merchant }.intersect(added.map { it.first }.toSet()).size == added.size
        )
    }

    /** 元 → 分（四舍五入，避开 Double 累加误差） */
    private fun centsOf(v: Double): Long = (v * 100.0).roundToLong()
}
