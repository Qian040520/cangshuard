package com.cangshu.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * UI 2.2 设计令牌 — 间距 / 圆角 / 图表序列色
 * 全页面复用的唯一事实来源，禁止页面内硬编码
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

    /** 圆角标尺 */
    data class RadiusTokens(
        val sm: Dp,  // 缩略图、滚轮高亮带
        val md: Dp,  // 所有列表卡片（藏书/心愿/账单/图表）
        val lg: Dp,  // 统计横幅、hero 卡
        val xl: Dp   // 弹窗
    )

    val Spacing = SpacingTokens(
        s1 = 4.dp, s2 = 8.dp, s3 = 12.dp,
        s4 = 16.dp, s5 = 20.dp, s6 = 24.dp
    )

    val Radius = RadiusTokens(sm = 12.dp, md = 16.dp, lg = 20.dp, xl = 28.dp)

    /** 图表序列色（环形图、分类进度条、排行条共用，替代 navyGradient） */
    val ChartBlues = listOf(Blue500, Blue400, Blue300, Blue700, Blue200, Blue100)
}
