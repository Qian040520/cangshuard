package com.cangshu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.SystemGreen
import com.cangshu.ui.theme.trackColor

/**
 * iOS 风格开关 — 翻译自 Uiverse.io「iOS Switch」(zanina-yassine)
 *
 * 规格：轨道 51×31dp rFull · 关 = track 灰 / 开 = 系统绿 #34C759
 * 圆钮 27dp 纯白带 2dp 柔影 · 位置与颜色 200ms EaseOut（与 CSS 0.2s ease-out 对齐）
 * 按压时圆钮横向拉伸 1dp（iOS 原生手感）
 */
@Composable
fun CangshuSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val trackColor by animateColorAsState(
        targetValue = if (checked) SystemGreen else trackColor(),
        animationSpec = tween(200, easing = EaseOut),
        label = "switchTrackColor"
    )
    val knobX by animateDpAsState(
        targetValue = if (checked) 24.dp else 2.dp,
        animationSpec = tween(200, easing = EaseOut),
        label = "switchKnobX"
    )
    val knobWidth by animateDpAsState(
        targetValue = if (pressed) 28.dp else 27.dp,
        animationSpec = tween(100),
        label = "switchKnobWidth"
    )

    Box(
        modifier = modifier
            .size(52.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(51.dp, 31.dp)
                .clip(RoundedCornerShape(50))
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .offset(x = knobX)
                    .align(Alignment.CenterStart)
                    .size(knobWidth, 27.dp)
                    .shadow(2.dp, CircleShape, clip = false)
                    .background(Color.White, CircleShape)
            )
        }
    }
}
