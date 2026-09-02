package com.cangshu

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import org.junit.Test

/**
 * 设置模块端到端测试：
 * 外观模式切换、状态/分类设置二级页、关于页、缓存清理确认、数据备份入口。
 */
class SettingsFlowTest : CangshuUiTest() {

    private fun goToSettingsTab() {
        rule.onNodeWithContentDescription("设置").performClick()
    }

    @Test
    fun settings_showsAllSections() {
        waitForAppReady()
        goToSettingsTab()

        assertAnyTextPresent("常规")
        assertAnyTextPresent("外观")
        assertAnyTextPresent("藏书")
        assertAnyTextPresent("快捷记账")
        assertAnyTextPresent("缓存管理")
        assertAnyTextPresent("数据备份")
        assertAnyTextPresent("关于软件")
    }

    @Test
    fun themeMode_switchToDark() {
        waitForAppReady()
        goToSettingsTab()

        rule.onNodeWithText("黑夜模式").performClick()
        rule.onNodeWithText("黑夜模式").assertIsSelected()

        rule.onNodeWithText("白天模式").performClick()
        rule.onNodeWithText("白天模式").assertIsSelected()
    }

    @Test
    fun openStatusSettings_navigatesAndBack() {
        waitForAppReady()
        goToSettingsTab()

        rule.onNodeWithText("状态设置").performClick()
        rule.onNodeWithText("新状态名称").assertIsDisplayed()

        rule.onNodeWithContentDescription("返回").performClick()
        assertAnyTextPresent("外观")
    }

    @Test
    fun statusSettings_addNewStatus() {
        waitForAppReady()
        goToSettingsTab()
        rule.onNodeWithText("状态设置").performClick()

        rule.onNodeWithText("新状态名称").performTextInput("测试中")
        rule.onNodeWithText("新增").performClick()

        // 新增项可能滚出视口，先滚到它
        scrollToTextInContainer("测试中")
        assertAnyTextPresent("测试中")
    }

    @Test
    fun openCategorySettings_navigatesAndBack() {
        waitForAppReady()
        goToSettingsTab()

        rule.onNodeWithText("分类设置").performClick()
        rule.onNodeWithText("新分类名称（99+ 无上限）").assertIsDisplayed()

        rule.onNodeWithContentDescription("返回").performClick()
        assertAnyTextPresent("外观")
    }

    @Test
    fun categorySettings_addNewCategory() {
        waitForAppReady()
        goToSettingsTab()
        rule.onNodeWithText("分类设置").performClick()

        rule.onNodeWithText("新分类名称（99+ 无上限）").performTextInput("测试分类")
        rule.onNodeWithText("新增").performClick()

        scrollToTextInContainer("测试分类")
        assertAnyTextPresent("测试分类")
    }

    @Test
    fun openAboutScreen_showsVersion() {
        waitForAppReady()
        goToSettingsTab()

        rule.onNodeWithText("关于软件").performScrollTo().performClick()
        rule.onNodeWithText("别凶小怪兽著作").assertIsDisplayed()
        rule.onNodeWithText("打赏作者（即将上线）").assertIsDisplayed()

        rule.onNodeWithContentDescription("返回").performClick()
        assertAnyTextPresent("外观")
    }

    @Test
    fun clearImageCache_showsConfirmDialog() {
        waitForAppReady()
        goToSettingsTab()

        rule.onNodeWithText("清除").performScrollTo().performClick()
        rule.onNodeWithText("清除图片缓存？").assertIsDisplayed()

        rule.onNodeWithText("取消").performClick()
        assertAnyTextPresent("缓存管理")
    }

    @Test
    fun importBackup_showsConfirmDialog() {
        waitForAppReady()
        goToSettingsTab()

        rule.onNodeWithText("导入恢复").performScrollTo().performClick()
        rule.onNodeWithText("导入备份？").assertIsDisplayed()

        rule.onNodeWithText("取消").performClick()
        assertAnyTextPresent("数据备份")
    }

    @Test
    fun exportBackup_buttonAvailable() {
        waitForAppReady()
        goToSettingsTab()

        rule.onNodeWithText("导出备份").performScrollTo().assertIsDisplayed()
    }
}
