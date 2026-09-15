package com.cangshu

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.cangshu.ui.navigation.MainScaffold
import com.cangshu.ui.splash.SplashScreen
import com.cangshu.ui.theme.BackgroundPrefs
import com.cangshu.ui.theme.BackgroundState
import com.cangshu.ui.theme.CangshuTheme
import com.cangshu.ui.theme.ThemeMode
import com.cangshu.ui.theme.ThemePrefs
import com.cangshu.ui.theme.ThemeState

/**
 * 唯一入口 Activity：
 * 只负责启动页、全局主题、磁贴信号分发。
 * 主界面脚手架（ViewModel + 导航 + 底部 Tab）已拆到 ui/navigation/MainScaffold.kt。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // 注册系统启动页：首帧绘制后立即退出，背景色与主界面一致实现无缝过渡
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { false }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 初始化全局外观模式（跟随系统/白天/黑夜）
        ThemeState.mode = ThemePrefs(this).mode
        // 恢复全局自定义背景（文件丢失时 load 内部回退默认背景）
        BackgroundState.config = BackgroundPrefs(this).load()
        // 快捷记账磁贴触发：转发信号，消费逻辑在 Compose 组合内
        handleTileIntent(intent)
        setContent {
            val themeMode = ThemeState.mode
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            CangshuTheme(darkTheme = darkTheme) {
                AppRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleTileIntent(intent)
    }

    // ---- 快捷记账磁贴入口分发：只转发信号，消费逻辑在 Compose 组合内 ----
    private fun handleTileIntent(intent: Intent?) {
        intent ?: return
        when {
            intent.getBooleanExtra(QuickAccountTileService.EXTRA_AUTO_ACCOUNT, false) ->
                QuickAccountCoordinator.requestAutoAccount()
            intent.getBooleanExtra(QuickAccountTileService.EXTRA_SNAPSHOT, false) ->
                QuickAccountCoordinator.requestSnapshot()
        }
    }
}

@Composable
private fun AppRoot() {
    var showSplash by remember { mutableStateOf(true) }

    Box(Modifier.fillMaxSize()) {
        // 主界面：启动页结束后淡入
        AnimatedVisibility(
            visible = !showSplash,
            enter = fadeIn(
                animationSpec = tween(450, easing = FastOutSlowInEasing)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            MainScaffold()
        }

        // 启动页：在上层，结束后移除
        if (showSplash) {
            SplashScreen(onFinished = { showSplash = false })
        }
    }
}
