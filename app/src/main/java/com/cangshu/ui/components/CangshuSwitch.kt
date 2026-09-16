package com.cangshu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * iOS 风格拨动开关 — 规格移植自 Uiverse.io「sabin-koju/spicy-robin-42」（MIT）
 *
 * - 轨道 52×30dp：关 = #DADADA（描边 #C9C9C9）/ 开 = #5DCA3E（按压 #459F2C）
 * - 白色圆钮 24dp 带柔和投影；按住时拉宽到 28dp（关 = 向右拉伸、开 = 向左拉伸，锚定边不动）
 * - 回弹弹簧 cubic-bezier(0.175, 0.885, 0.32, 1.175) ≈ spring(dampingRatio 0.55)
 * - 禁用：整体 50% 透明、圆钮 #F8F8F8
 */
private val SwitchTrackOff = Color(0xFFDADADA)
private val SwitchTrackOffBorder = Color(0xFFC9C9C9)
private val SwitchTrackOn = Color(0xFF5DCA3E)
private val SwitchTrackOnPressed = Color(0xFF459F2C)
private val SwitchThumbDisabled = Color(0xFFF8F8F8)

private val SwitchTrackW: Dp = 52.dp
private val SwitchTrackH: Dp = 30.dp
private val SwitchPad: Dp = 2.dp
private val SwitchThumb: Dp = 24.dp

@Composable
fun CangshuSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    // 圆钮宽度：按住时拉宽（1.5rem → 1.75rem）
    val thumbW by animateDpAsState(
        targetValue = if (pressed && enabled) 28.dp else SwitchThumb,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 600f),
        label = "switchThumbW"
    )
    // 位移：关 = 左缘锚定；开 = 右缘贴轨道右内缘（拉伸自然向左，对齐 CSS margin-left:-0.5rem）
    val thumbX by animateDpAsState(
        targetValue = if (checked) SwitchTrackW - SwitchPad - thumbW else SwitchPad,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "switchThumbX"
    )
    val trackColor by animateColorAsState(
        targetValue = when {
            checked && pressed && enabled -> SwitchTrackOnPressed
            checked -> SwitchTrackOn
            else -> SwitchTrackOff
        },
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 800f),
        label = "switchTrackColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) trackColor else SwitchTrackOffBorder,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 800f),
        label = "switchBorderColor"
    )

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .width(SwitchTrackW)
            .height(SwitchTrackH)
            .clip(RoundedCornerShape(50))
            .background(trackColor)
            .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = thumbX)
                .size(width = thumbW, height = SwitchThumb)
                .shadow(3.dp, CircleShape, clip = false)
                .clip(CircleShape)
                .background(if (enabled) Color.White else SwitchThumbDisabled)
        )
    }
}
