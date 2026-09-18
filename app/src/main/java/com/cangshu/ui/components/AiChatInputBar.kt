package com.cangshu.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp

/**
 * AI 聊天输入栏 —— Uiverse「julian_3504/gentle-ladybug-19」（MIT）的 1:1 Compose 移植。
 *
 * 原版参照件（含逐条对齐要点）：galaxy/loaders/julian_3504_gentle-ladybug-19.html（本地，不入库）
 * 浏览器基准图与取色：docs/AI输入框-2026-09-17-shots/（本地）
 *
 * 盒模型（1 CSS px = 1 dp，数值已在浏览器 computed style 实测核对）：
 *   .input-wrapper  胶囊 · padding 10 · gap 10 · 高 70（= 10 + 50 按钮 + 10）
 *                   底色 #333 + 一条 45° 窄高光带（#373737，只比底色亮 4/255）
 *                   background-size 500% → 渐变图宽 5 倍，3s ease-in-out 让
 *                   background-position-x 从 right 滑到 left，带子斜着扫过胶囊
 *                   box-shadow 0 0 0 4px #444, 0 0 0 10px rgba(192,0,255,.1)
 *                     → 两条无模糊同心硬边环：0..4dp 实灰、4..10dp 半透紫（实测 68,68,68 / 48,33,55）
 *   .stars          24dp 三颗星芒（16 viewBox），padding 0 10；逐颗 pulse 3s，延迟 0/1/2s
 *   .input          透明底白字 14px，padding 12 0；桌面固定 350px → 手机上通栏自适应
 *   .submit-btn     50dp 圆 · linear-gradient(45deg, blue, purple) = #0000FF → #800080
 *                     hover 纸飞机右移 5dp；active 右移 30dp 并淡出（0.3s），
 *                     同时 24dp 白环 spinner 淡入并以 1s linear 旋转（transform 保留 scale .8）
 *
 * 与模版的差异（有意，都已量化或注明）：
 * - 模版是纯深色件，这里不跟随主题：浅色主题下同样是深灰胶囊白字（产品决定）。
 * - 宽度 350px 是桌面布局，这里通栏自适应。
 * - spinner 模版挂在 :active 上，触摸端按完即失；这里改由 [thinking] 驱动，
 *   否则"请求中"永远看不到。纸飞机飞出的 :active 态同样并入 thinking。
 * - 空输入时按钮不可点（模版没有 disabled 态，但触摸端点了没反应更糟）。
 * - SVG 元素的 `transform-origin: center` 在浏览器里按 transform-box:view-box 取值，
 *   即三颗星都绕 16×16 的正中缩放、而不是各自的中心，这里照此实现。
 */
@Composable
fun AiChatInputBar(
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    thinking: Boolean,
    modifier: Modifier = Modifier,
    placeholder: String = "How can I help you today?"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()

    val sweepClock = rememberInfiniteTransition(label = "inputSweep").animateFloat(
        0f, 1f, infiniteRepeatable(tween(SWEEP_PERIOD_MS, easing = LinearEasing)), label = "sweepP"
    )
    val pulseClock = rememberInfiniteTransition(label = "starPulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(PULSE_PERIOD_MS, easing = LinearEasing)), label = "pulseP"
    )
    val spinClock = rememberInfiniteTransition(label = "btnSpin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(SPIN_PERIOD_MS, easing = LinearEasing)), label = "spinDeg"
    )

    val busy = thinking || pressed
    val planeShift by animateDpAsState(
        targetValue = when {
            busy -> PLANE_FLY_SHIFT
            hovered -> PLANE_HOVER_SHIFT
            else -> 0.dp
        },
        animationSpec = tween(PLANE_TRANSITION_MS, easing = CssEase),
        label = "planeShift"
    )
    val planeAlpha by animateFloatAsState(
        targetValue = if (busy) 0f else 1f,
        animationSpec = tween(PLANE_TRANSITION_MS, easing = CssEase),
        label = "planeAlpha"
    )
    val loaderAlpha by animateFloatAsState(
        targetValue = if (thinking) 1f else 0f,
        animationSpec = tween(LOADER_FADE_MS, easing = CssEase),
        label = "loaderAlpha"
    )

    Box(modifier.fillMaxWidth()) {
        // ① 胶囊底 + 扫光带 + 两层外环（box-shadow 画在元素之外，所以整块背景一起画）
        Canvas(Modifier.matchParentSize()) {
            drawWrapperChrome(CssEaseInOut.transform(sweepClock.value))
        }
        // ② 内容：先留 10dp 给外环（画在胶囊之外），再留 10dp 是胶囊自己的 padding
        Row(
            modifier = Modifier.padding(RING_BAND + PILL_PADDING),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Stars(pulseClock.value)
            Box(Modifier.size(INPUT_GAP))
            BasicTextField(
                value = input,
                onValueChange = onInput,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(max = MAX_INPUT_HEIGHT),
                textStyle = TextStyle(color = INPUT_TEXT, fontSize = 14.sp, lineHeight = 16.sp),
                cursorBrush = SolidColor(INPUT_TEXT),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (input.isNotBlank()) onSend() }),
                decorationBox = { inner ->
                    Box(Modifier.padding(vertical = INPUT_VERTICAL_PADDING)) {
                        if (input.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = TextStyle(color = PLACEHOLDER, fontSize = 14.sp, lineHeight = 16.sp)
                            )
                        }
                        inner()
                    }
                }
            )
            Box(Modifier.size(INPUT_GAP))
            // 发送键：40dp 纯主蓝圆 + 白色纸飞机；输入为空时灰底不可点。
            // 原来是 50dp 的 #0000FF→#800080 线性渐变（模版原色），与全 App 蓝色主题不搭。
            val canSend = input.isNotBlank() && !thinking
            Box(
                modifier = Modifier
                    .size(BTN_SIZE)
                    .clip(CircleShape)
                    .background(if (canSend) BTN_BLUE else BTN_DISABLED)
                    .clickable(
                        enabled = canSend,
                        onClick = onSend
                    )
                    .semantics {
                        contentDescription = "发送"
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center
            ) {
                // 纸飞机：hover / 请求中沿 X 平移并淡出，只作用在它身上
                Canvas(Modifier.size(ICON_SIZE).offset(x = planeShift)) {
                    if (planeAlpha > 0.001f) {
                        scale(ICON_SCALE * density, pivot = Offset.Zero) {
                            drawPath(PAPER_PLANE, PLANE_WHITE, alpha = planeAlpha)
                        }
                    }
                }
                Canvas(Modifier.size(ICON_SIZE)) {
                    if (loaderAlpha > 0.001f) {
                        rotate(spinClock.value, pivot = center) {
                            scale(LOADER_SCALE, pivot = center) {
                                val stroke = LOADER_STROKE.toPx()
                                val r = (size.width - stroke) / 2f
                                drawCircle(
                                    color = LOADER_TRACK,
                                    alpha = LOADER_TRACK.alpha * loaderAlpha,
                                    radius = r, center = center,
                                    style = Stroke(width = stroke)
                                )
                                // border-top-color: white → 圆环顶部 90° 弧
                                drawArc(
                                    color = Color.White,
                                    alpha = loaderAlpha,
                                    startAngle = -135f, sweepAngle = 90f, useCenter = false,
                                    topLeft = Offset(center.x - r, center.y - r),
                                    size = Size(r * 2f, r * 2f),
                                    style = Stroke(width = stroke)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 两层外环 + 胶囊底 + 45° 扫光带 */
private fun DrawScope.drawWrapperChrome(sweepPhase: Float) {
    val band = RING_BAND.toPx()
    val solid = RING_SOLID.toPx()
    val pill = Rect(band, band, size.width - band, size.height - band)
    val radius = pill.height / 2f

    // CSS 里靠后的阴影在下方：紫环的 spread 是 10dp（0..10dp 整条都归它画），
    // 先画它、再让 0..4dp 的实灰环盖上去，可见部分才是 4..10dp。
    val purpleWidth = band
    drawRoundRect(
        color = RING_PURPLE,
        topLeft = Offset(pill.left - purpleWidth / 2f, pill.top - purpleWidth / 2f),
        size = Size(pill.width + purpleWidth, pill.height + purpleWidth),
        cornerRadius = CornerRadius(radius + purpleWidth / 2f),
        style = Stroke(width = purpleWidth)
    )
    drawRoundRect(
        color = RING_SOLID_COLOR,
        topLeft = Offset(pill.left - solid / 2f, pill.top - solid / 2f),
        size = Size(pill.width + solid, pill.height + solid),
        cornerRadius = CornerRadius(radius + solid / 2f),
        style = Stroke(width = solid)
    )
    // background-size:500% → 渐变图宽 5 倍；position-x 从 right(图右对齐盒右) 滑到 left(图左对齐盒左)。
    // 底色与非高光区都是 #333，所以胶囊底和扫光带是同一次绘制——用圆角矩形画，
    // 才不会从方形 clip 的圆角处漏出底色（首版就是这么漏出两个方角的）。
    val imgW = pill.width * SWEEP_SIZE
    val imageLeft = pill.right - imgW + sweepPhase * (imgW - pill.width)
    val imgCx = imageLeft + imgW / 2f
    val imgCy = pill.top + pill.height / 2f
    // CSS 45deg：渐变线指向右上；线长 = (5W + H)·sin45·… 在 5:1 的图里按规范取 (5W+H)/√2
    val axisHalf = (imgW + pill.height) / 2f * 0.7071f
    val dx = axisHalf * 0.7071f
    val dy = axisHalf * 0.7071f
    drawRoundRect(
        brush = Brush.linearGradient(
            colorStops = SWEEP_STOPS,
            start = Offset(imgCx - dx, imgCy + dy),
            end = Offset(imgCx + dx, imgCy - dy)
        ),
        topLeft = Offset(pill.left, pill.top),
        size = Size(pill.width, pill.height),
        cornerRadius = CornerRadius(radius)
    )
}

/** 三颗星芒：pulse 3s infinite，逐颗延迟 0/1/2s；绕 16×16 的正中缩放 */
@Composable
private fun Stars(p: Float) {
    Box(
        Modifier
            .size(STARS_BOX)
            .drawBehind {
                STAR_PATHS.forEachIndexed { i, path ->
                    val local = ((p - i / 3f) % 1f + 1f) % 1f
                    val k = pulseFactor(local)
                    val alpha = 1f - 0.2f * ((k - 1f) / 0.2f)
                    scale(k, pivot = center) {
                        scale(STAR_SCALE * density, pivot = Offset.Zero) {
                            drawPath(path, STAR_WHITE, alpha = alpha)
                        }
                    }
                }
            }
    ) {}
}

/** @keyframes pulse：0%→16.66%→33.33% 为 scale 1→1.2→1 + opacity 1→.8→1，后 2/3 保持 */
private fun pulseFactor(p: Float): Float {
    val up = 1f / 6f
    val down = 1f / 3f
    return when {
        p < up -> 1f + 0.2f * CssEase.transform(p / up)
        p < down -> 1.2f - 0.2f * CssEase.transform((p - up) / (down - up))
        else -> 1f
    }
}

// ---- 模版数值（1 CSS px = 1 dp）----
private val PILL_PADDING = 10.dp
private val RING_SOLID = 4.dp
private val RING_BAND = 10.dp
private val INPUT_GAP = 10.dp
private val INPUT_VERTICAL_PADDING = 12.dp
private val MAX_INPUT_HEIGHT = 96.dp
private val STARS_BOX = 44.dp          // 24 图标 + 左右各 10 padding
/* viewBox 16 → 24dp。DrawScope.scale 是像素倍率，所以绘制时还要再乘 density，
   只按 dp 比例缩会把图标缩小 density 倍（首版的星芒就是这么变小的）。 */
private const val STAR_SCALE = 24f / 16f
private val BTN_SIZE = 40.dp             // 原 50dp（模版值），收一档与 40dp 头像/输入行同高
private val ICON_SIZE = 24.dp
private const val ICON_SCALE = 24f / 256f
private val LOADER_STROKE = 3.dp
private const val LOADER_SCALE = 0.8f
private val PLANE_HOVER_SHIFT = 5.dp
private val PLANE_FLY_SHIFT = 30.dp
private const val PLANE_TRANSITION_MS = 300
private const val LOADER_FADE_MS = 300
private const val SWEEP_SIZE = 5f
private const val SWEEP_PERIOD_MS = 3000
private const val PULSE_PERIOD_MS = 3000
private const val SPIN_PERIOD_MS = 1000

private val PILL_BASE = Color(0xFF333333)
private val PILL_HILITE = Color(0xFF373737)
private val RING_SOLID_COLOR = Color(0xFF444444)
private val RING_PURPLE = Color(0x1AC000FF)
private val INPUT_TEXT = Color.White
private val PLACEHOLDER = Color(0x8CFFFFFF)
private val STAR_WHITE = Color.White
private val BTN_BLUE = Color(0xFF007AFF)   // 全 App 主蓝（原模版是 #0000FF→#800080 渐变）
private val BTN_DISABLED = Color(0xFF8E8E93) // 输入为空：灰底不可点
private val PLANE_WHITE = Color.White
private val LOADER_TRACK = Color(0x4DFFFFFF)

/** linear-gradient(45deg,#333,#333 29%,#373737 30%,#373737 34%,#333 35%,#333) */
private val SWEEP_STOPS = arrayOf(
    0f to PILL_BASE, 0.29f to PILL_BASE,
    0.30f to PILL_HILITE, 0.34f to PILL_HILITE,
    0.35f to PILL_BASE, 1f to PILL_BASE
)

private val STAR_PATHS: List<Path> = listOf(
    "M7.657 6.247c.11-.33.576-.33.686 0l.645 1.937a2.89 2.89 0 0 0 1.829 1.828l1.936.645c.33.11.33.576 0 .686l-1.937.645a2.89 2.89 0 0 0-1.828 1.829l-.645 1.936a.361.361 0 0 1-.686 0l-.645-1.937a2.89 2.89 0 0 0-1.828-1.828l-1.937-.645a.361.361 0 0 1 0-.686l1.937-.645a2.89 2.89 0 0 0 1.828-1.828l.645-1.937z",
    "M3.794 1.148a.217.217 0 0 1 .412 0l.387 1.162c.173.518.579.924 1.097 1.097l1.162.387a.217.217 0 0 1 0 .412l-1.162.387A1.734 1.734 0 0 0 4.593 5.69l-.387 1.162a.217.217 0 0 1-.412 0L3.407 5.69A1.734 1.734 0 0 0 2.31 4.593l-1.162-.387a.217.217 0 0 1 0-.412l1.162-.387A1.734 1.734 0 0 0 3.407 2.31l.387-1.162z",
    "M10.863.099a.145.145 0 0 1 .274 0l.258.774c.115.346.386.617.732.732l.774.258a.145.145 0 0 1 0 .274l-.774.258a1.156 1.156 0 0 0-.732.732l-.258.774a.145.145 0 0 1-.274 0l-.258-.774a1.156 1.156 0 0 0-.732-.732L9.1 2.137a.145.145 0 0 1 0-.274l.774-.258c.346-.115.617-.386.732-.732L10.863.1z"
).map { PathParser().parsePathString(it).toPath() }

/** 256 viewBox 的纸飞机，绘制时按 [ICON_SCALE] 缩到 24dp */
private val PAPER_PLANE: Path = PathParser().parsePathString(
    "M231.626,128a16.015,16.015,0,0,1-8.18262,13.96094L54.53027,236.55273a15.87654,15.87654,0,0,1-18.14648-1.74023,15.87132,15.87132,0,0,1-4.74024-17.60156L60.64746,136H136a8,8,0,0,0,0-16H60.64746L31.64355,38.78906A16.00042,16.00042,0,0,1,54.5293,19.44727l168.915,94.59179A16.01613,16.01613,0,0,1,231.626,128Z"
).toPath()
