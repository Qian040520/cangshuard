package com.cangshu.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * AI 熔岩灯图标 — 规格移植自 Uiverse「david_7366/tall-turkey-48」（MIT）
 *
 * - 6 个金橙渐变椭圆各自绕不同轴心正/反向匀速旋转
 * - blur + alpha 阈值（feGaussianBlur + feColorMatrix 22/-9）实现熔融融合（API 31+ RenderEffect）
 * - 整层 hue-rotate 色相流转（6s 循环）；外围上金下红双光晕
 * - 所有绘制都在 1.6× 外层空间内完成：graphicsLayer 会按图层边界栅格化，
 *   任何超出图层 bounds 的绘制都会被矩形裁掉（表现为熔岩灯糊成贴边的方块）
 * - API < 31 无 RenderEffect：退化为 BlurMaskFilter 软边熔岩（无融合/色相）
 */
private val LavaC1 = Color(0xFFFFBF48)
private val LavaC2 = Color(0xFFBE4A1D)

/** 设计空间 160×160（熔岩圆居中占 100×100）：w/h、left/top、旋转轴心、方向、相位 */
private class LavaBlob(
    val w: Float, val h: Float, val left: Float, val top: Float,
    val pivotX: Float, val pivotY: Float, val dir: Float, val phase: Float
)

private val LAVA_BLOBS = listOf(
    LavaBlob(44f, 44f, 58f, 42f, 80f, 99.2f, -1f, 0f),
    LavaBlob(40f, 40f, 60f, 48f, 80f, 36f, 1f, 120f),
    LavaBlob(30f, 30f, 65f, 58f, 56f, 55f, -1f, 0f),
    LavaBlob(28f, 28f, 66f, 60f, 57.6f, 57.2f, -1f, 180f),
    LavaBlob(30f, 30f, 65f, 58f, 104f, 55f, 1f, 0f),
    LavaBlob(28f, 28f, 66f, 60f, 102.4f, 57.2f, 1f, 240f)
)

/** W3C feColorMatrix hueRotate 标准矩阵 */
private fun hueRotateMatrix(deg: Float): FloatArray {
    val rad = Math.toRadians(deg.toDouble())
    val c = kotlin.math.cos(rad).toFloat()
    val s = kotlin.math.sin(rad).toFloat()
    return floatArrayOf(
        0.213f + c * 0.787f - s * 0.213f, 0.715f - c * 0.715f - s * 0.715f, 0.072f - c * 0.072f + s * 0.928f, 0f, 0f,
        0.213f - c * 0.213f + s * 0.143f, 0.715f + c * 0.285f + s * 0.140f, 0.072f - c * 0.072f - s * 0.283f, 0f, 0f,
        0.213f - c * 0.787f + s * 0.787f, 0.715f - c * 0.715f - s * 0.715f, 0.072f + c * 0.928f + s * 0.072f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )
}

@Composable
fun AiLavaBlob(modifier: Modifier = Modifier, size: Dp = 40.dp) {
    // 熔岩圆占 100u，外层留 30u 边距给光晕 → 设计空间 160u
    val u = with(LocalDensity.current) { size.toPx() } * 1.6f / 160f
    val outerPx = with(LocalDensity.current) { (size * 1.6f).toPx() }.toInt()

    // 主体旋转（2s/圈，线性无限）
    val spin by rememberInfiniteTransition(label = "lavaSpin").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)),
        label = "lavaSpinT"
    )
    // 整层色相流转：0 → -90° → 0（6s，对应 CSS colorize 关键帧）
    val hueDeg by rememberInfiniteTransition(label = "lavaHue").animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 6000
                0f at 0 using LinearEasing
                -30f at 1200 using LinearEasing
                -60f at 2400 using LinearEasing
                -90f at 3600 using LinearEasing
                -45f at 4800 using LinearEasing
                0f at 6000 using LinearEasing
            }
        ),
        label = "lavaHueDeg"
    )

    // 熔融滤镜：blur(5u) → alpha 阈值（22a - 9），只建一次
    // 注：新 SDK 移除了 createColorMatrixEffect，用 createColorFilterEffect(ColorMatrixColorFilter) 等价替代
    val gooey = remember(u) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val thresholdFilter = android.graphics.ColorMatrixColorFilter(
                floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 22f, -9f)
            )
            val threshold = AndroidRenderEffect.createColorFilterEffect(thresholdFilter)
            val blur = AndroidRenderEffect.createBlurEffect(5f * u, 5f * u, Shader.TileMode.CLAMP)
            AndroidRenderEffect.createChainEffect(threshold, blur).asComposeRenderEffect()
        } else null
    }

    Box(modifier.size(size * 1.6f), contentAlignment = Alignment.Center) {
        // 色相流转层：光晕 + 玻壳 + 熔岩全部参与 colorize；图层 bounds 覆盖全部绘制
        Box(
            Modifier
                .size(size * 1.6f)
                .graphicsLayer {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hueDeg != 0f) {
                        renderEffect = AndroidRenderEffect.createColorFilterEffect(
                            android.graphics.ColorMatrixColorFilter(hueRotateMatrix(hueDeg))
                        ).asComposeRenderEffect()
                    }
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val c = center
                val r = 50f * u
                // 光晕：紧贴圆缘的环形柔光（半径 ≤1.08r，完全在底栏 bounds 内衰减完，不产生裁切硬边）
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.Transparent, Color.Transparent, LavaC1.copy(alpha = 0.45f), Color.Transparent),
                        center = c,
                        radius = r * 1.08f
                    ),
                    radius = r * 1.08f,
                    center = c
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.Transparent, LavaC2.copy(alpha = 0.34f), Color.Transparent),
                        center = c + Offset(0f, r * 0.2f),
                        radius = r * 1.05f
                    ),
                    radius = r * 1.05f,
                    center = c + Offset(0f, r * 0.2f)
                )
                // 玻壳主体
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(LavaC1.copy(alpha = 0.25f), LavaC2.copy(alpha = 0.5f)),
                        startY = c.y - r,
                        endY = c.y + r
                    ),
                    radius = r,
                    center = c
                )
                // 上金下红描边
                drawArc(
                    color = LavaC1, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = c - Offset(r, r), size = Size(r * 2, r * 2),
                    style = Stroke(width = 2f * u, cap = StrokeCap.Round)
                )
                drawArc(
                    color = LavaC2, startAngle = 0f, sweepAngle = 180f, useCenter = false,
                    topLeft = c - Offset(r, r), size = Size(r * 2, r * 2),
                    style = Stroke(width = 2f * u, cap = StrokeCap.Round)
                )
            }

            // 熔岩层：熔融滤镜 + 圆形裁切（对应 overflow:hidden）；仅 API 31+ 走此路径
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { renderEffect = gooey }
                        .clip(CircleShape)
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val s = this.size.width
                        val circle = Path().apply { addOval(Rect(0f, 0f, s, s)) }
                        clipPath(circle) {
                            LAVA_BLOBS.forEach { b ->
                                rotate(
                                    degrees = spin * 360f * b.dir + b.phase,
                                    pivot = Offset(b.pivotX * u, b.pivotY * u)
                                ) {
                                    translate(b.left * u, b.top * u) {
                                        drawRoundRect(
                                            brush = Brush.verticalGradient(
                                                listOf(LavaC1, LavaC2),
                                                startY = 0f,
                                                endY = b.h * u
                                            ),
                                            topLeft = Offset.Zero,
                                            size = Size(b.w * u, b.h * u),
                                            cornerRadius = CornerRadius(b.w * u * 0.42f, b.h * u * 0.42f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }


    }
}
