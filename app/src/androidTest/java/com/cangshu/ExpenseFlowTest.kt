package com.cangshu

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import org.junit.Test

/**
 * 记账模块端到端测试：
 * 新增（校验 / 收入分支）、列表展示、详情查看、编辑、删除、
 * 年/月/日筛选、期间前后切换、排序、自定义统计区间。
 */
class ExpenseFlowTest : CangshuUiTest() {

    // ---------- 操作封装 ----------

    private fun openAddBill() {
        rule.onNodeWithContentDescription("新增账单").performClick()
    }

    private fun typeAmount(value: String) {
        rule.onNodeWithText("金额 *").performTextInput(value)
    }

    private fun typeMerchant(value: String) {
        rule.onNodeWithText("商户").performTextInput(value)
    }

    private fun clickSave() {
        rule.onNodeWithText("保存").performClick()
    }

    private fun addBill(amount: String, merchant: String = "") {
        openAddBill()
        typeAmount(amount)
        if (merchant.isNotBlank()) typeMerchant(merchant)
        clickSave()
    }

    // ---------- 用例 ----------

    @Test
    fun addExpenseBill_appearsInList() {
        waitForAppReady()
        addBill("88.5", "新华书店")

        // 列表卡片以「-」前缀展示支出金额
        rule.onNodeWithText("−¥88.50").assertIsDisplayed()
        rule.onNodeWithText("新华书店").assertIsDisplayed()
    }

    @Test
    fun addBill_emptyAmount_showsValidationError() {
        waitForAppReady()
        openAddBill()
        typeMerchant("没有金额")
        clickSave()

        rule.onNodeWithText("请输入有效的非负金额").assertIsDisplayed()
        // 校验失败不应退出表单页
        rule.onNodeWithText("新增账单").assertIsDisplayed()
    }

    @Test
    fun addBill_negativeAmount_showsValidationError() {
        waitForAppReady()
        openAddBill()
        typeAmount("-10")
        clickSave()

        rule.onNodeWithText("请输入有效的非负金额").assertIsDisplayed()
    }

    @Test
    fun addBill_nonNumericAmount_showsValidationError() {
        waitForAppReady()
        openAddBill()
        typeAmount("abc")
        clickSave()

        rule.onNodeWithText("请输入有效的非负金额").assertIsDisplayed()
    }

    @Test
    fun addIncomeBill_showsPlusPrefix() {
        waitForAppReady()
        openAddBill()
        typeAmount("200")
        rule.onNodeWithText("收入").performClick()
        clickSave()

        rule.onNodeWithText("+¥200.00").assertIsDisplayed()
    }

    @Test
    fun selectPaymentMethod_persistsOnCard() {
        waitForAppReady()
        openAddBill()
        typeAmount("36")
        // 整行可点，直接点文字即可选中（修复前必须精确点小圆点）
        rule.onNodeWithText("支付宝").performClick()
        clickSave()

        assertAnyTextPresent("支付宝")
    }

    @Test
    fun billDetail_openEditAndUpdateAmount() {
        waitForAppReady()
        addBill("50", "旧商户")
        rule.onNodeWithText("−¥50.00").performClick()

        // 详情 Sheet
        rule.onNodeWithText("编辑").assertIsDisplayed()
        assertAnyTextPresent("旧商户")

        rule.onNodeWithText("编辑").performClick()
        // 等待编辑页按 billId 异步加载完成（标题从「新增账单」变「编辑账单」）
        waitForText("编辑账单")
        // 清空再输入，避免追加到既有值
        rule.onNodeWithText("金额 *").performTextClearance()
        rule.onNodeWithText("金额 *").performTextInput("500")
        clickSave()

        // 编辑已生效到数据库（仅一条，金额=500）
        waitForText("−¥500.00")
        // 统计头部随之刷新
        assertAnyTextPresent("−¥500.00")
    }

    @Test
    fun billDetail_edit_updatesListCard() {
        waitForAppReady()
        addBill("50", "旧商户")
        rule.onNodeWithText("−¥50.00").performClick()
        rule.onNodeWithText("编辑").performClick()
        waitForText("编辑账单")
        rule.onNodeWithText("金额 *").performTextClearance()
        rule.onNodeWithText("金额 *").performTextInput("500")
        clickSave()

        waitForText("−¥500.00")
        assertNoTextPresent("−¥50.00")
    }

    @Test
    fun billDetail_delete_removesFromList() {
        waitForAppReady()
        addBill("12.5", "待删除")
        rule.onNodeWithText("−¥12.50").performClick()

        rule.onNodeWithText("删除").performClick()

        rule.onNodeWithText("暂无账单").assertIsDisplayed()
    }

    @Test
    fun filterMode_switchToYearAndDay() {
        waitForAppReady()
        addBill("30", "筛选测试")

        rule.onNodeWithText("年").performClick()
        rule.onNodeWithText("筛选测试").assertIsDisplayed()

        rule.onNodeWithText("日").performClick()
        rule.onNodeWithText("筛选测试").assertIsDisplayed()

        rule.onNodeWithText("月").performClick()
        rule.onNodeWithText("筛选测试").assertIsDisplayed()
    }

    @Test
    fun periodSwitch_prevAndNext() {
        waitForAppReady()
        addBill("30", "期间测试")

        // 默认按月：标题形如「2026年9月」
        rule.onNodeWithText("期间测试").assertIsDisplayed()

        rule.onNodeWithContentDescription("上一期间").performClick()
        // 切到上一个月，本月账单应被过滤掉
        rule.onNodeWithText("暂无账单").assertIsDisplayed()

        rule.onNodeWithContentDescription("下一期间").performClick()
        rule.onNodeWithText("期间测试").assertIsDisplayed()
    }

    @Test
    fun sortSheet_selectAmountDesc() {
        waitForAppReady()
        addBill("15", "小额")
        addBill("999", "大额")

        rule.onNodeWithContentDescription("排序").performClick()
        rule.onNodeWithText("金额降序").assertIsDisplayed()
        rule.onNodeWithText("金额降序").performClick()
        rule.onNodeWithText("完成").performClick()

        // 排序后两条都还在，列表未崩
        rule.onNodeWithText("大额").assertIsDisplayed()
        rule.onNodeWithText("小额").assertIsDisplayed()
    }

    @Test
    fun statsSheet_selectRecent7Days_showsCustomChip() {
        waitForAppReady()
        addBill("66", "统计测试")

        rule.onNodeWithContentDescription("统计").performClick()
        rule.onNodeWithText("统计面板").assertIsDisplayed()

        rule.onNodeWithText("最近 7 天").performClick()

        rule.onNodeWithText("自定义 ✕").assertIsDisplayed()
    }

    @Test
    fun emptyState_shownWhenNoBills() {
        waitForAppReady()
        rule.onNodeWithText("暂无账单").assertIsDisplayed()
    }

    @Test
    fun statsHeader_showsExpenseIncomeNet() {
        waitForAppReady()
        addBill("100", "支出一")

        rule.onNodeWithText("总支出").assertIsDisplayed()
        rule.onNodeWithText("总收入").assertIsDisplayed()
        rule.onNodeWithText("净消费").assertIsDisplayed()
        // 总支出与净消费都会渲染 ¥100.00，此处只校验金额已统计出来
        assertAnyTextPresent("¥100.00")
    }

    @Test
    fun noteField_savedAndShownInDetail() {
        waitForAppReady()
        openAddBill()
        typeAmount("9.9")
        // 备注是表单最后一项，可能尚未组合，先滚动容器使其出现
        scrollToTextInContainer("备注")
        rule.onNodeWithText("备注").performTextInput("测试备注内容")
        clickSave()

        rule.onNodeWithText("−¥9.90").performClick()
        rule.onNodeWithText("测试备注内容").assertIsDisplayed()
    }
}
