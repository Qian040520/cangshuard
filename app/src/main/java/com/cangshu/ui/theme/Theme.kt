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
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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

// ===== 全局圆角阶（缺陷8：统一圆角规范，M3 组件不再回落 4dp 近直角默认值）=====
// extraSmall = 输入框 / 小控件；extraLarge = Sheet / 弹窗
private val CangshuShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
                    coil3.compose.AsyncImage(
                        model = wallpaper,
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        // 毛玻璃感（QQ 音乐式）：blur 需要 API 31+，低版本自动退化为原图不崩溃。
                        // scale(1.15) overscan：blur 在图层边缘会向内采样透明区造成脏边/块状伪影，
                        // 放大后把边缘衰减区推出可视范围（壁纸本就是 Crop 裁切，轻微放大无损观感）
                        modifier = Modifier
                            .matchParentSize()
                            .blur(background.blurDp.dp)
                            .scale(1.15f)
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
 * 输入框样式 — 苹果极简风格
 * - 填充式（非描边式），更接近 iOS TextField
 * - 聚焦时无硬边框，靠底部细线指示
 */
@Composable
fun cangshuTextFieldColors(): TextFieldColors {
    val isDark = LocalIsDark.current
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Accent,
        unfocusedBorderColor = Color.Transparent,
        // 浅色容器必须区别于页面灰底（SecondarySystemBackground 与 PageBackground 同值会导致输入框"隐形"）
        focusedContainerColor = if (isDark) DarkSecondarySystemBackground else SystemBackground,
        unfocusedContainerColor = if (isDark) DarkSecondarySystemBackground else SystemBackground,
        cursorColor = Accent,
        focusedLabelColor = textL2(),
        unfocusedLabelColor = textL3(),
        focusedTextColor = textL1(),
        unfocusedTextColor = textL1(),
        focusedPlaceholderColor = textL3(),
        unfocusedPlaceholderColor = textL3()
    )
}
