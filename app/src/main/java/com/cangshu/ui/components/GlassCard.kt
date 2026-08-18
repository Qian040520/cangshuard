package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.GlassBorder
import com.cangshu.ui.theme.GlassDarkAlpha40
import com.cangshu.ui.theme.GlassWhiteAlpha70

/**
 * 液态玻璃卡片（Glassmorphism）— 分层结构
 *
 * 关键设计：玻璃=「背景层 + 边框高光 + 清晰内容层」三层分离，
 * 内容（图标/文字）永不被模糊，保证可读性。
 * - 背景层：半透明白色（70% α），透出后方内容产生玻璃通透感
 * - 边框层：40% 白细边 + 顶部高光线，模拟玻璃边缘反光
 * - 内容层：完全清晰，独立于玻璃背景
 *
 * @param darkVariant 深色玻璃（用于海军蓝背景上的卡片）
 * @param highlightTop 是否显示顶部高光线（玻璃反光细节）
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    darkVariant: Boolean = false,
    cornerRadius: Dp = 20.dp,
    borderWidth: Dp = 1.dp,
    elevation: Dp = 2.dp,
    highlightTop: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shape: Shape? = null,
    content: @Composable () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val cardShape = shape ?: RoundedCornerShape(cornerRadius)
    val bgColor = when {
        // darkVariant：海军蓝半透明玻璃（总览卡用）
        darkVariant -> if (isDark) Color(0xCC1A3A5C) else Color(0xCC1A3A5C)
        else -> if (isDark) GlassDarkAlpha40 else GlassWhiteAlpha70
    }
    val borderColor = if (isDark) GlassBorder.copy(alpha = 0.3f) else GlassBorder

    Box(modifier = modifier) {
        // ---- 背景层：半透明 + 边框 + 阴影（不模糊内容）----
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(cardShape)
                .shadow(elevation, cardShape, clip = false)
                .background(bgColor)
                .border(borderWidth, borderColor, cardShape)
        )

        // ---- 顶部高光线（玻璃反光细节）----
        if (highlightTop) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.35f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = 60f
                        )
                    )
            )
        }

        // ---- 内容层：完全清晰 ----
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

/**
 * 液态玻璃栏（底部导航等）— 分层 + 顶部高光线（苹果 Tab Bar 质感）
 */
@Composable
fun GlassBar(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) GlassDarkAlpha40 else GlassWhiteAlpha70
    val borderColor = if (isDark) GlassBorder.copy(alpha = 0.3f) else GlassBorder
    val barShape = RoundedCornerShape(cornerRadius)

    Box(modifier = modifier) {
        // 背景层：半透明白，透出滚动内容
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(bgColor)
                .border(1.dp, borderColor, barShape)
        )
        // 顶部高光线（苹果式玻璃高光）
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.15f else 0.45f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = 24f
                    )
                )
        )
        // 内容层
        Box(modifier = Modifier) {
            content()
        }
    }
}

/**
 * 玻璃态芯片（状态标签等小元素）
 */
@Composable
fun GlassChip(
    modifier: Modifier = Modifier,
    tint: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (tint != Color.Transparent) tint.copy(alpha = 0.9f)
    else if (isDark) GlassDarkAlpha40 else GlassWhiteAlpha70
    val borderColor = if (isDark) GlassBorder.copy(alpha = 0.3f) else GlassBorder

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
    ) {
        content()
    }
}
