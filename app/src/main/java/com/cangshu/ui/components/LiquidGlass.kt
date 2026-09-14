package com.cangshu.ui.components

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.cangshu.ui.theme.Accent
import com.cangshu.ui.theme.LocalIsDark
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL3
import java.util.function.Consumer
import kotlinx.coroutines.delay

/**
 * 液态玻璃（参照 Vitaforge 规格移植）在 Compose 端的统一实现。
 *
 * 规格的光学签名（CSS）：
 * 1. 近透明填充：base rgba(255,255,255,0.01)+luminosity / selected 0.12
 * 2. backdrop-filter 真模糊（Compose 窗口内控件拿不到跨层模糊，按主题取最低可读填充近似）
 * 3. inset 0 1px 1px 顶部内高光（selected 0 1px 2px .2）
 * 4. 1.4px 对称亮边渐变描边：顶/底 0.45、20%/80% 0.15、中段全透（selected 0.6/0.25）
 * 规格没有外阴影 / 径向透镜 / 宽镜面高光，故一并去除。
 *
 * Sheet / 弹窗是独立窗口，仍用 API 31+ 的 Window.setBackgroundBlurRadius 拿真模糊。
 */
enum class GlassTier {
    /** 胶囊按钮 / 图标圆 / 搜索框 / Chip */
    Compact,

    /** FAB / 底栏 / 大容器：填充与亮边更重一档 */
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

    // 1. 填充：规格近透明；浅色页底近白，需一点填充才成"面"
    val fill = when {
        tinted -> Accent.copy(alpha = if (isDark) 0.62f else 0.68f)
        isDark -> Color.White.copy(alpha = if (prominent) 0.12f else 0.06f)
        else -> Color.White.copy(alpha = if (prominent) 0.46f else 0.30f)
    }
    // 3. inset 顶部高光（贴合顶边的窄反射带）
    val insetTop = when {
        tinted -> Color.White.copy(alpha = 0.28f)
        isDark -> Color.White.copy(alpha = if (prominent) 0.20f else 0.12f)
        else -> Color.White.copy(alpha = if (prominent) 0.60f else 0.45f)
    }
    // 4. 对称上下亮边强度：规格 0.45 / selected 0.6
    val edge = when {
        tinted -> 0.75f
        isDark -> if (prominent) 0.60f else 0.45f
        else -> if (prominent) 0.95f else 0.80f
    }

    return this
        .background(fill, shape)
        .clip(shape)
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
            BorderStroke(1.4.dp, Brush.verticalGradient(colorStops = glassEdgeStops(edge))),
            shape
        )
}

/** 规格描边停点：顶/底 edge、20%/80% 为 edge/3、中段全透（对称上下亮边） */
internal fun glassEdgeStops(edge: Float): Array<Pair<Float, Color>> {
    val mid = edge / 3f
    return arrayOf(
        0f to Color.White.copy(alpha = edge),
        0.20f to Color.White.copy(alpha = mid),
        0.40f to Color.Transparent,
        0.60f to Color.Transparent,
        0.80f to Color.White.copy(alpha = mid),
        1f to Color.White.copy(alpha = edge)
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
        var sheetTopPx by remember { mutableStateOf(0) }
        // 无真模糊时才需要自捕霜化底；真模糊由合成器直接处理
        val frost by rememberSheetFrost(enabled = !blurEnabled, sheetTopPx = sheetTopPx)
        val spec = sheetSpecular()
        val sheetTopShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        // 容器透明会使 contentColorFor 退化为黑色，暗色下须显式提供内容色
        CompositionLocalProvider(LocalContentColor provides textL1()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { sheetTopPx = it.positionInWindow().y.toInt() }
                    .clip(sheetTopShape)
                    .background(sheetGlassTint(blurEnabled, frost != null), sheetTopShape)
                    .drawBehind {
                        // 1. 霜化底：1/8 降采样捕获双线性放大 = Apple 软磨砂 wash
                        frost?.let {
                            drawImage(
                                image = it,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(it.width, it.height),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                                filterQuality = FilterQuality.Medium
                            )
                        }
                        // 2. 顶部弧形镜面高光
                        drawRect(
                            Brush.verticalGradient(
                                listOf(spec, Color.Transparent),
                                startY = 0f,
                                endY = size.height.coerceAtMost(160f)
                            )
                        )
                    }
                    // 整周折光亮边：顶部最亮、四分之一高度内衰减完（下缘不出线）
                    .border(
                        BorderStroke(
                            1.dp,
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to sheetRim(),
                                    0.25f to Color.Transparent
                                )
                            )
                        ),
                        sheetTopShape
                    )
            ) { content() }
        }
    }
}

@Composable
private fun sheetGlassTint(blurEnabled: Boolean, hasFrost: Boolean): Color {
    val isDark = LocalIsDark.current
    return when {
        // 真模糊：薄 tint，材质体由模糊层提供
        blurEnabled -> if (isDark) Color(0xFF141416).copy(alpha = 0.62f) else Color.White.copy(alpha = 0.68f)
        // 霜化底：捕获不含 scrim，wash 偏艳，tint 压厚一档只留颜色晕
        hasFrost -> if (isDark) Color(0xFF141416).copy(alpha = 0.70f) else Color.White.copy(alpha = 0.72f)
        // 什么都拿不到（捕获失败）：厚材质保底可读
        else -> if (isDark) Color(0xFF141416).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.90f)
    }
}

/** Dialog/Sheet 的 LocalContext 是 ContextWrapper 链，需解包才能拿到宿主 Activity 的窗口 */
private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Sheet 霜化底捕获：Sheet 是独立窗口，PixelCopy 能拿到它「背后」的 Activity 窗口区域
 * （不含 Sheet 自身，无反馈回路）；按 1/8 尺寸捕获再双线性放大 = Apple 的软磨砂 wash。
 * 仅在无真窗口模糊的路径启用（模拟器软件渲染 / API<31）；展开动画落定后捕一次，
 * Sheet 打开期间背后内容静止，单次捕获足够。
 */
@Composable
private fun rememberSheetFrost(enabled: Boolean, sheetTopPx: Int): State<ImageBitmap?> {
    val frost = remember { mutableStateOf<ImageBitmap?>(null) }
    val view = LocalView.current
    val context = LocalContext.current
    LaunchedEffect(view, enabled, sheetTopPx) {
        frost.value = null
        val activity = context.findActivity()
        if (!enabled || activity == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) {
            return@LaunchedEffect
        }
        if (sheetTopPx <= 0) return@LaunchedEffect
        // 等展开动画落定，避免捕到半程帧
        delay(400)
        val window = activity.window
        val decor = window.decorView
        // 霜化区域 = Sheet 可见矩形（顶 = Sheet 在窗口中的实测 y，底 = 窗口底）
        val top = sheetTopPx.coerceIn(0, decor.height - 1)
        val w = decor.width
        val h = decor.height - top
        if (w <= 0 || h <= 0) return@LaunchedEffect
        val small = Bitmap.createBitmap((w / 16).coerceAtLeast(1), (h / 16).coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        try {
            PixelCopy.request(
                window,
                Rect(0, top, w, decor.height),
                small,
                { code ->
                    if (code == PixelCopy.SUCCESS) {
                        frost.value = small.asImageBitmap()
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (_: Exception) {
            // 捕获失败保持 null，走厚材质保底
        }
    }
    return frost
}

/** Sheet 顶边折光亮边（与 liquidGlass rim 同族） */
@Composable
private fun sheetRim(): Color =
    if (LocalIsDark.current) Color.White.copy(alpha = 0.40f) else Color.White.copy(alpha = 0.90f)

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
