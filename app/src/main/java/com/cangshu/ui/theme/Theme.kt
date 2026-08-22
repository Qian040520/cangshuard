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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * 全局暗色状态：由 CangshuTheme(darkTheme) 提供，
 * 各组件（背景渐变、玻璃卡等）统一从这里读取，跟随全局主题而非系统设置。
 */
val LocalIsDark = staticCompositionLocalOf { false }

/**
 * 高亮数字语义色（浅色 #2563EB 深蓝 / 暗色 #6FA8F9 亮蓝），暗色下自动提亮
 */
val LocalEmphasis = staticCompositionLocalOf { BrandBlueDark }

/**
 * 蓝白主题：柔和低饱和蓝主色 + 浅灰白底
 */
private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueLight,
    onPrimaryContainer = BrandBlueDeep,
    secondary = InkBlack,
    onSecondary = Color.White,
    secondaryContainer = BrandBlueLight,
    onSecondaryContainer = InkBlack,
    tertiary = BrandBlue,
    background = LightBackground,
    onBackground = InkBlack,
    surface = LightSurface,
    onSurface = InkBlack,
    surfaceVariant = Color(0xFFF2F5F9),
    onSurfaceVariant = InkSecondary,
    outline = InkOutline,
    outlineVariant = InkOutlineVariant,
    error = ErrorRed,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF6FA8F9),
    onPrimary = InkBlack,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFC9DCFC),
    secondary = Color(0xFFF2F4F8),
    onSecondary = InkBlack,
    secondaryContainer = Color(0xFF1B2A4A),
    onSecondaryContainer = Color(0xFFC9DCFC),
    tertiary = Color(0xFF6FA8F9),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = Color(0xFF20242E),
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = Color(0xFFE57368),
    onError = Color.Black
)

@Composable
fun CangshuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalIsDark provides darkTheme,
        LocalEmphasis provides if (darkTheme) Color(0xFF6FA8F9) else BrandBlueDark
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            content = content
        )
    }
}

/**
 * 浅灰白背景 + 顶部淡蓝渐变（蓝白主题，让白色卡片自然分层）；
 * 暗色模式自动切换为深色渐变（跟随全局主题）
 */
@Composable
fun GradientBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDark.current
    val brush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(DarkBackgroundTop, DarkBackgroundBottom)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(LightBackgroundTop, LightBackgroundBottom)
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(brush)
    ) {
        content()
    }
}

/**
 * 共享 Tab/标签样式（蓝白主题）：选中蓝底白字，未选中 surface 底描边黑字；暗色自动适配
 */
@Composable
fun cangshuFilterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurface,
    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary
)

/**
 * 共享输入框样式（蓝白主题）：surface 底 + 浅灰细边框 + 蓝光标，聚焦蓝边；暗色自动适配
 */
@Composable
fun cangshuTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
)
