package com.cangshu

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import org.junit.Test

/**
 * 心愿模块端到端测试：新增心愿、详情查看、转为资产、删除。
 */
class WishlistFlowTest : CangshuUiTest() {

    private fun goToWishlistTab() {
        rule.onNodeWithContentDescription("心愿").performClick()
    }

    private fun addWish(name: String, price: String) {
        rule.onNodeWithContentDescription("新增心愿").performClick()
        rule.onNodeWithText("名称 *").performTextInput(name)
        rule.onNodeWithText("购入价格 *").performTextInput(price)
        rule.onNodeWithText("保存").performClick()
    }

    @Test
    fun addWish_appearsInList() {
        waitForAppReady()
        goToWishlistTab()
        addWish("想买的相机", "3200")

        assertAnyTextPresent("想买的相机")
    }

    @Test
    fun wishDetail_convertToAsset() {
        waitForAppReady()
        goToWishlistTab()
        addWish("待转资产", "199")

        rule.onNodeWithText("待转资产").performClick()
        rule.onNodeWithText("转为资产").assertIsDisplayed()
        rule.onNodeWithText("转为资产").performClick()

        // 转换后应跳到藏书 Tab 并能看到
        rule.onNodeWithContentDescription("藏书").performClick()
        assertAnyTextPresent("待转资产")
    }

    @Test
    fun wishDetail_delete() {
        waitForAppReady()
        goToWishlistTab()
        addWish("删掉的心愿", "50")

        rule.onNodeWithText("删掉的心愿").performClick()
        rule.onNodeWithText("删除").performClick()

        assertNoTextPresent("删掉的心愿")
    }

    @Test
    fun wishAndAsset_areIsolated() {
        waitForAppReady()
        goToWishlistTab()
        addWish("仅心愿可见", "88")

        // 切到藏书 Tab，心愿不应出现
        rule.onNodeWithContentDescription("藏书").performClick()
        assertNoTextPresent("仅心愿可见")

        // 回到心愿 Tab 仍在
        rule.onNodeWithContentDescription("心愿").performClick()
        assertAnyTextPresent("仅心愿可见")
    }
}
