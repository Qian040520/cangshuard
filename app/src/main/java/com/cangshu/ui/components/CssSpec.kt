package com.cangshu.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * CSS 视觉规范的 Compose 侧公共原语。
 *
 * 项目里有若干组件是从 Uiverse/CSS 模版 1:1 移植的（见 AiLavaBlob、CangshuFab），
 * 它们的 box-shadow 与 transition-timing-function 语义完全通用，集中放这里避免各文件各写一份。
 */

internal const val SQRT2 = 1.4142135623730951

/** 余误差函数 erfc，Abramowitz & Stegun 7.1.26，绝对误差 ~1.5e-7 */
internal fun erfc(x: Double): Double {
    val ax = abs(x)
    val t = 1.0 / (1.0 + 0.3275911 * ax)
    val poly = t * (0.254829592 + t * (-0.284496736 + t * (1.421413741 + t * (-1.453152027 + t * 1.061405429))))
    val erfcAx = poly * exp(-ax * ax)
    return if (x >= 0) erfcAx else 2.0 - erfcAx
}

/**
 * 圆形边缘 box-shadow 的解析式渲染。
 *
 * CSS 阴影 = 形状填充后按 σ = blur/2 高斯模糊。圆的高斯结果只与到圆心距离 d 有关，
 * 形状密度 I(d) = 0.5·erfc((d - r)/(σ√2))（1 = 形状内，0 = 远处，跨过边缘在 σ 内衰减）：
 * - **外**阴影画 I(d)，再裁掉元素自身边框盒 → 贴着缘向外衰减的一圈
 * - **内**阴影画 1 - I(d)，再裁到元素自身盒内 → 偏移圆之外的月牙
 *
 * 用径向渐变按解析式采样，不需要离屏模糊层。
 */
internal fun DrawScope.drawEdgeShadow(
    shadowCenter: androidx.compose.ui.geometry.Offset,
    radius: Float,
    sigma: Float,
    color: Color,
    clip: Path,
    outset: Boolean
) {
    val maxR = radius + 4f * sigma
    val denom = sigma * SQRT2
    val steps = 24
    val colors = ArrayList<Color>(steps + 1)
    for (i in 0..steps) {
        val d = maxR * i / steps
        val density = (0.5 * erfc((d - radius) / denom)).toFloat()
        val a = if (outset) density else 1f - density
        colors += color.copy(alpha = (color.alpha * a).coerceIn(0f, 1f))
    }
    clipPath(clip) {
        drawCircle(
            brush = Brush.radialGradient(colors, center = shadowCenter, radius = maxR),
            radius = maxR, center = shadowCenter
        )
    }
}

/** 圆环（圆外区域）：EvenOdd 让外矩形减去圆，用作外阴影的裁切域 */
internal fun annulusPath(
    center: androidx.compose.ui.geometry.Offset,
    radius: Float,
    reach: Float
): Path = Path().apply {
    fillType = PathFillType.EvenOdd
    addRect(Rect(center.x - reach, center.y - reach, center.x + reach, center.y + reach))
    addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
}

/** CSS `transition` 缺省 timing-function = `ease` = cubic-bezier(0.25, 0.1, 0.25, 1) */
internal val CssEase: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

/** CSS `ease-in-out` = cubic-bezier(0.42, 0, 0.58, 1) */
internal val CssEaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** CSS / Material `standard` = cubic-bezier(0.4, 0, 0.2, 1)，Uiverse 模版里最常见的 --transition */
internal val CssStandard: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** 供 CSS `filter: brightness(k)` 的语义：sRGB 通道直乘并饱和到 1（白 ×0.5 = #808080） */
internal fun Color.brightness(k: Float): Color = Color(
    min(max(red * k, 0f), 1f),
    min(max(green * k, 0f), 1f),
    min(max(blue * k, 0f), 1f),
    alpha
)
