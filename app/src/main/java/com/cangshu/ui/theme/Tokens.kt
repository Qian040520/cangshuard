package com.cangshu.ui.theme

import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * UI 设计令牌 — 间距 / 圆角 / 尺寸 / 模糊 / 动效 / 图表序列色
 * 全页面复用的唯一事实来源，禁止页面内硬编码
 *
 * 2026-09-18 全 App iOS 化：新增 Size / Blur / Motion 三组标尺。
 * 取值口径：深色模式按规范字面量，浅色模式取同族等效值（见 Color.kt 材质令牌段）。
 */
object CangshuTokens {

    /** 4dp 网格间距 */
    data class SpacingTokens(
        val s1: Dp,  // 微间距（图标与文字）
        val s2: Dp,  // 卡片内元素行距
        val s3: Dp,  // 列表项间距、图标按钮间距
        val s4: Dp,  // 页面左右边距、卡片内边距（统一）
        val s5: Dp,  // 统计卡内边距
        val s6: Dp   // 区块间距
    )

    /**
     * 圆角标尺
     *
     * 注意：这里是标准圆弧（RoundedCornerShape），不是 iOS 的连续圆角（squircle）。
     * Compose 的 RoundedCornerShape 无 step 参数、当前依赖版本未提供 CornerStep；
     * haze 的 GlassStyle 已设 SurfaceProfile.Squircle，材质高光层是连续的。
     * 是否还要自绘 GenericShape 补真 squircle，等装机看磨砂效果后单独决策。
     */
    data class RadiusTokens(
        val sm: Dp,  // 缩略图、滚轮高亮带
        val md: Dp,  // 所有列表卡片（藏书/心愿/账单/图表）
        val lg: Dp,  // 统计横幅、hero 卡
        val xl: Dp,  // 弹窗
        val seg: Dp,     // 分段控件轨道（规范 12dp）
        val segThumb: Dp, // 分段控件滑块（规范 10dp）
        val sheet: Dp,     // 底部弹出层顶角（规范 32dp）
        val tabPill: Dp    // Tab 选中胶囊（规范 20dp）
    )

    /** 组件尺寸标尺（规范给的是触控尺寸，不是观感尺寸，改动会影响点按命中区） */
    data class SizeTokens(
        val iconButton: Dp,   // 图标圆按钮：44dp（iOS 最小触控目标）
        val buttonPrimary: Dp, // 主按钮高：48dp
        val buttonSecondary: Dp, // 次按钮高：40dp
        val fab: Dp          // 右下角悬浮按钮：56dp
    )

    /** 背景模糊半径（API 31+ 生效；低版本与模拟器软件渲染走静态磨砂回退） */
    data class BlurTokens(
        val card: Dp,   // 卡片 20dp
        val bar: Dp,    // 底栏 30dp
        val control: Dp // 控件（图标圆/胶囊）14dp
    )

    val Spacing = SpacingTokens(
        s1 = 4.dp, s2 = 8.dp, s3 = 12.dp,
        s4 = 16.dp, s5 = 20.dp, s6 = 24.dp
    )

    val Radius = RadiusTokens(
        sm = 12.dp, md = 16.dp, lg = 24.dp, xl = 28.dp,
        seg = 12.dp, segThumb = 10.dp, sheet = 32.dp, tabPill = 20.dp
    )

    val Size = SizeTokens(
        iconButton = 44.dp, buttonPrimary = 48.dp, buttonSecondary = 40.dp,
        fab = 56.dp
    )

    val Blur = BlurTokens(card = 20.dp, bar = 30.dp, control = 14.dp)

    /** 图表序列色（环形图、分类进度条、排行条共用，替代 navyGradient） */
    val ChartBlues = listOf(Blue500, Blue400, Blue300, Blue700, Blue200, Blue100)

    /** iOS 系统色系的图表序列：蓝/绿/橙/红/紫/青，多类目对比比单蓝阶清晰 */
    val ChartIos = listOf(Accent, SystemGreen, SystemOrange, SystemRed, SystemPurple, SystemTeal)
}

/**
 * Tab 选中胶囊横向滑动（规范：dampingRatio 0.8 / stiffness 400）。
 * 欠阻尼 → 到位后有轻微回弹，是 iOS 胶囊切换的手感来源。
 */
fun <T> tabPillSpring() = spring<T>(dampingRatio = 0.8f, stiffness = 400f)

/** 按压微缩规格（全 App 统一：scale 0.96 + alpha 0.85） */
const val PRESS_SCALE = 0.96f
const val PRESS_ALPHA = 0.85f
