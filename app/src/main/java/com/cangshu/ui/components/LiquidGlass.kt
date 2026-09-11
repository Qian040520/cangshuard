package com.cangshu.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.cangshu.ui.theme.Accent
import com.cangshu.ui.theme.LocalIsDark
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL3
import java.util.function.Consumer

/**
 * 液态玻璃（Apple Liquid Glass / iOS 26）在 Compose 端的统一实现。
 *
 * 分层结构（自外向内）：
 * 1. 彩色软阴影（玻璃与内容之间的空气感）
 * 2. 半透明材质底色（浅：白透 / 深：黑透 / tinted：主蓝透）
 * 3. 顶部镜面高光（specular，玻璃弧面的反射）
 * 4. 底部内阴影（厚度感）
 * 5. 渐变发丝描边（上亮下暗 = 边缘折光）
 *
 * 内容之上的浮动控件不做背景模糊（逐帧捕获代价太高，会重演觅回页卡顿）；
 * Sheet / 弹窗是独立窗口，用 API 31+ 的 Window.setBackgroundBlurRadius 拿真模糊。
 */
enum class GlassTier {
    /** 胶囊按钮 / 图标圆 / 搜索框 / Chip */
    Compact,

    /** FAB / 底栏 / 大容器：阴影更重、材质更厚 */
    Prominent
}

@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tier: GlassTier = GlassTier.Compact,
    tinted: Boolean = false
): Modifier {
    val isDark = LocalIsDark.current
    val prominent = tier == GlassTier.Prominent

    val tint = when {
        tinted -> Accent.copy(alpha = if (isDark) 0.82f else 0.90f)
        isDark -> Color(0xFF141416).copy(alpha = if (prominent) 0.66f else 0.58f)
        else -> Color.White.copy(alpha = if (prominent) 0.72f else 0.62f)
    }
    val specTop = when {
        tinted -> Color.White.copy(alpha = 0.38f)
        isDark -> Color.White.copy(alpha = if (prominent) 0.22f else 0.18f)
        else -> Color.White.copy(alpha = if (prominent) 0.60f else 0.50f)
    }
    val bottomShade = if (isDark) Color.Black.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.05f)
    val edgeTop = if (isDark) Color.White.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.85f)
    val edgeBottom = if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.28f)
    val shadowColor = when {
        tinted -> Accent.copy(alpha = 0.35f)
        isDark -> Color.Black.copy(alpha = 0.55f)
        else -> Color.Black.copy(alpha = 0.14f)
    }
    val elevation = if (prominent) 10.dp else 4.dp

    return this
        .shadow(elevation, shape, clip = false, ambientColor = shadowColor, spotColor = shadowColor)
        .background(tint, shape)
        .clip(shape)
        .drawBehind {
            drawRect(
                Brush.verticalGradient(
                    listOf(specTop, Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.5f
                )
            )
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.Transparent, bottomShade),
                    startY = size.height * 0.62f,
                    endY = size.height
                )
            )
        }
        .border(
            BorderStroke(0.8.dp, Brush.verticalGradient(listOf(edgeTop, edgeBottom))),
            shape
        )
}

/** 按压微缩（Apple 全系统统一微交互） */
@Composable
private fun pressScale(pressed: Boolean, target: Float = 0.96f): Float {
    val scale by animateFloatAsState(
        targetValue = if (pressed) target else 1f,
        label = "glassPressScale"
    )
    return scale
}

/**
 * 液态玻璃胶囊按钮 — 替代 OutlinedButton / 纯色 Button
 * tinted = true 为主蓝着色玻璃（主 CTA / 保存）
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tinted: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 40.dp,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = pressScale(pressed && enabled)

    Row(
        modifier = modifier
            .scale(scale)
            .liquidGlass(RoundedCornerShape(50), GlassTier.Compact, tinted)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .height(height)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) { content() }
}

/** 纯文字玻璃按钮（顶栏「保存」等） */
@Composable
fun GlassTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tinted: Boolean = true,
    enabled: Boolean = true
) {
    GlassButton(onClick, modifier, tinted = tinted, enabled = enabled, height = 34.dp) {
        Text(
            text = text,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
            color = if (tinted) Color.White else textL1()
        )
    }
}

/** 液态玻璃图标圆 — 顶栏 / 工具条图标按钮（iOS 26 导航按钮形态） */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tintActive: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = pressScale(pressed)

    Box(
        modifier = modifier
            .size(36.dp)
            .scale(scale)
            .liquidGlass(CircleShape, GlassTier.Compact, tinted = tintActive)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(19.dp),
            tint = if (tintActive) Color.White else textL1()
        )
    }
}

/**
 * 全局液态玻璃 Sheet — 替代裸 ModalBottomSheet
 * 容器透明 + 窗口级真背景模糊（API 31+），内容坐在磨砂玻璃上
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CangshuSheet(
    onDismiss: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDark.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.30f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(textL3())
            )
        }
    ) {
        val blurEnabled by rememberSheetBlurEnabled()
        val spec = sheetSpecular()
        // 容器透明会使 contentColorFor 退化为黑色，暗色下须显式提供内容色
        CompositionLocalProvider(LocalContentColor provides textL1()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(sheetGlassTint(blurEnabled))
                    .drawBehind {
                        drawRect(
                            Brush.verticalGradient(
                                listOf(spec, Color.Transparent),
                                startY = 0f,
                                endY = size.height.coerceAtMost(160f)
                            )
                        )
                    }
            ) { content() }
        }
    }
}

@Composable
private fun sheetGlassTint(blurEnabled: Boolean): Color {
    val isDark = LocalIsDark.current
    // 无窗口模糊时（软件渲染 / 省电模式）退回厚材质，保证内容可读
    return if (blurEnabled) {
        if (isDark) Color(0xFF141416).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.68f)
    } else {
        if (isDark) Color(0xFF141416).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.94f)
    }
}

@Composable
private fun sheetSpecular(): Color =
    if (LocalIsDark.current) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)

/** 标准模拟器指纹：其软件渲染声称支持窗口模糊但实际不绘制 */
private val BLUR_NOOP_EMULATOR: Boolean =
    Build.HARDWARE.contains("ranchu") || Build.HARDWARE.contains("goldfish") ||
        Build.FINGERPRINT.startsWith("generic") || Build.MODEL.contains("Emulator")

/** Sheet 窗口真背景模糊：独立窗口才能拿到跨窗口模糊，内容层不做逐帧捕获 */
@Composable
private fun rememberSheetBlurEnabled(): State<Boolean> {
    val enabled = remember { mutableStateOf(false) }
    val view = LocalView.current
    val density = LocalDensity.current
    DisposableEffect(view) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@DisposableEffect onDispose {}
        val window = (view.parent as? DialogWindowProvider)?.window
            ?: return@DisposableEffect onDispose {}
        val wm = view.context.getSystemService(WindowManager::class.java)
            ?: return@DisposableEffect onDispose {}
        // 模拟器的软件渲染声称支持跨窗口模糊但实际不绘制（幽灵残影），直接走厚材质回退
        enabled.value = wm.isCrossWindowBlurEnabled && !BLUR_NOOP_EMULATOR
        val listener = Consumer<Boolean> { enabled.value = it && !BLUR_NOOP_EMULATOR }
        wm.addCrossWindowBlurEnabledListener(listener)
        window.setBackgroundBlurRadius(with(density) { 48.dp.roundToPx() })
        onDispose { wm.removeCrossWindowBlurEnabledListener(listener) }
    }
    return enabled
}
