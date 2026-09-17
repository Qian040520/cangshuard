package com.cangshu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/**
 * 统一右下角新增按钮 —— Uiverse「kennyotsu-monochromia/tender-lizard-64」（MIT）主圆的 1:1 移植。
 *
 * 原版参照件（含逐条对齐要点）：
 *   galaxy/loaders/kennyotsu-monochromia_tender-lizard-64.html（本地，galaxy/ 不入库）
 * 浏览器基准图（本地，docs 的 -shots 目录不入库）：docs/放射菜单对齐-2026-09-17-shots/css-closed-*.png
 *
 * 只取主圆 `.circle` + `.svg` 两条规则；模版那 8 个 `.sub-circle` 放射子圆点按产品决定**不做**。
 *
 * 数值全部按 1 CSS px = 1 dp 直译（原素件已在浏览器实测取色核对）：
 *   .circle            60dp 白底圆 · box-shadow 0 6px 10px 0 rgba(0,0,0,.3) · transition .2s
 *   .circle:active     scale(.9) + box-shadow 0 2px 15px 0 rgba(0,0,0,.3)
 *   .circle:hover      底色 #F3F3F3 + box-shadow 0 8px 15px 0 rgba(0,0,0,.3)
 *   .svg               30dp 见方，静止 rotate(180deg)，transition .5s
 *   filter:brightness(50%)  内嵌 PNG 是纯白 + 号蒙版，压暗后实测 #808080
 *
 * :active 与 :hover 同特异性、:hover 写在后面，所以鼠标按住不放时阴影取 :hover 那条、
 * 缩放仍取 :active 那条 —— 下面 targetShadow* 的分支顺序就是照这个优先级来的。
 *
 * 与模版的差异（有意）：
 * - 触摸端没有 :hover，所以真机上只会走 rest / :active 两态；:hover 分支留给鼠标/触控板。
 * - 去掉了 Material FAB 的水波纹（模版没有），按压反馈就是 scale 0.9。
 * - box-shadow 用 [drawEdgeShadow] 按高斯解析式画，而不是 Modifier.shadow(elevation) ——
 *   后者是"海拔"模型，偏移与扩散都和 CSS 的 (0, 6px, 10px) 对不上。
 * - 阴影要溢出到 60dp 之外（最远 68dp），所以画布是 140dp 的 [requiredSize]，
 *   布局与点击区域仍是 60dp，不影响 Scaffold 给内容留白。
 * - 直径按 1px=1dp 直译成 60dp（原 App 是 Material 的 56dp）。
 * - 原模版的 8 个 .sub-circle 放射子圆点按产品决定不做，所以 :checked 那组规则
 *   （子圆展开、+ 号转成 ×）也没有对应实现；图标静止角仍按模版写成 180°。
 */
@Composable
fun CangshuFab(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()

    // 1u = 1 CSS px = 1 dp
    val u = with(LocalDensity.current) { 1.dp.toPx() }
    val spec = FabSpec(u)
    val fabLabel = contentDescription

    val scale by animateFloatAsState(
        targetValue = if (pressed) FAB_ACTIVE_SCALE else 1f,
        animationSpec = tween(FAB_TRANSITION_MS, easing = CssEase),
        label = "fabScale"
    )
    val shadowOy by animateFloatAsState(
        targetValue = when {
            hovered -> FAB_HOVER_SHADOW.oy
            pressed -> FAB_ACTIVE_SHADOW.oy
            else -> FAB_REST_SHADOW.oy
        },
        animationSpec = tween(FAB_TRANSITION_MS, easing = CssEase),
        label = "fabShadowOffsetY"
    )
    val shadowSigma by animateFloatAsState(
        targetValue = when {
            hovered -> FAB_HOVER_SHADOW.sigma
            pressed -> FAB_ACTIVE_SHADOW.sigma
            else -> FAB_REST_SHADOW.sigma
        },
        animationSpec = tween(FAB_TRANSITION_MS, easing = CssEase),
        label = "fabShadowSigma"
    )
    val background by animateColorAsState(
        targetValue = if (hovered) FAB_HOVER_BG else FAB_BG,
        animationSpec = tween(FAB_TRANSITION_MS, easing = CssEase),
        label = "fabBackground"
    )

    Box(
        modifier = modifier
            .size(FAB_SIZE.dp)
            .scale(scale),
        contentAlignment = Alignment.Center
    ) {
        /* 注意 clip 不能挂在根 Box 上：它会连带把 60dp 之外的 box-shadow 一起裁掉
           （首版就是这么丢的阴影）。点击层单独用一个透明子 Box 承担。 */
        Canvas(Modifier.requiredSize(FAB_CANVAS.dp)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            // ① box-shadow：圆的高斯扩散，裁到圆外（CSS 外阴影不画进自身边框盒）
            drawEdgeShadow(
                shadowCenter = Offset(c.x, c.y + shadowOy * u),
                radius = spec.radius,
                sigma = shadowSigma * u,
                color = FAB_SHADOW_COLOR,
                clip = annulusPath(c, spec.radius, size.width),
                outset = true
            )
            // ② 主圆底色
            drawCircle(color = background, radius = spec.radius, center = c)
            // ③ + 号：静止态 rotate(180deg)，对对称的加号等价于不转，但保留数值以便日后接 :checked
            rotate(FAB_GLYPH_REST_ROTATION, pivot = c) {
                drawBar(Rect(c.x - spec.armH / 2f, c.y - spec.armT / 2f, c.x + spec.armH / 2f, c.y + spec.armT / 2f))
                drawBar(Rect(c.x - spec.armT / 2f, c.y - spec.armV / 2f, c.x + spec.armT / 2f, c.y + spec.armV / 2f))
            }
        }
        // ④ 点击层：border-radius:50% 在 CSS 里同时裁掉点击区域，所以这里 clip 成圆
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .semantics {
                    /* fabLabel 是外部局部变量：直接写 contentDescription 会解析到
                       SemanticsPropertyReceiver 自己的属性，变成自引用 */
                    this.contentDescription = fabLabel
                    role = Role.Button
                }
        )
    }
}

/** CSS box-shadow 的 (oy, blur) 对；σ = blur/2 与 CSS 规范一致 */
private data class CssShadow(val oy: Float, val sigma: Float)

private class FabSpec(val u: Float) {
    val radius = FAB_SIZE / 2f * u
    /* 内嵌 PNG 实测：48 视框内横臂 x7..39、竖臂 y6..39、臂厚 6 → 按 .svg 30dp/48 缩放。
       原图这个 + 的中心在 (23, 22.5) 而非视框正中 (24, 24)，偏左上不到 1px，
       是手工位图的毛边，这里按居中处理。 */
    val armH = 33f * FAB_GLYPH_SCALE * u
    val armV = 34f * FAB_GLYPH_SCALE * u
    val armT = 6f * FAB_GLYPH_SCALE * u
}

/** 按 Rect 画实心条（避开 DrawScope.drawRect 多重载的歧义） */
private fun DrawScope.drawBar(r: Rect, color: Color = FAB_GLYPH_COLOR) =
    drawRect(color, topLeft = Offset(r.left, r.top), size = Size(r.width, r.height))

private const val FAB_SIZE = 60f                 // .circle 60px
private const val FAB_CANVAS = 140f              // 容纳最远 68u 的阴影溢出
private const val FAB_GLYPH_SIZE = 30f           // .svg 30px
private const val FAB_GLYPH_SCALE = FAB_GLYPH_SIZE / 48f
private const val FAB_GLYPH_REST_ROTATION = 180f // transform: rotate(180deg)
private const val FAB_TRANSITION_MS = 200        // transition: 0.2s
private const val FAB_ACTIVE_SCALE = 0.9f        // :active / :checked → scale(.9)

private val FAB_BG = Color(0xFFFFFFFF)                   // --white
private val FAB_HOVER_BG = Color(0xFFF3F3F3)             // --af-white
private val FAB_SHADOW_COLOR = Color(0x4D000000)         // rgba(0,0,0,.3)
private val FAB_GLYPH_COLOR = Color.White.brightness(0.5f) // 纯白 PNG × brightness(50%) = #808080

private val FAB_REST_SHADOW = CssShadow(oy = 6f, sigma = 5f)    // 0 6px 10px
private val FAB_ACTIVE_SHADOW = CssShadow(oy = 2f, sigma = 7.5f) // 0 2px 15px
private val FAB_HOVER_SHADOW = CssShadow(oy = 8f, sigma = 7.5f)  // 0 8px 15px
