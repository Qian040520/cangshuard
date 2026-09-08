package com.cangshu.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 藏书排版系统 — 苹果极简风格
 *
 * 设计原则：
 * - 层级靠字重和字号区分，不靠颜色
 * - 大标题用 Semibold（非 Black），保持优雅
 * - 正文 Regular，辅助文字更轻
 * - 行高偏宽松，呼吸感强
 * - 字距微调：大标题微紧，正文标准
 *
 * 参考：iOS Human Interface Guidelines Typography
 */
val Typography = Typography(

    // ===== 大标题 =====
    // 页面主标题：统一 28sp、字距微收、L1 色（不再是蓝色）
    // 用途：六个 Tab 页 + 设置子页 Scaffold topBar 大标题
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        letterSpacing = (-0.4).sp,
        lineHeight = 34.sp
    ),

    // 二级大标题：模块标题
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        letterSpacing = (-0.3).sp,
        lineHeight = 34.sp
    ),

    // ===== 标题 =====
    // 卡片标题 / 列表组标题
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        letterSpacing = (-0.2).sp,
        lineHeight = 28.sp
    ),

    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        letterSpacing = (-0.2).sp,
        lineHeight = 22.sp
    ),

    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),

    // ===== 模块标题 =====
    // 用途：Section header / Card title
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = (-0.2).sp,
        lineHeight = 25.sp
    ),

    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp
    ),

    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),

    // ===== 正文 =====
    // 主要正文
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),

    // 次级正文 / 列表项
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),

    // 辅助说明 / 时间戳
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),

    // ===== 标签 / 按钮 =====
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = (-0.1).sp,
        lineHeight = 21.sp
    ),

    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),

    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.2.sp,
        lineHeight = 16.sp
    )
)

/**
 * 金额数字专用样式 — 统一启用 tnum 等宽数字，竖排对齐不抖动
 * 规格唯一来源：amountXL 28 / amountL 24 / amountM 16 / amountS 13
 */
val AmountXLStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 28.sp,
    letterSpacing = (-0.8).sp,
    lineHeight = 34.sp,
    fontFeatureSettings = "tnum"
)

// 统计卡主数值（总资产 / 心愿总价值 / 总支出）
val AmountLStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 24.sp,
    letterSpacing = (-0.6).sp,
    lineHeight = 29.sp,
    fontFeatureSettings = "tnum"
)

// 卡片金额、账单金额、统计栏数值
val AmountMStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 16.sp,
    letterSpacing = (-0.2).sp,
    lineHeight = 20.sp,
    fontFeatureSettings = "tnum"
)

// 图表内金额标注
val AmountSStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.SemiBold,
    fontSize = 13.sp,
    letterSpacing = (-0.1).sp,
    lineHeight = 17.sp,
    fontFeatureSettings = "tnum"
)

@Deprecated("Use AmountLStyle (统计卡主数值 24sp)", ReplaceWith("AmountLStyle"))
val AmountLargeStyle = AmountLStyle

@Deprecated("Use AmountMStyle (卡片金额 16sp)", ReplaceWith("AmountMStyle"))
val AmountStyle = AmountMStyle

@Deprecated("Use AmountSStyle (图表标注 13sp)", ReplaceWith("AmountSStyle"))
val AmountSmallStyle = AmountSStyle
