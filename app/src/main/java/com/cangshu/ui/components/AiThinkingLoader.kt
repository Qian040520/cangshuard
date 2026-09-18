package com.cangshu.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.LocalIsDark
import kotlin.math.PI

/**
 * AI 思考中加载动画 —— Uiverse「fanishah/terrible-snake-34」（MIT）的 1:1 Compose 移植。
 *
 * 原版参照件（含逐条对齐要点）：galaxy/loaders/fanishah_terrible-snake-34.html（本地，不入库）
 * 浏览器基准帧：docs/AI加载动画-2026-09-17-shots/t*.png（本地）
 *
 * 画面构成（viewBox 128，stroke-width 16，圆头线帽）：
 *   环      r=56 圆，10% 透明描边（浅色用近黑、深色用近白，对应 prefers-color-scheme）
 *   大虫    下半圆弧（3 点 → 6 点 → 9 点），弧长 π·56=175.93，虚线 [43.98, 307.87]
 *   小虫    上半圆弧（9 点 → 12 点 → 3 点，r=14 圆心 (22,22)），弧长 π·14=43.98，虚线 [43.98, 175.92]
 *   三层叠色 ①无遮罩：大虫粉 + 小虫蓝 ②mask1：紫 ③mask2：粉
 *            mask1/2 是竖向亮度渐变，等于把上两层在下方按 alpha 斜坡再画一遍，
 *            于是小虫从上往下由蓝变紫变粉、大虫尾部带紫 —— 模版的"渐变虫"就是这么做的。
 *
 * 小虫的变换链完全照 SVG 的嵌套：T(42,42) · R(θ, 圆心 22,22) · T(-42,0) · R(φ, 22,22)。
 * 注意 CSS 的 transform 会**覆盖** presentation attribute，所以 worm2 上的 translate(-42,0)
 * 是由关键帧自己带上的（每帧都写 `translate(-42px,0)`），不是静态属性。
 *
 * 时间轴：三条动画共用一个 5s 线性主时钟，每条 keyframe 上声明的 timing-function
 * 作用于**从该帧开始的那一段**（CSS 规则），所以这里用分段求值而不是整条 easing。
 *
 * 与模版的差异（有意）：
 * - 虚线不靠 DashPathEffect（Skia 的 phase 符号约定与 SVG 的 stroke-dashoffset 不一致，
 *   容易差一个方向），改成按弧长直接算出可见区段再 drawArc —— 结果与 SVG 完全等价且可验算。
 * - 模版 .loader 是 8em=128px；这里默认 40dp。实测小于 ~36dp 时 16/128 的线宽会把虫
 *   糊成一个小色块，动画层次就没了，所以输入行/气泡里用 40dp 是下限。
 */
@Composable
fun AiThinkingLoader(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    /** null = 走 5s 无限循环；传 0..1 可把动画钉在某一相位（预览与逐帧比对用） */
    progress: Float? = null,
    /** 单色染色：传色值时三层虫体统一用它（几何与动画时序完全不变）；null = 模版原色 */
    tint: Color? = null
) {
    val isDark = LocalIsDark.current
    val u = with(LocalDensity.current) { size.toPx() } / 128f

    // animation: worm* 5s infinite —— 主时钟线性，逐段 easing 在关键帧上
    val p by rememberInfiniteTransition(label = "wormClock").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(WORM_PERIOD_MS, easing = LinearEasing)),
        label = "wormP"
    )
    val phase = progress ?: p

    val ringColor = if (isDark) RING_DARK else RING_LIGHT
    val masks = WormMasks

    Canvas(modifier.size(size)) {
        val c = Offset(64f * u, 64f * u)
        drawCircle(
            color = ringColor,
            radius = 56f * u,
            center = c,
            style = Stroke(width = STROKE * u, cap = StrokeCap.Round)
        )

        val bigOffset = evalKeys(WORM1_OFFSET, phase)
        val smallOffset = evalKeys(WORM21_OFFSET, phase)
        val flipDeg = evalKeys(WORM2_ROT, phase)
        val spinDeg = evalKeys(WORM21_ROT, phase)

        // 三层：无遮罩（大虫粉/小虫蓝）→ mask1 紫 → mask2 粉，后者压前者。
        // tint 非空时三层同色（只换配色，几何与时序一行没动）。
        val bigPlain = tint ?: WORM_BIG_PLAIN
        val smallPlain = tint ?: WORM_SMALL_PLAIN
        val purple = tint ?: WORM_PURPLE
        val pink = tint ?: WORM_PINK
        drawWormPair(u, bigOffset, smallOffset, flipDeg, spinDeg, bigPlain, smallPlain)
        drawMasked(masks.mask1) {
            drawWormPair(u, bigOffset, smallOffset, flipDeg, spinDeg, purple, purple)
        }
        drawMasked(masks.mask2) {
            drawWormPair(u, bigOffset, smallOffset, flipDeg, spinDeg, pink, pink)
        }
    }
}

/** 一层里的两条虫：大虫画在下半圆上，小虫按 SVG 的嵌套变换画在上半圆上 */
private fun DrawScope.drawWormPair(
    u: Float,
    bigOffset: Float,
    smallOffset: Float,
    flipDeg: Float,
    spinDeg: Float,
    bigColor: Color,
    smallColor: Color
) {
    val stroke = Stroke(width = STROKE * u, cap = StrokeCap.Round)
    val bigOval = Size(112f * u, 112f * u)
    val bigTopLeft = Offset(8f * u, 8f * u)
    dashSegments(bigOffset, WORM1_LEN, WORM1_DASH, WORM1_GAP).forEach { (s0, s1) ->
        drawArc(
            color = bigColor,
            startAngle = s0 / R_BIG * DEG,
            sweepAngle = (s1 - s0) / R_BIG * DEG,
            useCenter = false,
            topLeft = bigTopLeft,
            size = bigOval,
            style = stroke
        )
    }

    val smallOval = Size(28f * u, 28f * u)
    val smallTopLeft = Offset(8f * u, 8f * u)
    translate(42f * u, 42f * u) {
        rotate(flipDeg, pivot = Offset(22f * u, 22f * u)) {
            translate(-42f * u, 0f) {
                rotate(spinDeg, pivot = Offset(22f * u, 22f * u)) {
                    dashSegments(smallOffset, WORM2_LEN, WORM2_DASH, WORM2_GAP).forEach { (s0, s1) ->
                        // 路径从 9 点(180°) 起、顺时针翻过顶部到 3 点
                        drawArc(
                            color = smallColor,
                            startAngle = 180f + s0 / R_SMALL * DEG,
                            sweepAngle = (s1 - s0) / R_SMALL * DEG,
                            useCenter = false,
                            topLeft = smallTopLeft,
                            size = smallOval,
                            style = stroke
                        )
                    }
                }
            }
        }
    }
}

/**
 * SVG 虚线：图案位置 = 弧长 s + dashoffset，落在 [0,dash) 内才画。
 * 返回与路径 [0,len] 相交的可见区段（本模版里最多两段）。
 */
private fun dashSegments(offset: Float, len: Float, dash: Float, gap: Float): List<Pair<Float, Float>> {
    val total = dash + gap
    val out = ArrayList<Pair<Float, Float>>(2)
    var k = -2
    while (k <= 2) {
        val start = -offset + k * total
        val a = maxOf(start, 0f)
        val b = minOf(start + dash, len)
        if (b > a) out += a to b
        k++
    }
    return out
}

/** 关键帧求值：第 i 帧声明的 easing 作用于 i→i+1 这一段（CSS 规则） */
private fun evalKeys(keys: List<Key>, p: Float): Float {
    if (p <= keys.first().at) return keys.first().value
    for (i in 0 until keys.size - 1) {
        val a = keys[i]
        val b = keys[i + 1]
        if (p <= b.at) {
            val t = if (b.at <= a.at) 1f else (p - a.at) / (b.at - a.at)
            return a.value + (b.value - a.value) * a.ease.transform(t)
        }
    }
    return keys.last().value
}

private class Key(val at: Float, val value: Float, val ease: Easing)

/**
 * 遮罩：模版用 linearGradient 当 SVG mask（按亮度取 alpha）。
 * 当前 Compose 版本没有 DrawScope.layer{}，所以直接走 native saveLayer + DST_IN，
 * 语义与 SVG 一致：先把这一层画进离屏缓冲，再乘上竖向 alpha 斜坡。
 */
private class MaskRamp(val positions: FloatArray, val opacities: FloatArray)

private fun DrawScope.drawMasked(ramp: MaskRamp, block: DrawScope.() -> Unit) {
    val width = size.width
    val height = size.height
    drawIntoCanvas { ctx ->
        val canvas = ctx.nativeCanvas
        val saved = canvas.saveLayer(0f, 0f, width, height, null)
        block()
        val paint = android.graphics.Paint().apply {
            shader = android.graphics.LinearGradient(
                0f, 0f, 0f, height,
                IntArray(ramp.positions.size) { i -> (ramp.opacities[i] * 255f).toInt() shl 24 },
                ramp.positions, android.graphics.Shader.TileMode.CLAMP
            )
            xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
        }
        canvas.drawRect(0f, 0f, width, height, paint)
        canvas.restoreToCount(saved)
    }
}

private val WormMasks = object {
    val mask1 = MaskRamp(floatArrayOf(0f, 0.4f, 1f), floatArrayOf(0f, 1f, 1f))
    val mask2 = MaskRamp(floatArrayOf(0f, 0.6f, 1f), floatArrayOf(0f, 0f, 1f))
}

// ---- 模版数值（1u = 1 viewBox 单位，128 见方）----
private const val WORM_PERIOD_MS = 5000            // animation: 5s
private const val STROKE = 16f                     // stroke-width
private const val R_BIG = 56f                      // 大虫所在圆半径
private const val R_SMALL = 14f                    // 小虫所在圆半径
private const val DEG = 180f / PI.toFloat()
private const val WORM1_LEN = 175.93f              // π·56，下半圆
private const val WORM1_DASH = 43.98f              // stroke-dasharray 43.98
private const val WORM1_GAP = 307.87f              //                 307.87
private const val WORM2_LEN = 43.98f               // π·14，上半圆
private const val WORM2_DASH = 43.98f
private const val WORM2_GAP = 175.92f

private val EaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)          // CSS ease-in（shorthand 缺省）
private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)         // CSS ease-out
private val Linear = CubicBezierEasing(0f, 0f, 1f, 1f)             // CSS linear
private val SlowOut43 = CubicBezierEasing(0f, 0f, 0.43f, 1f)       // worm1 25%/75% 帧
private val SlowOut42 = CubicBezierEasing(0f, 0f, 0.42f, 1f)       // worm2-1 12.5%/62.5% 帧

/** @keyframes worm1 —— stroke-dashoffset */
private val WORM1_OFFSET = listOf(
    Key(0.000f, 0f, EaseIn),
    Key(0.125f, -175.91f, EaseOut),
    Key(0.250f, -307.88f, SlowOut43),
    Key(0.500f, -483.80f, EaseIn),
    Key(0.625f, -307.88f, EaseOut),
    Key(0.750f, -175.91f, SlowOut43),
    Key(1.000f, 0f, Linear)
)

/** @keyframes worm2 —— rotate(θturn) translate(-42px,0) 的 θ，整条 linear */
private val WORM2_ROT = listOf(
    Key(0.000f, 0f, Linear),
    Key(0.125f, 0f, Linear),
    Key(0.250f, 180f, Linear),
    Key(0.625f, 180f, Linear),
    Key(0.750f, 0f, Linear),
    Key(1.000f, 0f, Linear)
)

/** @keyframes worm2-1 —— stroke-dashoffset */
private val WORM21_OFFSET = listOf(
    Key(0.000f, 175.91f, EaseIn),
    Key(0.125f, 0f, SlowOut42),
    Key(0.250f, 0f, Linear),
    Key(0.375f, -175.91f, EaseIn),
    Key(0.500f, -175.91f, EaseIn),
    Key(0.625f, 0f, SlowOut42),
    Key(0.750f, 0f, Linear),
    Key(0.875f, 175.92f, EaseIn),
    Key(1.000f, 175.92f, Linear)
)

/** @keyframes worm2-1 —— rotate，1.5turn = 540° */
private val WORM21_ROT = listOf(
    Key(0.000f, 0f, EaseIn),
    Key(0.125f, 0f, SlowOut42),
    Key(0.250f, 540f, Linear),
    Key(0.375f, 540f, EaseIn),
    Key(0.500f, 540f, EaseIn),
    Key(0.625f, 540f, SlowOut42),
    Key(0.750f, 0f, Linear),
    Key(0.875f, 0f, EaseIn),
    Key(1.000f, 0f, Linear)
)

private val WORM_BIG_PLAIN = Color(0xFFF20D4E)     // hsl(343,90%,50%) —— 无遮罩层的大虫
private val WORM_SMALL_PLAIN = Color(0xFF0D4EF2)   // hsl(223,90%,50%) —— 无遮罩层的小虫
private val WORM_PURPLE = Color(0xFFB10DF2)        // hsl(283,90%,50%)
private val WORM_PINK = Color(0xFFF20D4E)         // hsl(343,90%,50%)
private val RING_LIGHT = Color(0x1A010818)         // hsla(223,90%,5%,.1)
private val RING_DARK = Color(0x1AE7EDFE)         // hsla(223,90%,95%,.1)
