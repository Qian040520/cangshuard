package com.cangshu

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.cangshu.ui.navigation.MainScaffold
import com.cangshu.ui.splash.SplashScreen
import com.cangshu.ui.theme.CangshuTheme
import com.cangshu.ui.theme.ThemeMode
import com.cangshu.ui.theme.ThemePrefs
import com.cangshu.ui.theme.ThemeState

/**
 * 唯一入口 Activity：
 * 只负责启动页、全局主题、磁贴信号分发与设置引导弹窗。
 * 主界面脚手架（ViewModel + 导航 + 底部 Tab）已拆到 ui/navigation/MainScaffold.kt。
 */
class MainActivity : ComponentActivity() {

    // 快捷记账设置引导：随 Activity 实例存活，跨实例不残留
    private val setupGuideVisible = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // 注册系统启动页：首帧绘制后立即退出，背景色与主界面一致实现无缝过渡
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { false }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 初始化全局外观模式（跟随系统/白天/黑夜）
        ThemeState.mode = ThemePrefs(this).mode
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
                AppRoot(
                    showSetupGuide = setupGuideVisible.value,
                    onDismissSetupGuide = { setupGuideVisible.value = false }
                )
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
            intent.getBooleanExtra(QuickAccountTileService.EXTRA_SETUP_GUIDE, false) ->
                setupGuideVisible.value = true
        }
    }
}

@Composable
private fun AppRoot(
    showSetupGuide: Boolean,
    onDismissSetupGuide: () -> Unit
) {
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

    if (showSetupGuide) {
        SetupGuideDialog(onDismiss = onDismissSetupGuide)
    }
}

/** 快捷记账一次性设置引导弹窗：开启无障碍服务 + 授权定位 */
@Composable
private fun SetupGuideDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("开启一键记账") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "完成以下一次性设置后，在微信 / 支付宝付款页下拉通知栏，点一下「快捷记账」磁贴，金额、商户、支付方式、时间、位置将自动填入新账单：",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("① 下拉通知栏，点铅笔编辑，把「快捷记账」拖入快捷设置区", style = MaterialTheme.typography.bodySmall)
                Text("② 开启「快捷记账」无障碍服务（系统设置 → 无障碍）", style = MaterialTheme.typography.bodySmall)
                Text("③ 授权定位（可选，用于自动填写位置）", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
                onDismiss()
            }) { Text("去开启服务") }
        },
        dismissButton = {
            TextButton(onClick = {
                locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }) { Text("授权定位") }
        }
    )
}
