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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.cangshu.ui.theme.systemFill
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL3
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.SurfaceProfile
import dev.chrisbanes.haze.glass.hazeGlass
import java.util.function.Consumer
import kotlinx.coroutines.delay

/**
 * 全局 Haze Glass 状态。GradientBackground 提供背景 source，MainScaffold 再给
 * NavHost 挂一个更高 zIndex 的内容 source；由此：
 * - 底栏等 source 外浮动件可同时折射背景与页面内容；
 * - 页面内浮动件按 Behind 策略只取低 zIndex 的背景 source，
 *   不会把自身所在的 NavHost source 画进自身（避免反馈回路）。
 */
val LocalLiquidGlassState = compositionLocalOf<HazeState?> { null }

/**
 * Apple 风格液态玻璃的统一入口。
 *
 * Haze Glass 负责真实背景采样、边缘折射、深度模糊、Fresnel/镜面高光与色散；
 * 这里只保留中性材质参数：玻璃不染色，彩色只允许出现在主操作 / 选中态。
 * 设备不支持 Glass runtime 时，Haze 会自动降级为可读的中性材质。
 */
enum class GlassTier {
    /** 胶囊按钮 / 图标圆 / 搜索框 / Chip */
    Compact,

    /** FAB / 底栏 / 大容器：折射与深度稍强一档 */
    Prominent
}

@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tier: GlassTier = GlassTier.Compact,
    tinted: Boolean = false,
    refractContent: Boolean = false
): Modifier {
    val isDark = LocalIsDark.current
    val prominent = tier == GlassTier.Prominent
    val hazeState = LocalLiquidGlassState.current
    val roundedShape = shape as? RoundedCornerShape

    if (hazeState == null || roundedShape == null) {
        return fallbackLiquidGlass(shape, isDark, prominent, tinted)
    }

    val style = remember(isDark, prominent, tinted, roundedShape) {
        GlassStyle.regular.then {
            shape(roundedShape)
            backgroundColor(
                when {
                    tinted -> Accent.copy(alpha = 0.20f)
                    isDark -> Color.Black.copy(alpha = 0.24f)
                    else -> Color.White.copy(alpha = 0.20f)
                }
            )
            tint(
                when {
                    tinted -> Accent.copy(alpha = 0.10f)
                    isDark -> Color.White.copy(alpha = 0.04f)
                    else -> Color.Black.copy(alpha = 0.03f)
                }
            )
            optics(
                refractionStrength = if (prominent) 0.60f else 0.44f,
                refractionHeightFraction = if (prominent) 0.22f else 0.18f,
                refractionDisplacement = if (prominent) 16.dp else 12.dp,
                depth = if (prominent) 0.24f else 0.14f,
                blurRadius = if (prominent) 20.dp else 14.dp,
                refractionFoldStrength = if (prominent) 0.22f else 0.16f
            )
            specularIntensity(if (prominent) 0.48f else 0.36f)
            ambientResponse(if (prominent) 0.38f else 0.28f)
            edgeSoftness(2.dp)
            surfaceProfile(SurfaceProfile.Squircle)
            chromaticAberrationStrength(if (prominent) 0.04f else 0.02f)
            contrast(0.04f)
            whitePoint(0.02f)
            // 色度增益 > 1：玻璃后的色彩被透镜放大（Apple 液态玻璃签名属性）
            chromaMultiplier(if (prominent) 1.14f else 1.08f)
            contentNormalBlend(0.12f)
            specularExponent(28f)
            fresnelExponent(3.2f)
        }
    }

    val input = remember(hazeState, refractContent) {
        HazeInput.Sources(
            state = hazeState,
            // 页内玻璃（默认）：只采样 zIndex 0 的背景 source。NavHost(z1) 包含
            // 元素自身，采样它会把运动中的内容（如分段滑块）的旧帧折射进玻璃，
            // 产生幽灵残影/拖影；底栏等 source 外铬件传 refractContent=true。
            selection = if (refractContent) HazeSourceSelection.Behind
            else HazeSourceSelection.Behind.where { it.zIndex < 1f },
            // 不保留已失效的旧帧，避免过渡动画期间玻璃重放出上一帧内容
            retention = HazeSourceRetention.ClearWhenUnavailable
        )
    }

    return this
        .hazeGlass(
            input = input,
            style = style
        )
        .clip(roundedShape)
}

/** 无 Haze source / 非圆角矩形形状时的静态可读回退，保持既有 API 不破坏调用方。 */
private fun Modifier.fallbackLiquidGlass(
    shape: Shape,
    isDark: Boolean,
    prominent: Boolean,
    tinted: Boolean
): Modifier {
    val fill = when {
        tinted -> Accent.copy(alpha = if (isDark) 0.62f else 0.68f)
        isDark -> Color.White.copy(alpha = if (prominent) 0.12f else 0.06f)
        else -> Color.White.copy(alpha = if (prominent) 0.46f else 0.30f)
    }
    val insetTop = when {
        tinted -> Color.White.copy(alpha = 0.28f)
        isDark -> Color.White.copy(alpha = if (prominent) 0.20f else 0.12f)
        else -> Color.White.copy(alpha = if (prominent) 0.60f else 0.45f)
    }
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
 * 实心胶囊按钮 — 替代 OutlinedButton / 纯色 Button
 * tinted = true 主蓝实底（主 CTA / 保存）；默认 systemFill 灰底
 * 页内控件按 Apple 语义用实心材质，玻璃只留给底栏/Sheet 等铬件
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
            .alpha(if (enabled) 1f else 0.4f)
            .background(if (tinted) Accent else systemFill(), RoundedCornerShape(50))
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

/**
 * 玻璃图标圆 — 顶栏 / 工具条图标按钮（iOS 导航按钮形态）
 * 液态玻璃材质：折射真实背景（含自定义壁纸），玻璃不可用时回退静态可读材质；
 * tintActive = 主操作态，保持实心主蓝（彩色只给主操作）
 */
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
            .then(
                if (tintActive) {
                    Modifier.background(Accent, CircleShape)
                } else {
                    Modifier.liquidGlass(CircleShape, GlassTier.Compact)
                }
            )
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
                        // 1. 霜化底：1/8 降采样捕获双线性放大 = Apple 软磨砂 wash。
                        //    必须半透明绘制——位图捕的是未压暗的原亮度内容且不含 tint，
                        //    不透明会盖住 tint，自定义背景越艳 Sheet 越失真（比周围亮、深度反了）
                        frost?.let {
                            drawImage(
                                image = it,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(it.width, it.height),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                                alpha = 0.42f,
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
