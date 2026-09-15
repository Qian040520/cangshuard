package com.cangshu.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.cangshu.ui.theme.LocalIsDark
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.DarkSecondarySystemBackground
import com.cangshu.ui.theme.SecondarySystemBackground
import com.cangshu.ui.theme.pageBg

/**
 * 卡片容器 — 规格液态玻璃（Vitaforge 移植）
 *
 * 设计要点：
 * - 近透明填充 + 1.4dp 对称上下亮边渐变描边 + 顶边 inset 高光（与 liquidGlass 同族）
 * - solid=true 保留实底 + 发丝线：用于卡后垫滑动操作层的场景（半透明会透出操作色）
 * - 无外阴影，靠亮边与填充分层
 * - 圆角：列表卡 16dp（默认）/ 统计横幅 20dp / 弹窗 28dp
 * - onClick 非空时整卡可点（按压微缩替代水波纹）
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    darkVariant: Boolean = false,
    cornerRadius: Dp = 16.dp,
    borderWidth: Dp = 0.5.dp,
    elevation: Dp = 0.dp,
    highlightTop: Boolean = false,
    solid: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shape: Shape? = null,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val cardShape = shape ?: RoundedCornerShape(cornerRadius)
    // 玻璃填充 alpha：暗色近透明、浅色页底近白需一点填充才成"面"
    val glassAlpha = if (isDark) 0.06f else 0.30f
    // solid：把白填充预混合到页底得到不透明色——视觉与玻璃一致，但能遮住卡后滑动操作层
    val fill = if (solid) compositeOver(Color.White, glassAlpha, pageBg())
    else Color.White.copy(alpha = glassAlpha)
    val insetTop = if (isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.45f)
    val edge = if (isDark) 0.45f else 0.80f

    // 按压态 scale 0.98（Apple 全系统统一微交互，替代水波纹）
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.98f else 1f,
        animationSpec = tween(120),
        label = "cardPressScale"
    )

    Box(
        modifier = modifier
            .scale(pressScale)
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(elevation, cardShape, clip = false)
                } else Modifier
            )
            .clip(cardShape)
            .background(fill)
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        listOf(insetTop, Color.Transparent),
                        startY = 0f,
                        endY = 1.5.dp.toPx()
                    )
                )
            }
            .border(
                BorderStroke(
                    1.4.dp,
                    Brush.verticalGradient(colorStops = glassEdgeStops(edge))
                ),
                cardShape
            )
            .then(
                if (onClick != null && onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongClick
                    )
                } else if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else Modifier
            )
            .padding(contentPadding)
    ) {
        content() }
}

/**
 * 底部导航栏容器 — 苹果风格
 *
 * 设计要点：
 * - 半透明白底（浅）/ 半透明深灰（深），模拟 iOS Tab Bar 毛玻璃
 * - 按传入圆角真实裁切 + 0.5dp 发丝线描边，保证悬浮胶囊边缘清晰
 */
@Composable
fun GlassBar(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            // 底栏在 NavHost source 之外，需同时折射背景与页面滚动内容
            .liquidGlass(RoundedCornerShape(cornerRadius), GlassTier.Prominent, refractContent = true)
    ) {
        content()
    }
}

/**
 * 标签 Chip — 苹果极简风格
 *
 * 设计要点：
 * - 填充式（灰白底），无边框
 * - 胶囊形圆角
 * - 选中态：强调色底 + 白字
 */
@Composable
fun GlassChip(
    modifier: Modifier = Modifier,
    tint: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val bgColor = if (tint != Color.Transparent) tint.copy(alpha = 0.9f)
    else if (isDark) DarkSecondarySystemBackground else SecondarySystemBackground

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
    ) {
        content()
    }
}

/** fg 以 alpha 叠在 bg 上的不透明合成色（solid 卡用：视觉=玻璃、物理=不透明） */
private fun compositeOver(fg: Color, alpha: Float, bg: Color): Color = Color(
    red = fg.red * alpha + bg.red * (1 - alpha),
    green = fg.green * alpha + bg.green * (1 - alpha),
    blue = fg.blue * alpha + bg.blue * (1 - alpha)
)
