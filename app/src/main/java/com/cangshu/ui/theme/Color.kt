package com.cangshu.ui.theme

import androidx.compose.ui.graphics.Color

// ============ 蓝白液态玻璃设计系统 ============

// ---- 主色阶（蓝白相间）----
val NavyPrimary = Color(0xFF1A3A5C)          // 主色：深海军蓝
val NavyLight = Color(0xFF3A6BA5)           // 中蓝
val SkyBlue = Color(0xFF6BA8E5)             // 天蓝（辅）
val SkyBlueLight = Color(0xFFB8D8F5)        // 浅天蓝
val NavyPrimaryContainer = Color(0xFFDCE6F0) // 浅蓝底
val NavyOnPrimary = Color(0xFFFFFFFF)        // 白

// ---- 玻璃材质色 ----
val GlassWhite = Color(0xFFFFFFFF)          // 玻璃基底白
val GlassWhiteAlpha70 = Color(0xB3FFFFFF)   // 70% 白（主玻璃卡）
val GlassWhiteAlpha50 = Color(0x80FFFFFF)   // 50% 白（次级玻璃）
val GlassWhiteAlpha30 = Color(0x4DFFFFFF)   // 30% 白（轻玻璃）
val GlassBorder = Color(0x66FFFFFF)         // 玻璃边框（40% 白）
val GlassBorderStrong = Color(0x99FFFFFF)   // 强边框（60% 白）

// ---- 海军蓝玻璃（深色卡用）----
val GlassNavyAlpha60 = Color(0x991A3A5C)    // 60% 海军蓝
val GlassNavyAlpha40 = Color(0x661A3A5C)    // 40% 海军蓝

// ---- 背景层（浅蓝白渐变底，让玻璃可见）----
val LightBackground = Color(0xFFEFF4FA)     // 极浅蓝白
val LightBackgroundTop = Color(0xFFE8F0F8)  // 渐变顶
val LightBackgroundBottom = Color(0xFFF5F8FC) // 渐变底
val LightSurface = Color(0xFFFFFFFF)         // 纯白表面
val LightOnSurface = Color(0xFF1C2A3A)       // 深蓝黑（比纯黑更柔和）
val LightOnSurfaceVariant = Color(0xFF5A6B7D) // 蓝灰辅助文字
val LightOutline = Color(0xFFD8E0EA)         // 浅蓝灰描边
val ErrorRed = Color(0xFFD04545)

// ---- 暗黑模式 ----
val DarkBackground = Color(0xFF0B1220)
val DarkBackgroundTop = Color(0xFF0E1626)
val DarkBackgroundBottom = Color(0xFF08101C)
val DarkSurface = Color(0xFF141C2B)
val DarkOnSurface = Color(0xFFE8EDF5)
val DarkOnSurfaceVariant = Color(0xFF9AAABF)
val DarkOutline = Color(0xFF243245)
val DarkPrimaryContainer = Color(0xFF1E3050)
val GlassDarkAlpha40 = Color(0x66141C2B)    // 暗玻璃
val GlassDarkBorder = Color(0x4DFFFFFF)     // 暗模式玻璃边框

// ---- 状态标签色（柔和化）----
val StatusInService = Color(0xFF3A8C5F)
val StatusRetired = Color(0xFF8A95A3)
val StatusSold = Color(0xFFD04545)
