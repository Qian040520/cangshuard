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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * AI 熔岩灯 — 规格移植自 Uiverse「david_7366/tall-turkey-48」（MIT），去除外层玻璃圆框：
 * 只保留熔岩本体 —— 6 个金橙渐变椭圆绕轴正/反向旋转、blur+alpha 阈值熔融融合、
 * hue-rotate 色相流转，无玻壳圆盘、无描边、无光晕环。
 *
 * - 熔融滤镜（API 31+ RenderEffect）：blur(5u) → alpha 阈值（22a - 9）
 * - 运动范围按 0.85 收缩，熔岩团不越出图标区域
 * - API < 31 自动退化为无滤镜的清晰熔岩
 */
private val LavaC1 = Color(0xFFFFBF48)
private val LavaC2 = Color(0xFFBE4A1D)

/** 设计空间 100×100：w/h、left/top、旋转轴心、方向（-1 反向）、相位（负 delay 折算） */
private class LavaBlob(
    val w: Float, val h: Float, val left: Float, val top: Float,
    val pivotX: Float, val pivotY: Float, val dir: Float, val phase: Float
)

private val LAVA_BLOBS = listOf(
    LavaBlob(44f, 44f, 28f, 12f, 50f, 69.2f, -1f, 0f),
    LavaBlob(40f, 40f, 30f, 18f, 50f, 6f, 1f, 120f),
    LavaBlob(30f, 30f, 35f, 28f, 26f, 25f, -1f, 0f),
    LavaBlob(28f, 28f, 36f, 30f, 27.6f, 27.2f, -1f, 180f),
    LavaBlob(30f, 30f, 35f, 28f, 74f, 25f, 1f, 0f),
    LavaBlob(28f, 28f, 36f, 30f, 72.4f, 27.2f, 1f, 240f)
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
    val u = with(LocalDensity.current) { size.toPx() } / 100f

    // 主体旋转（2s/圈，线性无限）
    val spin by rememberInfiniteTransition(label = "lavaSpin").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)),
        label = "lavaSpinT"
    )
    // 整体色相流转：0 → -90° → 0（6s，对应 CSS colorize 关键帧）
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

    // 色相流转层留 1.4× 空间：blur 外扩 + 旋转熔岩不触碰图层 bounds（图层按 bounds 栅格化，
    // 超界绘制会被矩形裁掉——上一版"方块熔岩"的根源）
    Box(modifier.size(size * 1.4f), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size * 1.4f)
                .graphicsLayer {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hueDeg != 0f) {
                        renderEffect = AndroidRenderEffect.createColorFilterEffect(
                            android.graphics.ColorMatrixColorFilter(hueRotateMatrix(hueDeg))
                        ).asComposeRenderEffect()
                    }
                }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) renderEffect = gooey
                    }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    // 运动范围收缩 0.85：熔岩团始终围绕中心，不散出图标区域
                    withTransform({ scale(0.85f, 0.85f, pivot = center) }) {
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
