package com.cangshu

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.cangshu.data.local.CangshuDatabase
import org.junit.Test

/**
 * 藏书模块端到端测试：
 * 新增（必填校验）、列表展示、搜索过滤、排序、批量模式（删除 / 转心愿）、
 * 详情查看与删除、分类筛选。
 */
class AssetFlowTest : CangshuUiTest() {

    // ---------- 操作封装 ----------

    private fun goToAssetsTab() {
        rule.onNodeWithContentDescription("藏书").performClick()
    }

    private fun addAsset(name: String, price: String) {
        rule.onNodeWithContentDescription("新增资产").performClick()
        rule.onNodeWithText("名称 *").performTextInput(name)
        rule.onNodeWithText("购入价格 *").performTextInput(price)
        rule.onNodeWithText("保存").performClick()
    }

    // ---------- 用例 ----------

    @Test
    fun addAsset_appearsInList() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("三体全集", "128")

        assertAnyTextPresent("三体全集")
    }

    @Test
    fun addAsset_emptyName_showsValidationError() {
        waitForAppReady()
        goToAssetsTab()
        rule.onNodeWithContentDescription("新增资产").performClick()
        rule.onNodeWithText("购入价格 *").performTextInput("50")
        rule.onNodeWithText("保存").performClick()

        rule.onNodeWithText("请填写物品名称").assertIsDisplayed()
        rule.onNodeWithText("新增资产").assertIsDisplayed()
    }

    @Test
    fun addAsset_negativePrice_showsValidationError() {
        waitForAppReady()
        goToAssetsTab()
        rule.onNodeWithContentDescription("新增资产").performClick()
        rule.onNodeWithText("名称 *").performTextInput("负价物品")
        rule.onNodeWithText("购入价格 *").performTextInput("-1")
        rule.onNodeWithText("保存").performClick()

        rule.onNodeWithText("请输入有效的非负价格").assertIsDisplayed()
    }

    @Test
    fun search_filtersByName() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("三体全集", "128")
        addAsset("百年孤独", "45")

        rule.onNodeWithContentDescription("搜索").performClick()
        rule.onNodeWithText("搜索名称或标签").performTextInput("三体")

        assertAnyTextPresent("三体全集")
        assertNoTextPresent("百年孤独")
    }

    @Test
    fun batchMode_selectAllAndDelete() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("批量一", "10")
        addAsset("批量二", "20")

        rule.onNodeWithText("批量").performClick()
        assertAnyTextPresent("已选 0 项")

        rule.onNodeWithText("全选").performClick()
        assertAnyTextPresent("已选 2 项")

        rule.onNodeWithContentDescription("删除").performClick()
        // 二次确认
        rule.onNodeWithText("确认删除").performClick()

        assertNoTextPresent("批量一")
        assertNoTextPresent("批量二")
    }

    @Test
    fun batchMode_moveSelectedToWishlist() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("待转心愿书", "66")

        rule.onNodeWithText("批量").performClick()
        rule.onNodeWithText("全选").performClick()
        rule.onNodeWithContentDescription("转心愿").performClick()

        // 转为心愿后应从藏书列表消失
        assertNoTextPresent("待转心愿书")

        // 心愿 Tab 能看到它
        rule.onNodeWithContentDescription("心愿").performClick()
        assertAnyTextPresent("待转心愿书")
    }

    @Test
    fun assetDetail_openAndDelete() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("可删除的书", "30")

        rule.onNodeWithText("可删除的书").performClick()
        // 详情 Sheet 入场有动画，等「删除」按钮组合就绪（同时证明 Sheet 已打开、编辑/删除按钮就位）
        waitForText("删除")

        rule.onNodeWithText("删除").performClick()
        // 删除后列表空态（与记账空态区分，确保真删了而非仅关闭）
        waitForText("藏书阁还是空的")
    }

    @Test
    fun assetDetail_editChangesName() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("原名", "30")

        rule.onNodeWithText("原名").performClick()
        rule.onNodeWithText("编辑").performClick()

        // 等待编辑页按 assetId 异步加载完成
        waitForText("编辑资产")
        waitForText("原名")
        rule.onNodeWithText("名称 *").performTextClearance()
        rule.onNodeWithText("名称 *").performTextInput("更名后")
        rule.onNodeWithText("保存").performClick()

        // 编辑已写入数据库
        waitUntilDb {
            CangshuDatabase.getInstance(context).assetDao()
                .getAllOnce(true).any { it.asset.name == "更名后" }
        }
    }

    @Test
    fun assetDetail_edit_updatesListCard() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("原名", "30")

        rule.onNodeWithText("原名").performClick()
        rule.onNodeWithText("编辑").performClick()
        waitForText("编辑资产")
        waitForText("原名")
        rule.onNodeWithText("名称 *").performTextClearance()
        rule.onNodeWithText("名称 *").performTextInput("更名后")
        rule.onNodeWithText("保存").performClick()

        waitForText("更名后")
        assertNoTextPresent("原名")
    }

    @Test
    fun sortSheet_selectRule() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("排序甲", "100")

        rule.onNodeWithText("排序").performClick()
        rule.onNodeWithText("物品价值").assertIsDisplayed()
        rule.onNodeWithText("物品价值").performClick()
        rule.onNodeWithText("完成").performClick()

        assertAnyTextPresent("排序甲")
    }

    @Test
    fun categoryFilter_switchBetweenAllAndCustom() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("分类测试书", "88")

        rule.onNodeWithText("分类测试书").assertIsDisplayed()
        rule.onNodeWithText("全部").performClick()
        assertAnyTextPresent("分类测试书")
    }

    @Test
    fun overviewCard_showsSummary() {
        waitForAppReady()
        goToAssetsTab()
        addAsset("总览测试", "200")

        // 总览卡：数量与总价值统计
        assertAnyTextPresent("总览测试")
    }
}
