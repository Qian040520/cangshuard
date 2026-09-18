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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.CardShadowColor
import com.cangshu.ui.theme.DarkSecondarySystemBackground
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.PRESS_SCALE
import com.cangshu.ui.theme.SecondarySystemBackground
import com.cangshu.ui.theme.cardGlassFill
import com.cangshu.ui.theme.barGlassFill
import com.cangshu.ui.theme.glassEdge
import com.cangshu.ui.theme.pageBg

/**
 * 卡片容器 — iOS 规范磨砂玻璃
 *
 * 设计要点：
 * - 默认走 liquidGlass(Card 档)：折射真实页面背景 + 20dp 背景模糊，填充白 12%（浅档 72%）
 * - 玻璃不可用（无 Haze source / API<31 / 模拟器软件渲染）时由 liquidGlass
 *   自动退化为静态磨砂 + 亮边描边，观感连续不跳变
 * - 极淡阴影：模糊 8dp、5% 黑（iOS 卡片靠材质分层而非重投影，阴影只做贴地感）
 * - solid=true 保留不透明预混底：用于卡后垫滑动操作层的场景（半透明会透出操作色）
 * - 圆角：列表卡 16dp（默认）/ 统计横幅 24dp / 弹窗 28dp
 * - onClick 非空时整卡可点，按压 scale 0.96 + alpha 0.85（规范，无水波纹）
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
    val edge = glassEdge()
    // solid：把规范填充色预混合到页底得到不透明色——视觉=玻璃、物理=不透明
    val solidFill = compositeOver(cardGlassFill(), cardGlassFill().alpha, pageBg())

    // 按压态 scale 0.96 + alpha 0.85（Apple 全系统统一微交互，替代水波纹）
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) PRESS_SCALE else 1f,
        animationSpec = tween(120),
        label = "cardPressScale"
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed && onClick != null) PRESS_ALPHA else 1f,
        animationSpec = tween(120),
        label = "cardPressAlpha"
    )

    Box(
        modifier = modifier
            .scale(pressScale)
            .alpha(pressAlpha)
            // 规范卡片阴影：极淡，靠 ambient/spot 双 5% 黑压住厚度；clip=false 以免裁掉外溢
            .shadow(8.dp, cardShape, clip = false,
                ambientColor = CardShadowColor, spotColor = CardShadowColor)
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(elevation, cardShape, clip = false)
                } else Modifier
            )
            .then(
                if (solid) Modifier.clip(cardShape).background(solidFill)
                else Modifier.liquidGlass(cardShape, GlassTier.Card, fill = cardGlassFill())
            )
            .drawBehind {
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (isDark) 0.12f else 0.45f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = 1.5.dp.toPx()
                    )
                )
            }
            .border(BorderStroke(1.dp, edge), cardShape)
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
 * 底部导航栏容器 — iOS 规范磨砂玻璃栏
 *
 * 设计要点：
 * - 折射真实背景（页面底色 / 自定义壁纸 / 滚动内容）+ 30dp 背景模糊
 * - 填充 barGlassFill：深白 8% / 浅白 68%，绝不用实心纯黑
 * - 底栏在 NavHost source 之外，refractContent=true 才能同时折射背景与页面内容
 */
@Composable
fun GlassBar(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .liquidGlass(
                RoundedCornerShape(cornerRadius),
                GlassTier.Prominent,
                refractContent = true,
                fill = barGlassFill()
            )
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

/** fg 以 alpha 叠在 bg 上的不透明合成色（玻璃降级为静态材质时用：视觉=玻璃、物理=不透明） */
internal fun compositeOver(fg: Color, alpha: Float, bg: Color): Color = Color(
    red = fg.red * alpha + bg.red * (1 - alpha),
    green = fg.green * alpha + bg.green * (1 - alpha),
    blue = fg.blue * alpha + bg.blue * (1 - alpha)
)
