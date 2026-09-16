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
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * AI 熔岩灯 — 严格移植 Uiverse「david_7366/tall-turkey-48」（MIT）
 *
 * 设计空间 200×200（熔岩圆居中占 100×100，1u = size/100 px，与 CSS px 1:1 对应）：
 * - 外光晕：box-shadow 等效（上金 blur25 / 下红 blur50 +20px 偏移）
 * - 玻壳圆盘（::before）：#ffbf4740→#bf4a1d80 渐变 + 1px 上金下红描边 + inset 内阴影环
 * - 5 个熔岩（b1–b5，与原模版 HTML 一致）在 overflow:hidden 圆内绕轴旋转，
 *   经 blur(5) + alpha 阈值(22/-9) 熔融融合（API 31+ RenderEffect）
 * - 整层 hue-rotate colorize（6s 关键帧循环）
 * - API < 31：无熔融/色相，退化为玻壳内清晰旋转熔岩
 */
private val LavaC1 = Color(0xFFFFBF48)
private val LavaC2 = Color(0xFFBE4A1D)

/** 熔融体统一纯色（深红褐，比玻壳暗形成对比）：同色 premultiplied 混合不产生暗斑 */
private val LavaMass = Color(0xFFC05214)

/** CSS px：w/h、left/top、旋转轴心、方向（-1 reverse）、相位（负 delay 折算成度数） */
private class LavaBlob(
    val w: Float, val h: Float, val left: Float, val top: Float,
    val pivotX: Float, val pivotY: Float, val dir: Float, val phase: Float
)

private val LAVA_BLOBS = listOf(
    LavaBlob(44f, 44f, 28f, 12f, 50f, 69.2f, -1f, 0f),
    LavaBlob(40f, 40f, 30f, 18f, 50f, 6f, 1f, 120f),
    LavaBlob(30f, 30f, 35f, 28f, 26f, 25f, -1f, 0f),
    LavaBlob(28f, 28f, 36f, 30f, 27.6f, 27.2f, -1f, 180f),
    LavaBlob(30f, 30f, 35f, 28f, 74f, 25f, 1f, 0f)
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
fun AiLavaBlob(modifier: Modifier = Modifier, size: Dp = 48.dp) {
    // 1u = 1 CSS px；loader 圆直径 100u = size，外层 200u 容纳溢出的光晕
    val u = with(LocalDensity.current) { size.toPx() } / 100f
    val loaderC = Offset(100f * u, 100f * u)
    val r = 50f * u

    // 主体旋转（2s/圈，线性无限）
    val spin by rememberInfiniteTransition(label = "lavaSpin").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)),
        label = "lavaSpinT"
    )
    // colorize：hue-rotate 0→-30→-60→-90→-45→0（6s ease-in-out 循环）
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

    // 熔融滤镜：feGaussianBlur(5) → feColorMatrix alpha 阈值（22a - 9），只建一次
    val gooey = remember(u) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val threshold = AndroidRenderEffect.createColorFilterEffect(
                android.graphics.ColorMatrixColorFilter(
                    floatArrayOf(1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 0f, 22f, -9f)
                )
            )
            val blur = AndroidRenderEffect.createBlurEffect(5f * u, 5f * u, Shader.TileMode.CLAMP)
            AndroidRenderEffect.createChainEffect(threshold, blur).asComposeRenderEffect()
        } else null
    }

    // 外层 200u：光晕半径最大 ~145u，全部在图层 bounds 内（超界会被矩形裁掉）
    Box(modifier.size(size * 2f), contentAlignment = Alignment.Center) {
        // colorize 层：光晕 + 玻壳 + 熔岩全部参与 hue-rotate
        Box(
            Modifier
                .size(size * 2f)
                .graphicsLayer {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hueDeg != 0f) {
                        renderEffect = AndroidRenderEffect.createColorFilterEffect(
                            android.graphics.ColorMatrixColorFilter(hueRotateMatrix(hueDeg))
                        ).asComposeRenderEffect()
                    }
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // 1. 外光晕（box-shadow 等效：金色 0 0 25px / 红色 0 20px 50px，
                //    环形分布——圆缘处最亮向外衰减，圆内部分被玻壳盖住）
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(LavaC1.copy(alpha = 0.45f), LavaC1.copy(alpha = 0.45f), Color.Transparent),
                        center = loaderC,
                        radius = r * 1.15f
                    ),
                    radius = r * 1.15f,
                    center = loaderC
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(LavaC2.copy(alpha = 0.45f), LavaC2.copy(alpha = 0.45f), Color.Transparent),
                        center = loaderC,
                        radius = r * 1.15f
                    ),
                    radius = r * 1.15f,
                    center = loaderC + Offset(0f, 8f * u)
                )
                // 2. 玻壳圆盘（::before：半透明渐变体）
                drawCircle(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFBF47).copy(alpha = 0.25f), Color(0xFFBE4A1D).copy(alpha = 0.5f)),
                        startY = loaderC.y - r,
                        endY = loaderC.y + r
                    ),
                    radius = r,
                    center = loaderC
                )
                // 3. inset 内阴影环：上金下红 10u 软环
                drawArc(
                    brush = Brush.verticalGradient(
                        listOf(LavaC1.copy(alpha = 0.5f), Color.Transparent, LavaC2.copy(alpha = 0.5f)),
                        startY = loaderC.y - r,
                        endY = loaderC.y + r
                    ),
                    startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = loaderC - Offset(45f * u, 45f * u),
                    size = Size(90f * u, 90f * u),
                    style = Stroke(width = 10f * u)
                )
                // 4. rim 描边：1px 上金下红
                drawArc(
                    color = LavaC1, startAngle = 180f, sweepAngle = 180f, useCenter = false,
                    topLeft = loaderC - Offset(r, r), size = Size(r * 2, r * 2),
                    style = Stroke(width = 1.2f * u, cap = StrokeCap.Round)
                )
                drawArc(
                    color = LavaC2, startAngle = 0f, sweepAngle = 180f, useCenter = false,
                    topLeft = loaderC - Offset(r, r), size = Size(r * 2, r * 2),
                    style = Stroke(width = 1.2f * u, cap = StrokeCap.Round)
                )
            }

            // 熔岩层（.loader-inner）：熔融滤镜 + overflow:hidden 圆形裁切。
            // 熔融层内熔岩必须用同一纯色：premultiplied 合成下 blur 的半透明边缘会变暗，
            // 异色熔岩交界处会显出暗斑；同色则融合完全干净。
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { renderEffect = gooey }
                        .clip(CircleShape)
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val circle = Path().apply {
                            addOval(Rect(loaderC.x - r, loaderC.y - r, loaderC.x + r, loaderC.y + r))
                        }
                        clipPath(circle) {
                            withTransform({ scale(0.85f, 0.85f, pivot = loaderC) }) {
                                LAVA_BLOBS.forEach { b ->
                                    rotate(
                                        degrees = spin * 360f * b.dir + b.phase,
                                        pivot = Offset((b.pivotX + 50f) * u, (b.pivotY + 50f) * u)
                                    ) {
                                        translate((b.left + 50f) * u, (b.top + 50f) * u) {
                                            drawRoundRect(
                                                color = LavaMass,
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
                // 清晰渐变熔岩层：盖在融合体上提供每颗熔岩的金→红渐变质感
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val circle = Path().apply {
                            addOval(Rect(loaderC.x - r, loaderC.y - r, loaderC.x + r, loaderC.y + r))
                        }
                        clipPath(circle) {
                            withTransform({ scale(0.85f, 0.85f, pivot = loaderC) }) {
                                LAVA_BLOBS.forEach { b ->
                                    rotate(
                                        degrees = spin * 360f * b.dir + b.phase,
                                        pivot = Offset((b.pivotX + 50f) * u, (b.pivotY + 50f) * u)
                                    ) {
                                        translate((b.left + 50f) * u, (b.top + 50f) * u) {
                                            drawRoundRect(
                                                brush = Brush.verticalGradient(
                                                    colorStops = arrayOf(0.3f to LavaC1, 0.7f to LavaC2),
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
            } else {
                // API < 31 退化：无滤镜，直接画渐变熔岩
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val circle = Path().apply {
                            addOval(Rect(loaderC.x - r, loaderC.y - r, loaderC.x + r, loaderC.y + r))
                        }
                        clipPath(circle) {
                            withTransform({ scale(0.85f, 0.85f, pivot = loaderC) }) {
                                LAVA_BLOBS.forEach { b ->
                                    rotate(
                                        degrees = spin * 360f * b.dir + b.phase,
                                        pivot = Offset((b.pivotX + 50f) * u, (b.pivotY + 50f) * u)
                                    ) {
                                        translate((b.left + 50f) * u, (b.top + 50f) * u) {
                                            drawRoundRect(
                                                brush = Brush.verticalGradient(
                                                    colorStops = arrayOf(0.3f to LavaC1, 0.7f to LavaC2),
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
}
