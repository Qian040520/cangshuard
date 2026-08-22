package com.cangshu.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.BrandGreenDeep
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Compose 启动页（约 3 秒）：
 * 0.8s 缩放 0.92→1.0 + 淡入 → 0.4s 副标题淡入 → 3.0s 整体放大 1.04 + 淡出 → 跳主页
 * 文案：「藏书」 + 「让藏书，梳理你的生活」（白底 + 深墨字 + 绿色副题，对齐「有数」风格）
 */
@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale = remember { Animatable(0.92f) }
    val alpha = remember { Animatable(0f) }
    val subtitleAlpha = remember { Animatable(0f) }
    val exitScale = remember { Animatable(1f) }
    val exitAlpha = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // 0-0.8s：缩放 + 淡入
        launch { scale.animateTo(1f, tween(800)) }
        launch { alpha.animateTo(1f, tween(800)) }
        delay(800)
        // 0.8-1.2s：副标题淡入
        subtitleAlpha.animateTo(1f, tween(400))
        delay(1800)
        // 3.0s：整体放大 1.04 + 淡出
        launch { exitScale.animateTo(1.04f, tween(500)) }
        launch { exitAlpha.animateTo(0f, tween(500)) }
        delay(500)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(exitScale.value)
                .alpha(exitAlpha.value)
        ) {
            Text(
                text = "藏书",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 10.sp,
                modifier = Modifier
                    .scale(scale.value)
                    .alpha(alpha.value)
            )
            Text(
                text = "让藏书，梳理你的生活",
                color = BrandGreenDeep,
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(top = 16.dp)
                    .alpha(subtitleAlpha.value)
            )
        }
    }
}
