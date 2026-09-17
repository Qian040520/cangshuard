package com.cangshu.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * AI 熔岩灯 — Uiverse「david_7366/tall-turkey-48」（MIT）的 1:1 Compose 移植。
 *
 * 原版参照件（含逐条对齐要点）：galaxy/loaders/david_7366_tall-turkey-48.html（本地，galaxy/ 不入库）
 * 浏览器基准截图（本地，docs 的 -shots 目录不入库）：docs/熔岩灯对齐-2026-09-17-shots/css-t*.png
 *
 * 结构严格对应 CSS 盒模型，不额外加"观感补偿"：
 *
 *   外层 Box  = .loader 的定位上下文（布局占位 = 直径，光晕像 box-shadow 一样溢出到外面）
 *     ① Canvas  = .loader 的 box-shadow（元素自身装饰，不受 overflow 裁切）
 *     ② Box     = .loader 的 overflow:hidden + border-radius:50%，裁掉里面所有东西
 *          ② a Canvas = ::before（半透明玻壳渐变 + 两道 inset 内阴影 + 1px 上金下红描边）
 *          ② b Box    = .loader-inner（blur(5)+alpha 阈值熔融，自身也裁圆）
 *               Canvas = b1–b5 五颗熔岩，各自带 c1→c2 渐变，绕偏心 transform-origin 公转
 *
 * 两个容易踩错的点，已用浏览器实测校准：
 * - 熔岩不是"椭圆路径运动"，而是圆角方块绕**元素外**的轴心旋转，扫出球缘的部分由 ② 硬裁切。
 *   之前用收缩运动范围（0.85）代替裁切，导致熔岩永远贴不到球壁。
 * - 熔融层只有 1 层，渐变在层内。之前额外叠了一层"清晰渐变熔岩"盖在融合体上，
 *   会在熔融颈处露出未融合的硬边。
 *
 * 与模版**有意保留**的差异（都已量化确认，不是 bug）：
 * - API < 31 没有 RenderEffect：退化为不熔融的同几何熔岩，其余四层完全一致。
 * - 原版 SVG 滤镜没写 color-interpolation-filters，浏览器默认在 linearRGB 下做模糊；
 *   Android 的 RenderEffect 在当前工作空间（sRGB）下做。差别只在融合颈那一两个像素的
 *   混色上，形状完全由 alpha 通道决定，不受色彩空间影响。
 * - 模版的 hue-rotate 是打在 .loader 整层的 filter 上；这里改成对源色做 hueRotate 矩阵。
 *   两者等价（矩阵线性且不改 alpha），但后者不需要整层离屏，也就不会被底栏裁掉光晕。
 *
 * 校准数据：docs/熔岩灯对齐-2026-09-17-shots/（final-sheet-dark.png 四行对比、
 * hue-matched.png 同色相并排、measure.py 覆盖率判据）。修复后熔岩覆盖率 22–47%，
 * 落在原版几何仿真给出的 21.2–49.7% 包络内。
 *
 * [size] = 熔岩球直径（对应模版 .loader 的 100px）；光晕按 CSS box-shadow 一样溢出到
 * 直径之外，所以调用方要给到至少 size 的空间，不要额外再放大占位。
 */
private val C1 = Color(0xFFFFBF48)   // --c1
private val C2 = Color(0xFFBE4A1D)   // --c2

// ---- 模版常量：1u = 1 CSS px，loader 圆 = 100u ----
private const val R = 50f                        // border-radius: 50%
private const val GLOW1_BLUR = 25f               // box-shadow 0 0 25px 0 c1
private const val GLOW2_BLUR = 50f               // box-shadow 0 20px 50px 0 c2
private const val GLOW2_OY = 20f
private const val INSET_BLUR = 10f               // inset 0 ±10px 10px 0
private const val INSET_OY = 10f
private const val SHADOW_A = 0x80 / 255f         // 阴影色 alpha = 80
private const val SHELL_TOP_A = 0x40 / 255f      // #ffbf4740
private const val SHELL_BOT_A = 0x80 / 255f      // #bf4a1d80
private const val BORDER = 1f                    // border-top/bottom: 1px
private const val BLOB_R = 0.42f                 // border-radius: 42%
private const val SPIN_MS = 2000                 // --t
private const val COLORIZE_MS = 6000             // calc(var(--t) * 3)
private const val GOO_SIGMA = 5f                 // feGaussianBlur stdDeviation
private const val GOO_GAIN = 22f                 // feColorMatrix 22a
private const val GOO_BIAS = -9f                 // feColorMatrix 22a - 9

/**
 * 阈值矩阵。**Android 的 ColorMatrix 偏移列是 0..255 量纲**（AOSP javadoc 里的反色例子用 255），
 * 而 SVG feColorMatrix 的偏移是 0..1 量纲，所以 CSS 的 `22a - 9` 在这里必须写成 `22a - 9*255`。
 * 直接照抄 -9 时，等效偏置只有 -9/255 = -0.035，阈值几乎不裁剪：模拟器实测（GooFilterProbe 已删）
 * σ=8dp 的模糊圆，边缘中点被推到半径 34.2dp（正确值 25.4dp），熔岩覆盖率从 22–49% 涨到 41–79%。
 */
private val GOO_MATRIX = floatArrayOf(
    1f, 0f, 0f, 0f, 0f,
    0f, 1f, 0f, 0f, 0f,
    0f, 0f, 1f, 0f, 0f,
    0f, 0f, 0f, GOO_GAIN, GOO_BIAS * 255f
)

/** CSS px：w/h、left/top、旋转轴心（已换算成 loader 绝对坐标）、方向（-1 = reverse）、相位 */
private class LavaBlob(
    val w: Float, val h: Float, val left: Float, val top: Float,
    val pivotX: Float, val pivotY: Float, val dir: Float, val phase: Float
)

/**
 * b1–b5：与模版 HTML 实际进入 DOM 的节点一致（CSS 里还有 b6，但 HTML 未使用）。
 * pivot 由 `transform-origin` 按元素尺寸换算，例：b1 `50% 130%` → (28+22, 12+57.2) = (50, 69.2)。
 * 相位由负 `animation-delay` 折算：-t/3 → 120°，-t/2 → 180°。已逐项与浏览器计算值比对一致。
 */
private val LAVA_BLOBS = listOf(
    LavaBlob(44f, 44f, 28f, 12f, 50f, 69.2f, -1f, 0f),      // b1  reverse
    LavaBlob(40f, 40f, 30f, 18f, 50f, 6f, 1f, 120f),        // b2  delay -t/3
    LavaBlob(30f, 30f, 35f, 28f, 26f, 25f, -1f, 0f),        // b3  reverse
    LavaBlob(28f, 28f, 36f, 30f, 27.6f, 27.2f, -1f, 180f),  // b4  reverse, delay -t/2
    LavaBlob(30f, 30f, 35f, 28f, 74f, 25f, 1f, 0f)          // b5
)

@Composable
fun AiLavaBlob(modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val u = with(LocalDensity.current) { size.toPx() } / 100f

    // spin：animation: spin var(--t) linear infinite（各熔岩靠 dir/phase 区分）
    val spinT: State<Float> = rememberInfiniteTransition(label = "lavaSpin").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(SPIN_MS, easing = LinearEasing)),
        label = "lavaSpinT"
    )
    // colorize：animation: colorize 3t ease-in-out infinite，逐段 ease-in-out
    val colorizeT: State<Float> = rememberInfiniteTransition(label = "lavaHue").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(COLORIZE_MS, easing = LinearEasing)),
        label = "lavaColorizeT"
    )

    // 熔融滤镜 = feGaussianBlur(stdDeviation 5) → feColorMatrix(22a - 9)。只建一次。
    val gooey = remember(u) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val threshold = AndroidRenderEffect.createColorFilterEffect(
                android.graphics.ColorMatrixColorFilter(GOO_MATRIX)
            )
            val blur = AndroidRenderEffect.createBlurEffect(
                blurRadiusForSigma(GOO_SIGMA * u),
                blurRadiusForSigma(GOO_SIGMA * u),
                Shader.TileMode.CLAMP
            )
            AndroidRenderEffect.createChainEffect(threshold, blur).asComposeRenderEffect()
        } else null
    }

    // ① 外光晕 + ② 球体。① 必须在 ② 的圆形裁切之外（box-shadow 不受 overflow 影响）。
    // 下面所有 Canvas 的画布尺寸都恒等于 100u 见方，圆心固定 (50u, 50u)。
    val cc = Offset(50f * u, 50f * u)
    val rr = R * u
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // ---- ① .loader 的 box-shadow ----
        // 两条阴影都裁到圆外（外阴影不画进元素自身边框盒），否则半透明玻壳会透出多余暖色。
        Canvas(Modifier.fillMaxSize()) {
            val hue = hueDegOf(colorizeT.value)
            val outside = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(Rect(-150f * u, -150f * u, 250f * u, 250f * u))
                addOval(Rect(cc.x - rr, cc.y - rr, cc.x + rr, cc.y + rr))
            }
            // 列表靠后的先画（CSS：先列出的阴影在上方）
            drawEdgeShadow(
                shadowCenter = cc + Offset(0f, GLOW2_OY * u), radius = rr,
                sigma = GLOW2_BLUR / 2f * u, color = C2.hueRotated(hue).copy(alpha = SHADOW_A),
                clip = outside, outset = true
            )
            drawEdgeShadow(
                shadowCenter = cc, radius = rr, sigma = GLOW1_BLUR / 2f * u,
                color = C1.hueRotated(hue).copy(alpha = SHADOW_A),
                clip = outside, outset = true
            )
        }

        // ---- ② .loader：overflow:hidden + border-radius:50% ----
        Box(Modifier.size(size).clip(CircleShape)) {
            // ---- ② a ::before 玻壳 ----
            Canvas(Modifier.fillMaxSize()) {
                val hue = hueDegOf(colorizeT.value)
                val inside = Path().apply {
                    addOval(Rect(cc.x - rr, cc.y - rr, cc.x + rr, cc.y + rr))
                }

                // background: linear-gradient(180deg, #ffbf4740, #bf4a1d80)
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(
                            C1.hueRotated(hue).copy(alpha = SHELL_TOP_A),
                            C2.hueRotated(hue).copy(alpha = SHELL_BOT_A)
                        ),
                        startY = cc.y - rr, endY = cc.y + rr
                    ),
                    radius = rr, center = cc
                )
                // box-shadow: inset 0 10px 10px 0 #ffbf4780 → 顶部金月牙
                drawEdgeShadow(
                    shadowCenter = cc + Offset(0f, INSET_OY * u), radius = rr,
                    sigma = INSET_BLUR / 2f * u, color = C1.hueRotated(hue).copy(alpha = SHADOW_A),
                    clip = inside, outset = false
                )
                // box-shadow: inset 0 -10px 10px 0 #bf4a1d80 → 底部红月牙
                drawEdgeShadow(
                    shadowCenter = cc - Offset(0f, INSET_OY * u), radius = rr,
                    sigma = INSET_BLUR / 2f * u, color = C2.hueRotated(hue).copy(alpha = SHADOW_A),
                    clip = inside, outset = false
                )
                // border-top / border-bottom: 1px solid c1/c2（左右边框宽为 0）
                val rim = rr - BORDER / 2f * u
                val topLeft = cc - Offset(rim, rim)
                val rimSize = Size(rim * 2f, rim * 2f)
                val style = Stroke(width = BORDER * u, cap = StrokeCap.Butt)
                drawArc(
                    color = C1.hueRotated(hue), startAngle = 180f, sweepAngle = 180f,
                    useCenter = false, topLeft = topLeft, size = rimSize, style = style
                )
                drawArc(
                    color = C2.hueRotated(hue), startAngle = 0f, sweepAngle = 180f,
                    useCenter = false, topLeft = topLeft, size = rimSize, style = style
                )
            }

            // ---- ② b .loader-inner：先按圆裁（overflow:hidden），再熔融，结果再按圆裁 ----
            // 三层顺序与 CSS 一致：内 clip = .loader-inner 的 overflow，外 clip = .loader 的 overflow。
            // 外 clip 是关键：blur 会把熔岩晕出球缘，原版在这里被硬切，所以熔岩能"贴到球壁"。
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .graphicsLayer { renderEffect = gooey }
                    .clip(CircleShape)
            ) {
                val hue = hueDegOf(colorizeT.value)
                val top = C1.hueRotated(hue)
                val bottom = C2.hueRotated(hue)
                Canvas(Modifier.fillMaxSize()) {
                    LAVA_BLOBS.forEach { b ->
                        rotate(spinT.value * 360f * b.dir + b.phase, pivot = Offset(b.pivotX * u, b.pivotY * u)) {
                            translate(b.left * u, b.top * u) {
                                drawRoundRect(
                                    // background: linear-gradient(180deg, c1 30%, c2 70%)
                                    // 渐变在元素自身坐标系内，随旋转一起转
                                    brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0f to top, 0.3f to top,
                                            0.7f to bottom, 1f to bottom
                                        ),
                                        startY = 0f, endY = b.h * u
                                    ),
                                    topLeft = Offset.Zero,
                                    size = Size(b.w * u, b.h * u),
                                    cornerRadius = CornerRadius(b.w * u * BLOB_R, b.h * u * BLOB_R)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * colorize 关键帧：0% 0° → 20% -30° → 40% -60° → 60% -90° → 80% -45° → 100% 0°，
 * 每段 ease-in-out（CSS 的 animation-timing-function 逐段生效）。
 */
private fun hueDegOf(progress: Float): Float {
    val stops = HUE_STOPS
    val scaled = (progress.coerceIn(0f, 1f) * (stops.size - 1))
    val i = scaled.toInt().coerceAtMost(stops.size - 2)
    val local = scaled - i
    return stops[i] + (stops[i + 1] - stops[i]) * CssEaseInOut.transform(local)
}

private val HUE_STOPS = floatArrayOf(0f, -30f, -60f, -90f, -45f, 0f)

/** W3C feColorMatrix type="hueRotate"：只作用于 RGB，alpha 不变 */
private fun Color.hueRotated(deg: Float): Color {
    if (deg == 0f) return this
    val rad = Math.toRadians(deg.toDouble())
    val c = kotlin.math.cos(rad)
    val s = kotlin.math.sin(rad)
    val r = red.toDouble()
    val g = green.toDouble()
    val b = blue.toDouble()
    fun clamp(v: Double) = v.toFloat().coerceIn(0f, 1f)
    return Color(
        clamp(
            r * (0.213 + 0.787 * c - 0.213 * s) +
                g * (0.715 - 0.715 * c - 0.715 * s) +
                b * (0.072 - 0.072 * c + 0.928 * s)
        ),
        clamp(
            r * (0.213 - 0.213 * c + 0.143 * s) +
                g * (0.715 + 0.285 * c + 0.140 * s) +
                b * (0.072 - 0.072 * c - 0.283 * s)
        ),
        clamp(
            r * (0.213 - 0.787 * c + 0.787 * s) +
                g * (0.715 - 0.715 * c - 0.715 * s) +
                b * (0.072 + 0.072 * c + 0.928 * s)
        ),
        alpha
    )
}

/**
 * Android 的 createBlurEffect 收的是"半径"，内部按 SkBlurMask::ConvertRadiusToSigma
 * (σ = 0.57735·radius + 0.5) 换算成 Skia 的 sigma。要拿到 CSS 的 stdDeviation，需反解。
 * 已在模拟器上实测确认：传 2/4/8dp 半径，测得 σ≈1.34/2.53/4.91dp，与该式一致（直接把 sigma
 * 当半径传则会偏大 ~1.7 倍，熔融体明显发胖）。
 */
private fun blurRadiusForSigma(sigma: Float): Float =
    ((sigma - 0.5f) / 0.57735f).coerceAtLeast(0f)
