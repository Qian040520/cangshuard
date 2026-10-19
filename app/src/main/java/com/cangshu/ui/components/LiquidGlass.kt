package com.cangshu.ui.components

import android.graphics.Bitmap
import android.os.Build
import android.view.PixelCopy
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.Accent
import com.cangshu.ui.theme.CardGlassFillDark
import com.cangshu.ui.theme.CardGlassFillLight
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.LocalIsDark
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.PRESS_SCALE
import com.cangshu.ui.theme.controlGlassFill
import com.cangshu.ui.theme.pageBg
import com.cangshu.ui.theme.sheetSurface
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

/**
 * 全局 Haze Glass 状态。GradientBackground 提供背景 source，MainScaffold 再给
 * NavHost 挂一个更高 zIndex 的内容 source；由此：
 * - 底栏等 source 外浮动件可同时折射背景与页面内容；
 * - 页面内浮动件按 Behind 策略只取低 zIndex 的背景 source，
 *   不会把自身所在的 NavHost source 画进自身（避免反馈回路）。
 */
val LocalLiquidGlassState = compositionLocalOf<HazeState?> { null }

/**
 * 胶囊 / 圆形统一形状。
 *
 * 不要用 CircleShape：它是 GenericShape，liquidGlass 的 `shape as? RoundedCornerShape`
 * 判定会失败并静默退回静态材质，拿不到真实背景折射。正方形上本常量等价于圆，
 * 矩形上等价于半高胶囊。单例常量同时让 style 的 remember 命中缓存。
 */
val PercentShape50 = RoundedCornerShape(percent = 50)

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

    /** 页面卡片：填充按规范（深白 12%），折射弱于铬件以保证正文可读 */
    Card,

    /** FAB / 底栏 / 大容器：折射与深度最强一档 */
    Prominent
}

/** 该档位的背景模糊半径（规范：控件 14 / 卡片 20 / 底栏 30dp） */
val GlassTier.blurRadius: Dp
    get() = when (this) {
        GlassTier.Compact -> CangshuTokens.Blur.control
        GlassTier.Card -> CangshuTokens.Blur.card
        GlassTier.Prominent -> CangshuTokens.Blur.bar
    }

/** 该档位的折射/深度强度：卡片最弱，避免底下内容把正文搅糊 */
private val GlassTier.opticsScale: Float
    get() = when (this) {
        GlassTier.Compact -> 0.72f
        GlassTier.Card -> 0.58f
        GlassTier.Prominent -> 1f
    }

/**
 * Apple 风格液态玻璃的统一入口。
 *
 * **只有铬件走真折射**：`refractContent = true` 表示这件玻璃在 NavHost source 之外
 * （底部导航栏、GlassBar 这类浮在内容上的容器），全 App 同屏最多 1–2 个，逐帧采样付得起。
 * 页面内的卡片 / 胶囊 / 图标圆一律走 [staticFrostedGlass]：
 * 真机反馈两件事 —— ① 列表每张卡一个实时采样层，一屏 7–10 层直接掉帧；
 * ② haze 把采样到的背景画进图层的**矩形**边界，圆角靠着色器自己算，
 * 页面切换与入场动画期间（alpha 动画还会强制生成矩形离屏层）矩形边框会露出来。
 * 2026-10 用户真机验收后定下这个口径：卡片改静态材质，玻璃只留铬件。
 *
 * Haze Glass 负责真实背景采样、边缘折射、深度模糊、Fresnel/镜面高光与色散；
 * 这里只保留中性材质参数：玻璃不染色，彩色只允许出现在主操作 / 选中态。
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tier: GlassTier = GlassTier.Compact,
    tinted: Boolean = false,
    refractContent: Boolean = false,
    fill: Color = Color.Unspecified
): Modifier {
    val isDark = LocalIsDark.current
    val prominent = tier == GlassTier.Prominent
    val hazeState = LocalLiquidGlassState.current
    val roundedShape = shape as? RoundedCornerShape
    // 未显式给填充色时按深浅模式取 iOS 材质令牌：卡片白 12%、其余取控件档
    val glassFill = if (tinted) Accent.copy(alpha = 0.55f) else when {
        fill != Color.Unspecified -> fill
        !isDark && tier == GlassTier.Card -> CardGlassFillLight
        isDark && tier == GlassTier.Card -> CardGlassFillDark
        else -> Color.Unspecified
    }

    if (hazeState == null || roundedShape == null || !BLUR_CAPABLE || !refractContent || !LIVE_GLASS_ENABLED) {
        return staticFrostedGlass(shape, isDark, prominent, tinted, glassFill)
    }

    val style = remember(isDark, tier, tinted, roundedShape, glassFill) {
        val optics = tier.opticsScale
        GlassStyle.regular.then {
            shape(roundedShape)
            backgroundColor(
                when {
                    glassFill != Color.Unspecified -> glassFill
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
                refractionStrength = 0.60f * optics,
                refractionHeightFraction = 0.22f * optics,
                refractionDisplacement = 16.dp * optics,
                depth = 0.24f * optics,
                blurRadius = tier.blurRadius,
                refractionFoldStrength = 0.22f * optics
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

/**
 * 静态磨砂降级 —— 设备渲染不出背景模糊时使用：
 * 无 Haze source / 形状不是 RoundedCornerShape / API 31 以下 / 软件渲染模拟器。
 *
 * 关键处理：把规范的低透明填充**先预混到页面底色**，画成不透明材质。
 * 白 12% 在有模糊时靠「透底 + 糊底」成面；没有模糊时直接画 12% 会薄到近乎透明，
 * 卡片和底栏一起糊进背景读不出来 —— 装机实测过：模拟器上壁纸圆的边缘透过统计卡
 * 仍是锐边，卡片等于没材质。预混后色值与真玻璃一致，只是少了糊味，
 * 正是规范「backdropBlur 在低端机型降级为半透明白色背景」要的那一档。
 */
@Composable
private fun Modifier.staticFrostedGlass(
    shape: Shape,
    isDark: Boolean,
    prominent: Boolean,
    tinted: Boolean,
    fill: Color = Color.Unspecified
): Modifier {
    val pageBase = pageBg()
    val rawFill = when {
        tinted -> Accent.copy(alpha = if (isDark) 0.62f else 0.68f)
        fill != Color.Unspecified -> fill
        isDark -> Color.White.copy(alpha = if (prominent) 0.12f else 0.06f)
        else -> Color.White.copy(alpha = if (prominent) 0.46f else 0.30f)
    }
    val resolvedFill =
        if (rawFill.alpha > 0.99f) rawFill else compositeOver(rawFill, rawFill.alpha, pageBase)
    val insetTop = when {
        tinted -> Color.White.copy(alpha = 0.28f)
        isDark -> Color.White.copy(alpha = if (prominent) 0.20f else 0.12f)
        else -> Color.White.copy(alpha = if (prominent) 0.60f else 0.45f)
    }
    // 亮边强度：小控件（胶囊/图标圆）收一档，否则装机上会出现明显光晕
    val edge = when {
        tinted -> if (prominent) 0.75f else 0.18f
        isDark -> if (prominent) 0.60f else 0.26f
        else -> if (prominent) 0.95f else 0.60f
    }

    return this
        .background(resolvedFill, shape)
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

/**
 * 按压微缩（Apple 全系统统一微交互）：scale 0.96 + alpha 0.85。
 * 返回 Pair 便于调用方一次 `.scale().alpha()` 应用完整规范态。
 */
@Composable
private fun pressState(pressed: Boolean): Pair<Float, Float> {
    val scale by animateFloatAsState(
        targetValue = if (pressed) PRESS_SCALE else 1f,
        label = "glassPressScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) PRESS_ALPHA else 1f,
        label = "glassPressAlpha"
    )
    return scale to alpha
}

/** 规范按压态：0.96 缩放 + 0.85 透明度，替代水波纹（全 App 可点件统一） */
@Composable
fun Modifier.pressEffect(pressed: Boolean, enabled: Boolean = true): Modifier {
    val (scale, alpha) = pressState(pressed && enabled)
    return this.scale(scale).alpha(alpha)
}

/**
 * 无水波纹点击。
 *
 * iOS 全程没有 Material ripple，反馈只有 pressEffect 的缩放 + 透明度；
 * 因此所有可点件必须走这里而不是裸 clickable（裸 clickable 会带上主题指示器）。
 * interactionSource 由调用方持有，才能同时喂给 pressEffect。
 */
@Composable
fun Modifier.rippleClickable(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    onClick: () -> Unit
): Modifier = this.clickable(
    interactionSource = interactionSource,
    indication = null,
    enabled = enabled,
    onClickLabel = onClickLabel,
    onClick = onClick
)

/**
 * 胶囊按钮 — iOS 规范主/次按钮
 *
 * - 主按钮（tinted = true）：高 48dp、主蓝实底、白字（规范「保存」这类主 CTA）
 * - 次按钮：高 40dp、半透明白 15% 真实磨砂玻璃、L1 字
 * - 圆角：RoundedCornerShape(50) = 半高胶囊，48dp 高即 24dp 圆角，与规范同值
 * - 按压：scale 0.96 + alpha 0.85（pressEffect），无水波纹
 *
 * @param height 显式高度；不传则按主/次取规范值（紧凑场景自己传 34/36dp）
 */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tinted: Boolean = false,
    enabled: Boolean = true,
    height: Dp? = null,
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val resolvedHeight = height
        ?: if (tinted) CangshuTokens.Size.buttonPrimary else CangshuTokens.Size.buttonSecondary
    val shape = PercentShape50

    Row(
        modifier = modifier
            .pressEffect(pressed, enabled)
            .alpha(if (enabled) 1f else 0.4f)
            .then(
                if (tinted) Modifier.background(Accent, shape)
                else Modifier.liquidGlass(shape, GlassTier.Compact, fill = controlGlassFill())
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .height(resolvedHeight)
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
 *
 * 规范：44dp 圆形触控目标（iOS 最小命中区）、半透明白 15% 磨砂底、按压缩放 0.96 + 透明 0.85。
 * 尺寸唯一来源 CangshuTokens.Size.iconButton，页面不得再自行 size()。
 * tintActive = 主操作态，保持实心主蓝（彩色只给主操作）。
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

    Box(
        modifier = modifier
            .size(CangshuTokens.Size.iconButton)
            .pressEffect(pressed)
            .then(
                if (tintActive) {
                    Modifier.background(Accent, CircleShape)
                } else {
                    // 必须用 RoundedCornerShape(percent=50) 而不是 CircleShape：
                    // liquidGlass 靠 `shape as? RoundedCornerShape` 判定能否走真实折射，
                    // CircleShape 实为 GenericShape，转换恒为 null → 静默退回静态磨砂材质。
                    Modifier.liquidGlass(
                        PercentShape50,
                        GlassTier.Compact,
                        fill = controlGlassFill()
                    )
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
            modifier = Modifier.size(22.dp),
            tint = if (tintActive) Color.White else textL1()
        )
    }
}

/**
 * 全局弹窗 —— 替代裸 ModalBottomSheet，12 个底部弹窗共用这一处，改这里就是全局生效。
 *
 * **不透光**：iOS 的 sheet 本身是「抬升层」，浅色纯白、深色卡片灰，不做半透明。
 * 这里原先走「容器透明 + 自己画磨砂」，换来两条真机反馈：
 * ① 弹窗关闭后残留一个同背景色的方形影子（半透明窗口 surface 没被清干净）；
 * ② 圆角外闪出未按形状裁的底色，看着像一个白色小三角卡在圆角上。
 * 交给 Material3 用不透明 containerColor + shape 画，这两条从源头上不成立，
 * 还省掉每次开弹窗一次 PixelCopy 截图和一张常驻 Bitmap。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CangshuSheet(
    onDismiss: () -> Unit,
    // skipPartiallyExpanded：默认会停在半展开高度，内容超过该高度时最后一行
    // 会被 Sheet 底缘裁掉（统计面板第 4 项「今天」实测被切）
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = LocalIsDark.current
    val focusManager = LocalFocusManager.current
    // 弹窗销毁时把焦点强制清掉：留着的话系统焦点高亮会在触发件上挂出一块
    // 半透明方形（真机反馈「橙色图标旁边留了个半透明方形高亮」）
    DisposableEffect(Unit) {
        onDispose { focusManager.clearFocus(force = true) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = CangshuTokens.Radius.sheet,
            topEnd = CangshuTokens.Radius.sheet
        ),
        containerColor = sheetSurface(),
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
    ) { content() }
}

/** 标准模拟器指纹：其软件渲染声称支持窗口模糊但实际不绘制 */
private val BLUR_NOOP_EMULATOR: Boolean =
    Build.HARDWARE.contains("ranchu") || Build.HARDWARE.contains("goldfish") ||
        Build.FINGERPRINT.startsWith("generic") || Build.MODEL.contains("Emulator")

/**
 * 真实背景模糊能否落地：需要 API 31+ 的 RenderEffect，且不是软件渲染模拟器。
 * 模拟器谎报支持（isCrossWindowBlurEnabled 返回 true 但合成器不画，haze 的
 * RenderEffect 同样不生效），此时玻璃层改走 staticFrostedGlass 静态磨砂降级。
 *
 * 必须声明在 BLUR_NOOP_EMULATOR 之后：顶层属性按文件顺序初始化，反过来会读到 false。
 */
private val BLUR_CAPABLE: Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !BLUR_NOOP_EMULATOR

/**
 * 全局实时背景折射开关。真机三轮反馈 ——「圆角外的白色小三角」「弹窗关闭后的方形残影」
 * 「橙色图标旁的半透明方形高亮」—— 全长在实时采样层上：haze 必须把背景捕成纹理，
 * 旧帧会留在纹理里，而纹理一旦比内容活得久，就会在圆角外、在弹窗关闭后露出一块方的高亮。
 *
 * 关掉后全 App 一律走 staticFrostedGlass：与模拟器截图所见完全一致（模拟器本来就画不出
 * 模糊，之前所有截图核对的都是这条路径），并且省掉滚动时每帧的整屏重捕。
 * 想要回真玻璃，把这一行改成 true 即可，其余代码不用动。
 */
private const val LIVE_GLASS_ENABLED = false
