package com.cangshu.ui.components
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.DarkSystemBackground
import com.cangshu.ui.theme.LocalIsDark
import com.cangshu.ui.theme.PageBackground
import com.cangshu.ui.theme.textL1
/**
 * 浮动标签搜索框 —— Uiverse「Li-Deheng/stupid-jellyfish-61」（MIT）的 1:1 Compose 移植。
 *
 * 原版参照件：galaxy/loaders/li-deheng_stupid-jellyfish-61.html（本地，不入库）
 * 浏览器基准：docs/藏书搜索栏-2026-09-17-shots/css-states.png（本地）
 *
 * 数值全部来自浏览器 getBoundingClientRect 实测（1 CSS px = 1 dp）：
 *   .input        267×54（200 内容 + 16/48 内边距 + 1.5 边框）· 圆角 80 · 透明底
 *                 边框 1.5dp #9e9e9e → 聚焦/:valid 时 #1a73e8
 *   .enter-label  静止：文字盒左上 (15,16)，无底，#9e9e9e，14sp
 *                 浮起：scale(.8) + translateY(-50%) → 盒 -10.2..+10.2，正好骑在边框线上，
 *                       底 #1a73e8 药丸（padding .2em .6em = 2.8/8.4dp，圆角 20dp），字色 #ccc
 *   .btn-box      27×27（2em）· top -1em = -14dp（骑在胶囊上沿之外）→ **已按产品决定删除**
 *                 静止 right:80% + opacity 0 → 聚焦 right:10% + opacity 1
 *                 进入 150ms 无延迟；离开 150ms 但 right/opacity 延迟 300ms
 *   .btn-search   2em 圆底 #1a73e8、整体再下移 2.5px；放大镜 12×12 摆在 25%/25%，#ccc
 *                 放大镜里那个实心圆是**镜片填充**，只在 :hover 时变透明
 *   .btn-box-x    27×27 · top +14dp · right 18.7dp（7%）
 *                 静止 rotate(-90°) scale(.1) opacity 0 → 聚焦 rotate(0) scale(1) opacity 1
 *   --transition  150ms cubic-bezier(.4,0,.2,1)（Material standard）
 *
 * 与模版的差异（有意）：
 * - 输入文字色模版是 #f5f5f5，那是给深色页面用的；这里跟随主题，否则浅色下打出来的字看不见。
 *   其余（边框灰、标签灰、聚焦蓝、清除键灰、药丸蓝）全部照模版。
 * - 模版固定 200px 宽是桌面布局，这里宽度交给调用方（藏书顶栏里是通栏）。
 * - 标签的 chip 内边距在两个状态下常驻（模版只在浮起时才有），用位移补偿，
 *   这样两态的文字落点都和模版一致，又不用在动画中途改布局。
 * - 按产品决定去掉两处 #1a73e8 蓝：浮起标签的蓝色药丸底改成与页面同色的遮罩（仍要把穿过文字的
 /   边框线切掉，否则线条从标签中间穿过）；骑在上沿的圆形搜索键连带滑入动效整个删除。
 /   聚焦时胶囊边框仍变蓝。
 */

@Composable
fun LabelSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Search",
    onSearchClick: () -> Unit = {},
    onClearClick: () -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    val active = focused || value.isNotEmpty()          // 模版的 :focus / :valid（input 带 required）
     // 统一按 dp 参与偏移计算（模版 1px = 1dp）
    val borderColor by animateColorAsState(
        if (active) ACCENT else DEFAULT_GRAY, tween(FIELD_TRANSITION_MS, easing = CssStandard), label = "searchBorder"
    )
    val labelTop by animateFloatAsState(
        if (active) LABEL_FLOAT_TOP else LABEL_REST_TOP, tween(FIELD_TRANSITION_MS, easing = CssStandard), label = "labelTop"
    )
    val labelScale by animateFloatAsState(
        if (active) 0.8f else 1f, tween(FIELD_TRANSITION_MS, easing = CssStandard), label = "labelScale"
    )
    // 模版浮起时用 #1a73e8 药丸底把边框线遮住；按产品决定去掉蓝色药丸，
    // 改成与页面同色的遮罩——不显色但仍把穿过文字的边框线切掉。
    val labelMask = if (LocalIsDark.current) DarkSystemBackground else PageBackground
    val labelChipBg by animateColorAsState(
        if (active) labelMask else Color.Transparent, tween(FIELD_TRANSITION_MS, easing = CssStandard), label = "labelChip"
    )
    val clearSpec = tween<Float>(FIELD_TRANSITION_MS, easing = CssStandard)
    val clearSpin by animateFloatAsState(if (active) 0f else -90f, clearSpec, label = "clearSpin")
    val clearScale by animateFloatAsState(if (active) 1f else 0.1f, clearSpec, label = "clearScale")
    val clearAlpha by animateFloatAsState(if (active) 1f else 0f, clearSpec, label = "clearAlpha")

    Box(
        modifier
            .height(FIELD_HEIGHT.dp)
    ) {
        // ① 胶囊边框
        Canvas(Modifier.matchParentSize()) {
            val stroke = FIELD_BORDER.dp.toPx()
            drawRoundRect(
                color = borderColor,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                cornerRadius = CornerRadius((size.height - stroke) / 2f),
                style = Stroke(width = stroke)
            )
        }

        // ② 输入：左 16dp、右 48dp 内边距（给两颗键留位），字号 16sp
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = PAD_START.dp, end = PAD_END.dp)
                .onFocusChanged { focused = it.isFocused },
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, color = textL1()),
            cursorBrush = SolidColor(ACCENT),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchClick() })
        )

        // ③ 浮动标签
        Box(
            Modifier
                .offset(x = (LABEL_LEFT - CHIP_PAD_H).dp, y = labelTop.dp)
                .graphicsLayer { scaleX = labelScale; scaleY = labelScale }
        ) {
            Box(
                Modifier
                    .background(labelChipBg, CircleShape)
                    .padding(horizontal = CHIP_PAD_H.dp, vertical = CHIP_PAD_V.dp)
            ) {
                Text(label, style = TextStyle(fontSize = 14.sp, color = DEFAULT_GRAY))
            }
        }

        // ④ 清除键：胶囊内右侧，rotate(-90°) scale(.1) → 0° / 1
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(y = CLEAR_TOP.dp)
                .offset(x = (-CLEAR_RIGHT).dp)
                .alpha(clearAlpha)
                .size(BTN.dp)
                .graphicsLayer { rotationZ = clearSpin; scaleX = clearScale; scaleY = clearScale }
                .clickableNoRipple(onClearClick),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(CLEAR_GLYPH.dp)) { drawClearGlyph() }
        }
    }
}

private fun DrawScope.drawClearGlyph() {
    val s = CLEAR_SCALE * density
    translate(left = (size.width - 384f * s) / 2f, top = (size.height - 512f * s) / 2f) {
        scale(s, pivot = Offset.Zero) { drawPath(CLEAR_PATH, DEFAULT_GRAY) }
    }
}

@Composable
private fun Modifier.clickableNoRipple(
    onClick: () -> Unit,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }
): Modifier = this.clickable(
    interactionSource = interactionSource,
    indication = null,
    onClick = onClick
)

// ---- 模版实测数值（1 CSS px = 1 dp）----
private const val FIELD_HEIGHT = 54f
private const val FIELD_BORDER = 1.5f
private const val PAD_START = 16f
private const val PAD_END = 48f
private const val LABEL_LEFT = 15f
private const val CHIP_PAD_H = 8.4f
private const val CHIP_PAD_V = 2.8f
private const val CLEAR_TOP = 14f               // .btn-box-x top:1em
private const val CLEAR_RIGHT = 18.7f           // right:7%
private const val CLEAR_GLYPH = 15f
private const val BTN = 27f                     // 2em @14px
private const val FIELD_TRANSITION_MS = 150     // --transition

/* 静止：文字落点 y=16 → chip 顶 = 16 - 2.8；浮起：盒中心压在边框上 = -(20 + 2·2.8)/2 */
private const val LABEL_REST_TOP = 16f - 2.8f
private const val LABEL_FLOAT_TOP = -(20f + 2f * 2.8f) / 2f

private val DEFAULT_GRAY = Color(0xFF9E9E9E)    // --default-color

private val ACCENT = Color(0xFF1A73E8)          // --color-active

private const val CLEAR_SCALE = 15f / 512f

private val CLEAR_PATH: Path = PathParser().parsePathString(
    "M342.6 150.6c12.5-12.5 12.5-32.8 0-45.3s-32.8-12.5-45.3 0L192 210.7 86.6 105.4c-12.5-12.5-32.8-12.5-45.3 0s-12.5 32.8 0 45.3L146.7 256 41.4 361.4c-12.5 12.5-12.5 32.8 0 45.3s32.8 12.5 45.3 0L192 301.3 297.4 406.6c12.5 12.5 32.8 12.5 45.3 0s12.5-32.8 0-45.3L237.3 256 342.6 150.6z"
).toPath()
