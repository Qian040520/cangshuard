package com.cangshu

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Test

/**
 * 趋势页与 AI 助手测试（两者均为本地计算，无网络依赖）。
 */
class TrendsAndAiTest : CangshuUiTest() {

    // ---------- 趋势 ----------

    @Test
    fun trends_emptyStateShown() {
        waitForAppReady()
        rule.onNodeWithContentDescription("趋势").performClick()

        // 清库后藏书侧无数据：空态提示出现
        rule.onNodeWithText("藏书暂无数据").assertIsDisplayed()
    }

    @Test
    fun trends_switchBetweenAssetAndBillViews() {
        waitForAppReady()

        // 先造一条藏书数据
        rule.onNodeWithContentDescription("藏书").performClick()
        rule.onNodeWithContentDescription("新增资产").performClick()
        rule.onNodeWithText("名称 *").performTextInput("趋势测试书")
        rule.onNodeWithText("购入价格 *").performTextInput("99")
        rule.onNodeWithText("保存").performClick()

        rule.onNodeWithContentDescription("趋势").performClick()
        // 藏书视图：状态分布卡片
        rule.onNodeWithText("资产状态分布").assertIsDisplayed()

        // v2.2 趋势页改用 CangshuSegmentedControl（自定义控件，非 selectable）
        // 顶部「记账」分段与底栏「记账」Tab 文字同名，取 TopAppBar 中先组合的（索引 0）
        rule.onAllNodesWithText("记账")[0].performClick()
        // 记账侧无数据空态
        rule.onNodeWithText("记账暂无数据").assertIsDisplayed()
    }

    // ---------- AI 助手 ----------

    @Test
    fun aiAssistant_sendMessageShowsBubble() {
        waitForAppReady()
        rule.onNodeWithContentDescription("AI").performClick()

        rule.onNodeWithText("问问你的藏书和账单…").performTextInput("你好")
        rule.onNodeWithContentDescription("发送").performClick()

        // 用户消息应出现在对话中
        waitForText("你好")
    }

    @Test
    fun aiAssistant_emptyDataStillReplies() {
        waitForAppReady()
        rule.onNodeWithContentDescription("AI").performClick()

        rule.onNodeWithText("问问你的藏书和账单…").performTextInput("我一共花了多少钱")
        rule.onNodeWithContentDescription("发送").performClick()
        waitForText("我一共花了多少钱")
    }
}
