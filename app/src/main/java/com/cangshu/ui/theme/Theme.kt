package com.cangshu.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Shapes
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import com.cangshu.ui.components.LocalLiquidGlassState
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * 全局暗色状态：由 CangshuTheme(darkTheme) 提供
 */
val LocalIsDark = staticCompositionLocalOf { false }

/**
 * 高亮数字语义色（浅色 Accent / 深色 Accent）
 */
val LocalEmphasis = staticCompositionLocalOf { Accent }

// ===== 浅色主题：苹果极简 =====
private val LightColorScheme = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = AccentSoft,
    onPrimaryContainer = AccentPressed,

    // 次级：不使用额外色，统一为强调色
    secondary = Accent,
    onSecondary = Color.White,
    secondaryContainer = AccentSoft,
    onSecondaryContainer = AccentPressed,

    tertiary = Accent,
    onTertiary = Color.White,
    tertiaryContainer = AccentSoft,
    onTertiaryContainer = AccentPressed,

    // 背景：iOS 分组灰（白卡片浮起）
    background = PageBackground,
    onBackground = LabelPrimary,

    // 表面：纯白卡片
    surface = SystemBackground,
    onSurface = LabelPrimary,
    surfaceVariant = SecondarySystemBackground,
    onSurfaceVariant = LabelSecondary,

    // 描边：极细发丝线
    outline = Separator,
    outlineVariant = SeparatorOpaque,

    // 错误
    error = SystemRed,
    onError = Color.White,
    errorContainer = Color(0xFFFFE5E3),
    onErrorContainer = Color(0xFFC0392B),

    // 表面色调
    surfaceTint = Accent,
    inverseSurface = LabelPrimary,
    inverseOnSurface = SystemBackground,
    inversePrimary = Color.White,
    scrim = Color.Black
)

// ===== 深色主题：iOS 深色系统风格 =====
private val DarkColorScheme = darkColorScheme(
    primary = Blue500,       // iOS 深色蓝
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1C2A4A),
    onPrimaryContainer = Color(0xFF94B8FF),

    secondary = Blue500,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1C2A4A),
    onSecondaryContainer = Color(0xFF94B8FF),

    tertiary = Blue500,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF1C2A4A),
    onTertiaryContainer = Color(0xFF94B8FF),

    // 背景：iOS 深色
    background = DarkSystemBackground,
    onBackground = DarkLabelPrimary,

    // 表面：iOS 深色卡片灰（弹窗 / Surface 组件统一值）
    surface = DarkSecondarySystemBackground,
    onSurface = DarkLabelPrimary,
    surfaceVariant = DarkTertiarySystemBackground,
    onSurfaceVariant = DarkLabelSecondary,

    // 描边
    outline = DarkSeparator,
    outlineVariant = DarkSeparatorOpaque,

    // 错误
    error = Color(0xFFFF453A),
    onError = Color.Black,
    errorContainer = Color(0xFF3A1A18),
    onErrorContainer = Color(0xFFFFB4AB),

    surfaceTint = Blue500,
    inverseSurface = DarkLabelPrimary,
    inverseOnSurface = DarkSystemBackground,
    inversePrimary = Blue500,
    scrim = Color.Black
)

// ===== 全局圆角阶（与 CangshuTokens.Radius 同一标尺，M3 组件不再回落 4dp 近直角默认值）=====
// extraSmall/small = 输入框、小控件；medium = 列表卡片；large = 统计横幅；extraLarge = Sheet/弹窗
private val CangshuShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun CangshuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalIsDark provides darkTheme,
        LocalEmphasis provides if (darkTheme) Blue500 else Accent
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            shapes = CangshuShapes,
            content = content
        )
    }
}

// ===== 语义色取值（深浅双模式，全页面复用）=====

/** 支出金额 / 支出条形（浅 #FF3B30 / 深 #FF453A） */
@Composable
fun expenseColor(): Color = if (LocalIsDark.current) ExpenseRedDark else SystemRed

/** 收入金额 / 收入条形（浅 #34C759 / 深 #30D158） */
@Composable
fun incomeColor(): Color = if (LocalIsDark.current) IncomeGreenDark else SystemGreen

/** 进度条 / 条形图底轨 / 占位条（浅 #E8E8ED / 深 #38383A） */
@Composable
fun trackColor(): Color = if (LocalIsDark.current) TrackDark else TrackLight

/** 一级文字 L1（浅 #1D1D1F / 深纯白） */
@Composable
fun textL1(): Color = if (LocalIsDark.current) DarkLabelPrimary else LabelPrimary

/** 二级文字 L2（浅 #86868B / 深 #98989D） */
@Composable
fun textL2(): Color = if (LocalIsDark.current) DarkLabelSecondary else LabelSecondary

/** 三级提示文字 L3（浅 #C7C7CC / 深 #636366） */
@Composable
fun textL3(): Color = if (LocalIsDark.current) DarkLabelTertiary else LabelTertiary

/** 页面背景（浅 #F2F2F7 / 深 #1C1C1E） */
@Composable
fun pageBg(): Color = if (LocalIsDark.current) DarkSystemBackground else PageBackground

/** 卡片表面（浅 #FFFFFF / 深 #2C2C2E） */
@Composable
fun cardBg(): Color = if (LocalIsDark.current) DarkSecondarySystemBackground else SystemBackground

/** 发丝线描边（浅 #EDEDED / 深 #38383A） */
@Composable
fun hairline(): Color = if (LocalIsDark.current) DarkBorderHairline else BorderHairline

/** 控件实心填充 — systemFill，页内控件（按钮/图标圆/搜索框/Chip）统一实心材质 */
@Composable
fun systemFill(): Color = if (LocalIsDark.current) SystemFillDark else SystemFillLight

// ===== iOS 磨砂材质取值（深浅双值，全 App 统一入口）=====
// 页面禁止自行硬编码半透明白；所有玻璃层的 alpha 都必须从这里取，
// 否则改一处规范要翻几十个文件。配套 liquidGlass 使用。

/** 卡片磨砂填充（深 白 12% / 浅 白 72%） */
@Composable
fun cardGlassFill(): Color = if (LocalIsDark.current) CardGlassFillDark else CardGlassFillLight

/** 底部导航栏磨砂填充（深 白 8% / 浅 白 68%，比卡片更透一档） */
@Composable
fun barGlassFill(): Color = if (LocalIsDark.current) BarGlassFillDark else BarGlassFillLight

/** Tab 选中胶囊填充 */
@Composable
fun tabSelectedFill(): Color =
    if (LocalIsDark.current) TabSelectedFillDark else TabSelectedFillLight

/** 次按钮 / 图标圆磨砂填充（深 白 15% / 浅 白 80%） */
@Composable
fun controlGlassFill(): Color =
    if (LocalIsDark.current) ControlGlassFillDark else ControlGlassFillLight

/** 分段控件轨道填充 */
@Composable
fun segmentTrackFill(): Color =
    if (LocalIsDark.current) SegmentTrackFillDark else SegmentTrackFillLight

/** 分段控件选中滑块填充 */
@Composable
fun segmentThumbFill(): Color =
    if (LocalIsDark.current) SegmentThumbFillDark else SegmentThumbFillLight

/** 玻璃分割线（深 白 8% / 浅 黑 8%） */
@Composable
fun glassSeparator(): Color =
    if (LocalIsDark.current) GlassSeparatorDark else GlassSeparatorLight

/**
 * 弹窗表面：iOS 的 sheet 是不透光的抬升层（浅色纯白 / 深色卡片灰 #2C2C2E）。
 * 刻意不给半透明 —— 透明弹窗会让窗口 surface 每帧留内容，关闭后出现方形残影，
 * 圆角外也会闪出未按形状裁的底色（见 CangshuSheet）。
 */
@Composable
fun sheetSurface(): Color =
    if (LocalIsDark.current) DarkSecondarySystemBackground else Color.White

/** 玻璃描边（1dp 亮边，托出磨砂轮廓） */
@Composable
fun glassEdge(): Color = if (LocalIsDark.current) GlassEdgeDark else GlassEdgeLight

/**
 * 页面背景容器
 * 三种背景（BackgroundPrefs 配置，全局生效）：默认主题底色 / 纯色预设 / 相册图片（模糊+压暗可调）。
 * 背景始终是 Haze 的 zIndex 0 source——自定义背景后底栏/Sheet 的玻璃折射有了真实内容。
 */
@OptIn(ExperimentalHazeApi::class)
@Composable
fun GradientBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val bgColor = if (isDark) DarkSystemBackground else PageBackground
    val hazeState = rememberHazeState()
    val background = BackgroundState.config
    val wallpaper = background.effectiveImagePath()
    val blurPx = with(LocalDensity.current) { background.blurDp.dp.toPx() }
    val presetColor = BackgroundPrefs.PRESET_COLORS
        .getOrElse(background.colorIndex) { BackgroundPrefs.PRESET_COLORS.first() }

    Box(modifier = modifier.fillMaxSize()) {
        // 背景必须作为 source 的兄弟层，而不是把 content 包进 source；
        // 否则页面内 Glass 会尝试绘制祖先 source，形成反馈回路。
        Box(
            modifier = Modifier
                .matchParentSize()
                .hazeSource(hazeState, zIndex = 0f)
        ) {
            // 底色打底：图片异步加载完成前的兜底，也是默认背景本体
            Box(Modifier.matchParentSize().background(bgColor))
            when (background.type) {
                BackgroundType.COLOR ->
                    Box(Modifier.matchParentSize().background(presetColor))
                BackgroundType.IMAGE -> if (wallpaper != null) {
                    // 壁纸糊味改成「解码期降采样 + 放大」：原来每帧对全屏图层跑一次
                    // RenderEffect 模糊，是实机掉帧的主因之一。降采样后再双线性放大
                    // 得到的等效模糊，在压暗纱罩与卡片之下和高斯几乎分不出来，运行时零成本。
                    AsyncImage(
                        model = wallpaperRequest(wallpaper, blurPx),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        // 轻微 overscan：放大后边缘的钳影推出可视范围（壁纸本就 Crop 裁切）
                        modifier = Modifier
                            .matchParentSize()
                            .scale(1.06f)
                    )
                }
                BackgroundType.DEFAULT -> Unit
            }
            // 压暗纱罩：主题底色半透明覆盖，保证卡片与文字可读、深浅主题观感一致
            if (background.type != BackgroundType.DEFAULT) {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(bgColor.copy(alpha = background.dim))
                )
            }
        }
        CompositionLocalProvider(LocalLiquidGlassState provides hazeState) {
            content()
        }
    }
}

/**
 * 壁纸请求：把「模糊」从每帧渲染挪到解码期。
 *
 * 目标 σ(px) ≈ 0.577 × 模糊半径(px)（RenderEffect 半径→σ 的实测换算），
 * 而缩小 k 倍再双线性放大的等效 σ ≈ 0.6k，反解 k 后按 1080px 参考宽换算解码边长；
 * Coil 实际按 2 的幂降采样，所以这里只求量级正确、不做逐像素对齐。
 * blurDp <= 1 时直接返回原图路径，保持清晰。
 */
@Composable
private fun wallpaperRequest(source: String, blurPx: Float): Any {
    val context = LocalContext.current
    return remember(source, blurPx) {
        if (blurPx <= 1f) {
            source
        } else {
            val sample = (blurPx * 0.577f / 0.6f).coerceAtLeast(1f)
            val side = (1080f / sample).toInt().coerceIn(16, 1080)
            ImageRequest.Builder(context)
                .data(source)
                .size(side, side)
                .precision(Precision.INEXACT)
                .build()
        }
    }
}

/**
 * FilterChip 样式 — 苹果极简风格
 * - 未选中：灰白底 + 无边框
 * - 选中：强调色底 + 白字
 * - 圆角：胶囊形
 */
@Composable
fun cangshuFilterChipColors(): SelectableChipColors {
    val isDark = LocalIsDark.current
    return FilterChipDefaults.filterChipColors(
        // 暗色下用深灰轨底 + 白字，避免浅灰胶囊在黑底上糊成一片
        containerColor = if (isDark) trackColor() else SecondarySystemBackground,
        labelColor = textL1(),
        iconColor = textL2(),
        selectedContainerColor = Accent,
        selectedLabelColor = Color.White,
        selectedLeadingIconColor = Color.White,
        selectedTrailingIconColor = Color.White
    )
}

/**
 * 输入框样式 — iOS 规范：磨砂填充 + 圆角 12dp + 无描边
 *
 * 聚焦时不画硬边框（iOS 输入框没有 ring），靠光标色与填充表达激活态。
 *
 * 这里用半透明填充而不是 liquidGlass：M3 的 OutlinedTextField 自绘容器、拿不到
 * Haze source，要真玻璃得给每个调用点的 modifier 挂 liquidGlass 并把容器设成透明；
 * 表单里十几处输入框，统一取容器色这一档更稳。圆角走 MaterialTheme.shapes.extraSmall。
 */
@Composable
fun cangshuTextFieldColors(): TextFieldColors {
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color.Transparent,
        unfocusedBorderColor = Color.Transparent,
        // 控件档磨砂：深白 15% / 浅白 80%（浅色页底近白，靠不透明度成「面」）
        focusedContainerColor = controlGlassFill(),
        unfocusedContainerColor = controlGlassFill(),
        cursorColor = Accent,
        focusedLabelColor = textL2(),
        unfocusedLabelColor = textL3(),
        focusedTextColor = textL1(),
        unfocusedTextColor = textL1(),
        focusedPlaceholderColor = textL3(),
        unfocusedPlaceholderColor = textL3(),
        // 错误态：只染描边与文案，容器保持磨砂，避免深色下变成刺眼实红
        errorBorderColor = SystemRed,
        errorLabelColor = SystemRed,
        errorTextColor = textL1(),
        errorCursorColor = SystemRed
    )
}
