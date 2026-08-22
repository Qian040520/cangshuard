package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.cangshu.ui.theme.LocalIsDark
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
import com.cangshu.ui.theme.GlassDarkBorder
import com.cangshu.ui.theme.GlassWhiteAlpha70

/**
 * 白卡容器（「有数」风格）— 分层结构
 *
 * 设计要点：大圆角 24dp、极轻微柔和阴影、细浅灰描边、靠留白分层，不做厚重投影。
 * - 背景层：95% 白（浅色）/ 深色卡片（暗色）
 * - 边框层：1dp 浅灰细边
 * - 内容层：完全清晰
 *
 * @param darkVariant 预留参数（当前统一为白色系，保证视觉一致）
 * @param highlightTop 顶部淡高光线（弱化，保留细微质感）
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    darkVariant: Boolean = false,
    cornerRadius: Dp = 24.dp,
    borderWidth: Dp = 1.dp,
    elevation: Dp = 1.dp,
    highlightTop: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shape: Shape? = null,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val cardShape = shape ?: RoundedCornerShape(cornerRadius)
    val bgColor = if (isDark) GlassDarkAlpha40 else GlassWhiteAlpha70
    val borderColor = if (isDark) GlassDarkBorder else GlassBorder

    Box(modifier = modifier) {
        // ---- 背景层：近白 + 细边框 + 极轻阴影 ----
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(cardShape)
                .shadow(elevation, cardShape, clip = false)
                .background(bgColor)
                .border(borderWidth, borderColor, cardShape)
        )

        // ---- 顶部淡高光线（极轻，模拟玻璃反光）----
        if (highlightTop) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = 48f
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
 * 白色圆角容器（底部导航 / 统计卡等）
 * 「有数」风格：白色悬浮圆角 + 细边框 + 轻阴影
 */
@Composable
fun GlassBar(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val bgColor = if (isDark) GlassDarkAlpha40 else GlassWhiteAlpha70
    val borderColor = if (isDark) GlassDarkBorder else GlassBorder
    val barShape = RoundedCornerShape(cornerRadius)

    Box(modifier = modifier) {
        // 背景层：近白 + 细边框 + 轻阴影
        Box(
            modifier = Modifier
                .matchParentSize()
                .shadow(4.dp, barShape, clip = false)
                .background(bgColor)
                .border(1.dp, borderColor, barShape)
        )
        // 内容层
        Box(modifier = Modifier) {
            content()
        }
    }
}

/**
 * 轻量芯片（标签 / 状态小元素）— 白底浅灰描边
 */
@Composable
fun GlassChip(
    modifier: Modifier = Modifier,
    tint: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val bgColor = if (tint != Color.Transparent) tint.copy(alpha = 0.9f)
    else if (isDark) GlassDarkAlpha40 else GlassWhiteAlpha70
    val borderColor = if (isDark) GlassDarkBorder else GlassBorder

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        content()
    }
}
