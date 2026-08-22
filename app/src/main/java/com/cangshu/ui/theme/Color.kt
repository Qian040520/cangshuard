package com.cangshu.ui.theme

import androidx.compose.ui.graphics.Color

// ============ 蓝白主题设计系统：柔和低饱和蓝 + 浅灰白底 ============

// ---- 品牌主色（柔和低饱和蓝）----
val BrandBlue = Color(0xFF3B82F6)           // 主色：柔和蓝（tab选中/底部导航激活/开关/悬浮按钮）
val BrandBlueDark = Color(0xFF2563EB)       // 高亮数字 / 强调
val BrandBlueLight = Color(0xFFE8F1FD)      // 淡蓝容器底
val BrandBlueDeep = Color(0xFF1E4FD8)       // 蓝底深字

// ---- 中性墨色（大标题#111 正文#222 辅助#888）----
val InkBlack = Color(0xFF111111)            // 大标题 / 深文字
val InkBody = Color(0xFF222222)             // 正文
val InkSecondary = Color(0xFF888888)        // 辅助次要文字
val InkOutline = Color(0xFFE5E5E5)          // 浅灰描边
val InkOutlineVariant = Color(0xFFEDEDED)   // 更浅描边/分割线
val InkCardBorder = Color(0xFFF0F0F0)       // 卡片细边框

// ---- 背景（浅灰白 + 顶部淡蓝渐变）----
val LightBackground = Color(0xFFF7F9FC)     // 页面底色
val LightBackgroundTop = Color(0xFFEFF5FE)  // 渐变顶：淡蓝
val LightBackgroundBottom = Color(0xFFF7F9FC) // 渐变底
val LightSurface = Color(0xFFFFFFFF)         // 纯白卡片
val LightOnSurface = Color(0xFF111111)       // 深色文字
val LightOnSurfaceVariant = Color(0xFF888888) // 浅灰辅助
val LightOutline = Color(0xFFE5E5E5)         // 浅灰描边
val ErrorRed = Color(0xFFD04545)

// ---- 卡片材质（95% 白 + 浅灰细边，轻量简约）----
val GlassWhite = Color(0xFFFFFFFF)
val GlassWhiteAlpha70 = Color(0xF2FFFFFF)
val GlassWhiteAlpha50 = Color(0xE6FFFFFF)
val GlassWhiteAlpha30 = Color(0xCCFFFFFF)
val GlassBorder = Color(0xFFF0F0F0)
val GlassBorderStrong = Color(0xFFE5E5E5)

// ---- 深色模式 ----
val DarkBackground = Color(0xFF111318)
val DarkBackgroundTop = Color(0xFF161A22)
val DarkBackgroundBottom = Color(0xFF0E1014)
val DarkSurface = Color(0xFF1A1E26)
val DarkOnSurface = Color(0xFFF2F4F8)
val DarkOnSurfaceVariant = Color(0xFF9AA3B2)
val DarkOutline = Color(0xFF2A2F3A)
val DarkPrimaryContainer = Color(0xFF1B2A4A)
val GlassDarkAlpha40 = Color(0xE61A1E26)
val GlassDarkBorder = Color(0xFF2A2F3A)

// ---- 状态小圆点 ----
val StatusInService = Color(0xFF3B82F6)     // 服役中：蓝点
val StatusRetired = Color(0xFFB8C0C8)       // 已退役：灰点
val StatusSold = Color(0xFFFF5B4D)          // 已卖出：红点

// ---- 兼容旧引用名（内部已不再使用，防止遗漏编译错）----
val NavyPrimary = BrandBlue
val NavyLight = BrandBlueDark
val SkyBlue = BrandBlue
val SkyBlueLight = BrandBlueLight
val NavyPrimaryContainer = BrandBlueLight
val NavyOnPrimary = Color.White
val BrandGreen = BrandBlue
val BrandGreenDark = BrandBlueDark
val BrandGreenLight = BrandBlueLight
val BrandGreenDeep = BrandBlueDeep
val GlassNavyAlpha60 = Color(0xF2FFFFFF)
val GlassNavyAlpha40 = Color(0xE6FFFFFF)
