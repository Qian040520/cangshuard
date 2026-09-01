package com.cangshu.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.LabelSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 启动页 — 苹果极简风格
 *
 * 动画设计：
 * - 整体容器统一缩放 + 淡入，而不是每个元素各自乱动
 * - 标题先出现，副标题错落跟入，节奏有呼吸感
 * - 退出时轻微放大 + 淡出，主界面同时淡入（在 AppRoot 中处理交叉淡入）
 *
 * 时序：
 * 0.0 - 0.5s  容器缩放 0.94→1.0 + 淡入（标题同步出现）
 * 0.3 - 0.7s  副标题淡入（错落 0.3s）
 * 0.7 - 1.4s  停留展示
 * 1.4 - 2.0s  容器微放大 1.0→1.03 + 淡出
 */
@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 容器动画（统一缩放 + 透明度，整体感强）
    val scale = remember { Animatable(0.94f) }
    val alpha = remember { Animatable(0f) }
    // 副标题单独淡入（错落感）
    val subtitleAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // 入场：缩放 + 淡入  0-500ms
        // 用 FastOutSlowIn 曲线，先快后慢，苹果风格
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = tween(500, easing = FastOutSlowInEasing)
            )
        }
        launch {
            alpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(500, easing = FastOutSlowInEasing)
            )
        }
        delay(300)
        // 副标题淡入  300-700ms
        subtitleAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(400, easing = FastOutSlowInEasing)
        )
        // 停留  700-1400ms
        delay(700)
        // 出场：微放大 + 淡出  1400-2000ms
        launch {
            scale.animateTo(
                targetValue = 1.03f,
                animationSpec = tween(600, easing = FastOutSlowInEasing)
            )
        }
        launch {
            alpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(600, easing = FastOutSlowInEasing)
            )
        }
        delay(600)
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
                .scale(scale.value)
                .alpha(alpha.value)
        ) {
            // 大标题：藏书
            Text(
                text = "藏书",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 42.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 6.sp
            )
            // 副标题
            Text(
                text = "让藏书改变你的生活",
                color = LabelSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                letterSpacing = 1.5.sp,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .alpha(subtitleAlpha.value)
            )
        }
    }
}
