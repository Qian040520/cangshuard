package com.cangshu

import android.content.Context
import android.util.Log
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.printToString
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cangshu.data.local.CangshuDatabase
import com.cangshu.ui.theme.ThemeMode
import com.cangshu.ui.theme.ThemeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.runner.RunWith

/**
 * UI 测试基类：
 * - 每个用例前清空 Room 数据与配置，保证用例之间互不干扰
 * - 提供 waitForAppReady()，跳过启动页动画（约 2s）后再断言
 */
@RunWith(AndroidJUnit4::class)
abstract class CangshuUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    protected val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun resetAppData() {
        runBlocking(Dispatchers.IO) {
            CangshuDatabase.getInstance(context).clearAllTables()
        }
        listOf("asset_config", "ai_config", "quick_account_config", "theme_prefs")
            .forEach {
                context.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit()
            }
        ThemeState.mode = ThemeMode.SYSTEM
    }

    /**
     * 等待启动页结束：底部导航「记账」Tab 出现即代表主界面已组合。
     */
    protected fun waitForAppReady(timeoutMs: Long = 15_000) {
        rule.waitUntil(timeoutMs) {
            rule.onAllNodesWithContentDescription("记账").fetchSemanticsNodes().isNotEmpty()
        }
    }

    // ---------- 断言辅助 ----------
    // 列表卡片与详情 Sheet 常出现同名字段，用「存在性」断言代替唯一节点断言，避免歧义误报

    protected fun assertAnyTextPresent(text: String) {
        assertTrue(
            "期望屏幕上出现文本：$text",
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        )
    }

    protected fun assertNoTextPresent(text: String) {
        assertTrue(
            "期望屏幕上不存在文本：$text",
            rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty()
        )
    }

    /**
     * 轮询等待数据库条件成立（不占用 Compose 主线程，适合 suspend DAO 查询）。
     */
    protected fun waitUntilDb(
        timeoutMs: Long = 8_000,
        condition: suspend () -> Boolean
    ) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (runBlocking { condition() }) return
            Thread.sleep(200)
        }
        org.junit.Assert.fail("等待数据库条件超时（${timeoutMs}ms）")
    }

    /**
     * 等待某个文本出现在屏幕上（默认最多 8s），适合异步加载完成后的校验。
     */
    protected fun waitForText(text: String, timeoutMs: Long = 8_000) {
        try {
            rule.waitUntil(timeoutMs) {
                rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (e: Throwable) {
            Log.i("CSTEST", "等待文本[$text]超时，当前语义树：\n" + rule.onRoot().printToString())
            throw e
        }
    }

    /**
     * 在（可能懒加载的）滚动容器里滚到指定文本的节点，使其组合后再操作。
     * 只处理页面第一个带滚动动作的容器（通常是主 LazyColumn / verticalScroll Column）。
     */
    protected fun scrollToTextInContainer(text: String) {
        rule.onAllNodes(hasScrollAction())[0]
            .performScrollToNode(hasText(text, substring = true))
    }
}
