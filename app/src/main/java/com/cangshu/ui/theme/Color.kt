package com.cangshu.ui.theme

import androidx.compose.ui.graphics.Color

// ============ 苹果极简设计系统：中性层次 + 精炼强调色 ============
//
// 设计哲学：
// - 用排版和间距创造层级，而非色彩
// - 强调色只用于关键交互点，绝不滥用
// - 背景纯白，分割靠极细描边和留白
// - 深色模式遵循 iOS 15+ 系统色规范

// ---- 品牌蓝阶（BlueScale · 全 App 唯一蓝色来源）----
// 页面间禁止再出现独立定义的蓝色；图表序列、容器、按压态一律取自蓝阶
val Blue50 = Color(0xFFE8F0FF)    // B50 淡蓝容器
val Blue100 = Color(0xFFD2E3FF)   // B100
val Blue200 = Color(0xFFA8C8FF)   // B200
val Blue300 = Color(0xFF7EADFF)   // B300
val Blue400 = Color(0xFF5492FF)   // B400 辅助亮蓝（深色高亮数字）
val Blue500 = Color(0xFF0A84FF)   // B500 深色模式主蓝
val Blue600 = Color(0xFF007AFF)   // B600 浅色模式主蓝
val Blue700 = Color(0xFF0051D5)   // B700 按压态

// 强调色（仅用于：主按钮、选中态、链接、关键数字高亮）
val Accent = Blue600
val AccentPressed = Blue700
val AccentSoft = Blue50

// ---- 中性墨色层级（苹果语义色）----
// 层级靠透明度和灰度区分，而非不同色相
val LabelPrimary = Color(0xFF1D1D1F)     // 主要文字（深灰黑，非纯黑）
val LabelSecondary = Color(0xFF8E8E93)   // 次要文字（iOS secondaryLabel，深浅共用）
val LabelTertiary = Color(0xFFC7C7CC)    // 三级文字/占位符
val LabelQuaternary = Color(0xFFE8E8ED)  // 四级（最浅）

// ---- 分隔线 & 描边 ----
// 统一为极细发丝线，存在感极低
val Separator = Color(0xFFE5E5EA)        // 主分隔线
val SeparatorOpaque = Color(0xFFF2F2F7)  // 不透明分隔线（列表背景）
val BorderHairline = Color(0xFFEDEDED)   // 卡片细边（极浅，几乎不可见）

// ---- 背景层级（苹果分组样式：浅色页面灰 + 白卡片，深色页面黑 + 灰卡片）----
val PageBackground = Color(0xFFF2F2F7)          // 页面背景（iOS 分组灰，白卡片浮起）
val SystemBackground = Color(0xFFFFFFFF)        // 卡片表面（纯白）
val SecondarySystemBackground = Color(0xFFF2F2F7) // 二级背景（分组卡片底 / 输入框底）
val TertiarySystemBackground = Color(0xFFFFFFFF)  // 三级背景

// ---- 填充色（苹果 Fill 语义色）----
val FillPrimary = Color(0x14000000)       // 一级填充（透明度 7.8%）
val FillSecondary = Color(0x0A000000)     // 二级填充（4.7%）
val FillTertiary = Color(0x05000000)      // 三级填充（2%）

// ---- 深色模式：iOS 深色系统色 ----
// 文字三层级：L1 纯白 / L2 浅灰 / L3 淡灰，增强阅读层次
val DarkLabelPrimary = Color(0xFFFFFFFF)
val DarkLabelSecondary = Color(0xFF8E8E93)
val DarkLabelTertiary = Color(0xFF636366)
val DarkLabelQuaternary = Color(0xFF3A3A3C)

val DarkSeparator = Color(0xFF38383A)
val DarkSeparatorOpaque = Color(0xFF2C2C2E)
val DarkBorderHairline = Color(0xFF38383A)

val DarkSystemBackground = Color(0xFF1C1C1E)     // 页面背景
val DarkSecondarySystemBackground = Color(0xFF2C2C2E) // 卡片表面
val DarkTertiarySystemBackground = Color(0xFF3A3A3C)  // 三级

val DarkFillPrimary = Color(0x1FFFFFFF)
val DarkFillSecondary = Color(0x14FFFFFF)
val DarkFillTertiary = Color(0x0AFFFFFF)

// ---- 功能色（苹果语义色）----
val SystemRed = Color(0xFFFF3B30)
val SystemGreen = Color(0xFF34C759)
val SystemOrange = Color(0xFFFF9500)
val SystemYellow = Color(0xFFFFCC00)
val SystemPurple = Color(0xFFAF52DE)
val SystemPink = Color(0xFFFF2D55)
val SystemTeal = Color(0xFF30B0C7)
val SystemIndigo = Color(0xFF5856D6)

// ---- 收支语义色（金额 / 图表条形，深浅双值）----
val ExpenseRedDark = Color(0xFFFF453A)   // 支出（深色）
val IncomeGreenDark = Color(0xFF30D158)  // 收入（深色）

// ---- 轨道色（进度条 / 条形图底轨 / 占位条）----
val TrackLight = Color(0xFFE8E8ED)
val TrackDark = Color(0xFF38383A)

// ---- 控件实心填充（Apple systemFill：按钮 / 图标圆 / 搜索框 / Chip 未选中态）----
val SystemFillLight = Color(0xFF787880).copy(alpha = 0.20f)
val SystemFillDark = Color(0xFF787880).copy(alpha = 0.36f)

// ---- 状态小圆点（沿用系统语义色）----
val StatusInService = Accent              // 服役中：强调色
val StatusRetired = LabelTertiary         // 已退役：三级灰
val StatusSold = SystemRed                // 已卖出：系统红

// ---- 兼容旧引用名（平滑过渡用）----
@Deprecated("Use Accent instead", ReplaceWith("Accent"))
val BrandGreenDeep = AccentPressed
@Deprecated("Use Accent instead", ReplaceWith("Accent"))
val BrandBlue = Accent
@Deprecated("Use Accent instead", ReplaceWith("Accent"))
val BrandBlueDark = Accent
@Deprecated("Use AccentSoft instead", ReplaceWith("AccentSoft"))
val BrandBlueLight = AccentSoft
@Deprecated("Use AccentPressed instead", ReplaceWith("AccentPressed"))
val BrandBlueDeep = AccentPressed

@Deprecated("Use LabelPrimary instead", ReplaceWith("LabelPrimary"))
val InkBlack = LabelPrimary
@Deprecated("Use LabelPrimary instead", ReplaceWith("LabelPrimary"))
val InkBody = LabelPrimary
@Deprecated("Use LabelSecondary instead", ReplaceWith("LabelSecondary"))
val InkSecondary = LabelSecondary
@Deprecated("Use Separator instead", ReplaceWith("Separator"))
val InkOutline = Separator
@Deprecated("Use SeparatorOpaque instead", ReplaceWith("SeparatorOpaque"))
val InkOutlineVariant = SeparatorOpaque
@Deprecated("Use BorderHairline instead", ReplaceWith("BorderHairline"))
val InkCardBorder = BorderHairline

@Deprecated("Use PageBackground instead", ReplaceWith("PageBackground"))
val LightBackground = PageBackground
@Deprecated("Use PageBackground instead", ReplaceWith("PageBackground"))
val LightBackgroundTop = PageBackground
@Deprecated("Use PageBackground instead", ReplaceWith("PageBackground"))
val LightBackgroundBottom = PageBackground
@Deprecated("Use SystemBackground instead", ReplaceWith("SystemBackground"))
val LightSurface = SystemBackground
@Deprecated("Use LabelPrimary instead", ReplaceWith("LabelPrimary"))
val LightOnSurface = LabelPrimary
@Deprecated("Use LabelSecondary instead", ReplaceWith("LabelSecondary"))
val LightOnSurfaceVariant = LabelSecondary
@Deprecated("Use Separator instead", ReplaceWith("Separator"))
val LightOutline = Separator
@Deprecated("Use SystemRed instead", ReplaceWith("SystemRed"))
val ErrorRed = SystemRed

// 玻璃态系列（苹果风格不使用玻璃态，统一为纯白 + 极细边）
@Deprecated("Apple style uses pure white cards, not glass effect")
val GlassWhite = Color(0xFFFFFFFF)
@Deprecated("Apple style uses pure white cards, not glass effect")
val GlassWhiteAlpha70 = Color(0xFFFFFFFF)
@Deprecated("Apple style uses pure white cards, not glass effect")
val GlassWhiteAlpha50 = Color(0xFFFFFFFF)
@Deprecated("Apple style uses pure white cards, not glass effect")
val GlassWhiteAlpha30 = Color(0xFFFFFFFF)
@Deprecated("Use BorderHairline instead", ReplaceWith("BorderHairline"))
val GlassBorder = BorderHairline
@Deprecated("Use Separator instead", ReplaceWith("Separator"))
val GlassBorderStrong = Separator

// 深色模式兼容
@Deprecated("Use DarkSecondarySystemBackground instead", ReplaceWith("DarkSecondarySystemBackground"))
val GlassDarkAlpha40 = DarkSecondarySystemBackground
@Deprecated("Use DarkBorderHairline instead", ReplaceWith("DarkBorderHairline"))
val GlassDarkBorder = DarkBorderHairline

// 深色旧引用
@Deprecated("Use DarkSystemBackground instead", ReplaceWith("DarkSystemBackground"))
val DarkBackground = DarkSystemBackground
@Deprecated("Use DarkSystemBackground instead", ReplaceWith("DarkSystemBackground"))
val DarkBackgroundTop = DarkSystemBackground
@Deprecated("Use DarkSystemBackground instead", ReplaceWith("DarkSystemBackground"))
val DarkBackgroundBottom = DarkSystemBackground
@Deprecated("Use DarkSecondarySystemBackground instead", ReplaceWith("DarkSecondarySystemBackground"))
val DarkSurface = DarkSecondarySystemBackground
@Deprecated("Use DarkLabelPrimary instead", ReplaceWith("DarkLabelPrimary"))
val DarkOnSurface = DarkLabelPrimary
@Deprecated("Use DarkLabelSecondary instead", ReplaceWith("DarkLabelSecondary"))
val DarkOnSurfaceVariant = DarkLabelSecondary
@Deprecated("Use DarkSeparator instead", ReplaceWith("DarkSeparator"))
val DarkOutline = DarkSeparator
@Deprecated("Use AccentSoft (dark) instead")
val DarkPrimaryContainer = Color(0xFF1B2A4A)

// ============ iOS 材质令牌（2026-09-18 全 App 磨砂玻璃改造）============
//
// 口径说明：
// - 深色值直接取规范字面量（卡片白 12%、Tab 栏白 8%、次按钮白 15%）。
// - 浅色模式同样上磨砂，但白色半透明压在 #F2F2F7 浅灰页底上必须靠高不透明度
//   才能成「面」，透底由 haze 的真实背景折射 + blur 提供，不靠降 alpha。
// - 这些色都是「填充层」，必须与 liquidGlass / blur 配套使用；无模糊环境由
//   fallbackLiquidGlass 退化为静态磨砂（见 components/LiquidGlass.kt）。

/** 卡片磨砂填充：深 白 12% / 浅 白 72% */
val CardGlassFillDark = Color(0x1FFFFFFF)
val CardGlassFillLight = Color(0xB8FFFFFF)

/** 底部导航栏磨砂填充：深 白 8% / 浅 白 68%（规范 blur 30dp，比卡片更透一档） */
val BarGlassFillDark = Color(0x14FFFFFF)
val BarGlassFillLight = Color(0xADFFFFFF)

/** Tab 选中胶囊填充：深 白 20% / 浅 纯白（须比栏底 8% 明显重一档才读得出选中） */
val TabSelectedFillDark = Color(0x33FFFFFF)
val TabSelectedFillLight = Color(0xFFFFFFFF)

/** 次按钮 / 图标圆磨砂填充：深 白 15% / 浅 白 80% */
val ControlGlassFillDark = Color(0x26FFFFFF)
val ControlGlassFillLight = Color(0xCCFFFFFF)

/** 分段控件轨道磨砂填充：深 白 10% / 浅 白 55% */
val SegmentTrackFillDark = Color(0x1AFFFFFF)
val SegmentTrackFillLight = Color(0x8CFFFFFF)

/** 分段控件选中滑块：深 #636366 / 浅 纯白 */
val SegmentThumbFillDark = Color(0xFF636366)
val SegmentThumbFillLight = Color(0xFFFFFFFF)

/** 玻璃分割线：深 白 8% / 浅 黑 8%（规范只给深色值，浅色取对称的黑系低透明） */
val GlassSeparatorDark = Color(0x14FFFFFF)
val GlassSeparatorLight = Color(0x14000000)

/** 玻璃描边（1dp 亮边，托出磨砂轮廓）：深 白 15% / 浅 白 90% */
val GlassEdgeDark = Color(0x26FFFFFF)
val GlassEdgeLight = Color(0xE6FFFFFF)

/** 卡片阴影：y 偏移 2dp / 模糊 8dp / 5% 黑，浅深同值 */
val CardShadowColor = Color(0x0D000000)
