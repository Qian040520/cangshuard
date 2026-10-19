package com.cangshu.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * 列表入场编排（Apple staggered entrance）：
 * 首屏可见项逐个淡入 + 16dp 上浮，40ms 间隔、280ms 时长；
 * 数据到达后 700ms 关闭开关 —— 之后滑入的新项直接呈现，
 * 避免滚动回看时反复播放动画。
 */
@Composable
fun rememberListEntrance(itemCount: Int): Boolean {
    var animating by remember { mutableStateOf(true) }
    LaunchedEffect(itemCount) {
        // 只在入场期还开着时计时：不加这个守卫，每新增一条账单都会重新 arm 一次
        // 700ms 协程，连续记几笔就是白白多跑一轮动画状态机
        if (animating && itemCount > 0) {
            delay(700)
            animating = false
        }
    }
    return animating
}

/**
 * 单个列表项的入场效果（配合 rememberListEntrance 使用）：
 * active=true 时从下方 16dp / alpha 0 淡入，延迟按 index 错峰（前 8 项）；
 * active=false 直接返回裸 Modifier（滚入的新项、或入场期已结束）。
 */
@Composable
fun Modifier.listEntrance(index: Int, active: Boolean): Modifier {
    // 入场窗口之外不建动画状态、不挂 graphicsLayer —— 长列表滚动时每张卡都要
    // 两个 animateXAsState + 一层 graphicsLayer，是真机滚动掉帧的一部分。
    // active 翻 false 时最长的一条（280ms 时长 + 前 8 项 40ms×7 错峰 = 560ms）
    // 早已跑完，700ms 的窗口留了余量，不会出现半途跳变。
    if (!active) return this
    var shown by remember(active) { mutableStateOf(!active) }
    LaunchedEffect(active) {
        if (active) shown = true
    }
    val delayMs = (index.coerceAtMost(7)) * 40
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(280, delayMillis = delayMs, easing = EaseOutCubic),
        label = "entranceAlpha"
    )
    val ty by animateDpAsState(
        targetValue = if (shown) 0.dp else 16.dp,
        animationSpec = tween(280, delayMillis = delayMs, easing = EaseOutCubic),
        label = "entranceTy"
    )
    val density = LocalDensity.current
    return graphicsLayer {
        this.alpha = alpha
        translationY = with(density) { ty.toPx() }
    }
}

/**
 * 数字滚动（iOS 股市/钱包式）：
 * 值变化时从 0 平滑滚到目标值，500ms EaseOutCubic；
 * 配合 tnum 等宽数字样式，滚动过程数字不抖动。
 */
@Composable
fun RollingAmount(
    target: Double,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    format: (Double) -> String = ::formatCurrency,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(target) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(500, easing = EaseOutCubic))
    }
    // 按目标值字数定档缩放：滚动过程中字号不变，避免数字跳动
    val scale = remember(target) { amountFontScale(format(target)) }
    Text(
        text = format(target * progress.value),
        style = style.copy(fontSize = style.fontSize * scale),
        color = color,
        maxLines = maxLines,
        overflow = overflow,
        modifier = modifier
    )
}
