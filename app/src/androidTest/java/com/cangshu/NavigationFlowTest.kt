package com.cangshu

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Test

/**
 * 底部导航与页面跳转测试：6 个 Tab 可达性、二级页面进出、返回栈。
 *
 * 注意：底部 Tab 的图标 contentDescription 与页面标题文字同名（如「藏书」），
 * 页面断言统一用「页面特有元素」，避免与 Tab 文字重复匹配。
 */
class NavigationFlowTest : CangshuUiTest() {

    @Test
    fun bottomNav_allSixTabsReachable() {
        waitForAppReady()

        // 默认落在记账页
        rule.onNodeWithContentDescription("新增账单").assertIsDisplayed()

        rule.onNodeWithContentDescription("藏书").performClick()
        rule.onNodeWithContentDescription("新增资产").assertIsDisplayed()

        rule.onNodeWithContentDescription("心愿").performClick()
        rule.onNodeWithContentDescription("新增心愿").assertIsDisplayed()

        rule.onNodeWithContentDescription("AI").performClick()
        rule.onNodeWithText("问问你的藏书和账单…").assertIsDisplayed()

        rule.onNodeWithContentDescription("趋势").performClick()
        rule.onNodeWithText("藏书暂无数据").assertIsDisplayed()

        rule.onNodeWithContentDescription("设置").performClick()
        rule.onNodeWithText("外观").assertIsDisplayed()

        rule.onNodeWithContentDescription("记账").performClick()
        rule.onNodeWithContentDescription("新增账单").assertIsDisplayed()
    }

    @Test
    fun bottomBar_hiddenOnSecondaryPages() {
        waitForAppReady()
        rule.onNodeWithContentDescription("设置").performClick()
        rule.onNodeWithText("状态设置").performClick()

        // 确认到达状态设置页（输入框是页面特有元素）
        rule.onNodeWithText("新状态名称").assertIsDisplayed()

        // 二级页面不应再显示底部导航
        val hasBottomBar = rule.onAllNodesWithContentDescription("记账")
            .fetchSemanticsNodes().isNotEmpty()
        assert(!hasBottomBar) { "二级页面不应显示底部导航" }
    }

    @Test
    fun secondaryPage_backReturnsToSettings() {
        waitForAppReady()
        rule.onNodeWithContentDescription("设置").performClick()

        rule.onNodeWithText("分类设置").performClick()
        rule.onNodeWithText("新分类名称（99+ 无上限）").assertIsDisplayed()
        rule.onNodeWithContentDescription("返回").performClick()
        // 返回后滚动位置可能不在顶部，「外观」卡片在树中即可
        assertAnyTextPresent("外观")

        rule.onNodeWithText("关于软件").performScrollTo().performClick()
        rule.onNodeWithText("别凶小怪兽著作").assertIsDisplayed()
        rule.onNodeWithContentDescription("返回").performClick()
        assertAnyTextPresent("外观")
    }

    @Test
    fun addExpensePage_closeReturnsToList() {
        waitForAppReady()
        rule.onNodeWithContentDescription("新增账单").performClick()
        rule.onNodeWithText("金额 *").assertIsDisplayed()

        rule.onNodeWithContentDescription("关闭").performClick()
        waitForText("暂无账单，点 + 记一笔")
        rule.onNodeWithContentDescription("新增账单").assertIsDisplayed()
    }
}
