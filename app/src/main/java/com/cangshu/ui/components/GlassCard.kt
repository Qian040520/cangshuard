package com.cangshu.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.BorderHairline
import com.cangshu.ui.theme.DarkBorderHairline
import com.cangshu.ui.theme.DarkSecondarySystemBackground
import com.cangshu.ui.theme.SecondarySystemBackground
import com.cangshu.ui.theme.SystemBackground
import com.cangshu.ui.theme.DarkSystemBackground

/**
 * 卡片容器 — 苹果极简风格（UI 2.2 统一卡片体系）
 *
 * 设计要点：
 * - 纯白底（浅色）/ 深灰底（深色），无玻璃态
 * - 极细发丝线描边（几乎不可见，只增加质感）
 * - 无阴影，靠留白和背景色分层
 * - 圆角：列表卡 16dp（默认）/ 统计横幅 20dp / 弹窗 28dp
 * - onClick 非空时整卡可点（水波纹按圆角裁切）
 *
 * 命名保留 GlassCard 以保证向后兼容，实际已为纯净卡片风格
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
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shape: Shape? = null,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val cardShape = shape ?: RoundedCornerShape(cornerRadius)
    // 浅色：纯白卡片；深色：二级灰卡片（iOS 分组列表风格）
    val bgColor = if (isDark) DarkSecondarySystemBackground else SystemBackground
    val borderColor = if (isDark) DarkBorderHairline else BorderHairline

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
            .background(bgColor)
            .border(borderWidth, borderColor, cardShape)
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
        content()
    }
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
    val isDark = LocalIsDark.current
    // 浅色：半透明白；深色：半透明深灰（模拟 iOS Tab Bar 毛玻璃）
    val bgColor = if (isDark) {
        DarkSystemBackground.copy(alpha = 0.92f)
    } else {
        SystemBackground.copy(alpha = 0.92f)
    }
    val borderColor = if (isDark) DarkBorderHairline else BorderHairline
    val barShape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .clip(barShape)
            .background(bgColor)
            .border(0.5.dp, borderColor, barShape)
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
