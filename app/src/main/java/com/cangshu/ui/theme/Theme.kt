package com.cangshu.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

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

    // 背景：纯白（苹果风格）
    background = SystemBackground,
    onBackground = LabelPrimary,

    // 表面：纯白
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
    primary = Color(0xFF0A84FF),       // iOS 深色蓝
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1C2A4A),
    onPrimaryContainer = Color(0xFF94B8FF),

    secondary = Color(0xFF0A84FF),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1C2A4A),
    onSecondaryContainer = Color(0xFF94B8FF),

    tertiary = Color(0xFF0A84FF),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF1C2A4A),
    onTertiaryContainer = Color(0xFF94B8FF),

    // 背景：iOS 深色
    background = DarkSystemBackground,
    onBackground = DarkLabelPrimary,

    // 表面
    surface = DarkSystemBackground,
    onSurface = DarkLabelPrimary,
    surfaceVariant = DarkSecondarySystemBackground,
    onSurfaceVariant = DarkLabelSecondary,

    // 描边
    outline = DarkSeparator,
    outlineVariant = DarkSeparatorOpaque,

    // 错误
    error = Color(0xFFFF453A),
    onError = Color.Black,
    errorContainer = Color(0xFF3A1A18),
    onErrorContainer = Color(0xFFFFB4AB),

    surfaceTint = Color(0xFF0A84FF),
    inverseSurface = DarkLabelPrimary,
    inverseOnSurface = DarkSystemBackground,
    inversePrimary = Color(0xFF0A84FF),
    scrim = Color.Black
)

@Composable
fun CangshuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalIsDark provides darkTheme,
        LocalEmphasis provides if (darkTheme) Color(0xFF0A84FF) else Accent
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            content = content
        )
    }
}

/**
 * 页面背景：纯白（苹果风格）
 * 取代原渐变背景 — 苹果极简不使用装饰性渐变
 */
@Composable
fun GradientBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val bgColor = if (isDark) DarkSystemBackground else SystemBackground
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        content()
    }
}

/**
 * FilterChip 样式 — 苹果极简风格
 * - 未选中：灰白底 + 无边框
 * - 选中：强调色底 + 白字
 * - 圆角：胶囊形
 */
@Composable
fun cangshuFilterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = SecondarySystemBackground,
    labelColor = LabelPrimary,
    iconColor = LabelSecondary,
    selectedContainerColor = Accent,
    selectedLabelColor = Color.White,
    selectedLeadingIconColor = Color.White,
    selectedTrailingIconColor = Color.White
)

/**
 * 输入框样式 — 苹果极简风格
 * - 填充式（非描边式），更接近 iOS TextField
 * - 聚焦时无硬边框，靠底部细线指示
 */
@Composable
fun cangshuTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Accent,
    unfocusedBorderColor = Color.Transparent,
    focusedContainerColor = SecondarySystemBackground,
    unfocusedContainerColor = SecondarySystemBackground,
    cursorColor = Accent,
    focusedLabelColor = LabelSecondary,
    unfocusedLabelColor = LabelTertiary,
    focusedTextColor = LabelPrimary,
    unfocusedTextColor = LabelPrimary,
    focusedPlaceholderColor = LabelTertiary,
    unfocusedPlaceholderColor = LabelTertiary
)
