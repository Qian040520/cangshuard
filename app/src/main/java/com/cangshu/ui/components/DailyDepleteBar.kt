package com.cangshu.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.AmountMStyle
import com.cangshu.ui.theme.AmountSStyle
import com.cangshu.ui.theme.Blue500
import com.cangshu.ui.theme.Blue600
import com.cangshu.ui.theme.LocalIsDark
import com.cangshu.ui.theme.SystemOrange
import com.cangshu.ui.theme.SystemTeal
import com.cangshu.ui.theme.TrackDark
import com.cangshu.ui.theme.TrackLight
import com.cangshu.ui.theme.expenseColor
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.theme.textL3

/**
 * 每日耗尽进度条 — 记账页顶部
 *
 * 三级状态（苹果式温和反馈，不弹窗不打断）：
 * - 正常 <80%：蓝→青渐变
 * - 预警 80%~100%：橙色 + 剩余额度提示
 * - 超支 >100%：红色 + 超支金额
 *
 * 首次进入时从 0 填充到当前进度（600ms），强化「今天也在消耗」的体感
 */
@Composable
fun DailyDepleteBar(
    spent: Double,
    budget: Double,
    modifier: Modifier = Modifier
) {
    if (budget <= 0.0) return

    val isDark = LocalIsDark.current
    val ratio = spent / budget

    val stateColor: Color
    val barBrush: Brush
    val hintText: String?
    when {
        ratio >= 1.0 -> {
            stateColor = expenseColor()
            barBrush = Brush.horizontalGradient(listOf(stateColor, stateColor))
            hintText = "已超支 ${formatCurrency(spent - budget)}"
        }
        ratio >= 0.8 -> {
            stateColor = SystemOrange
            barBrush = Brush.horizontalGradient(listOf(SystemOrange, SystemOrange))
            hintText = "今日额度还剩 ${((1 - ratio) * 100).toInt()}%，注意节奏～"
        }
        else -> {
            stateColor = if (isDark) Blue500 else Blue600
            barBrush = Brush.horizontalGradient(
                listOf(if (isDark) Blue500 else Blue600, SystemTeal)
            )
            hintText = null
        }
    }

    // 首次组合从 0 生长到当前进度；此后进度变化平滑过渡
    var played by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { played = true }
    val animatedFill by animateFloatAsState(
        targetValue = if (played) ratio.toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "depleteFill"
    )

    GlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "每日耗尽",
                    style = MaterialTheme.typography.labelMedium,
                    color = textL2(),
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                Row {
                    Text(
                        text = formatCurrency(spent),
                        style = AmountMStyle,
                        color = stateColor,
                        modifier = Modifier.alignByBaseline()
                    )
                    Text(
                        text = " / ${formatCurrency(budget)}",
                        style = AmountSStyle,
                        color = textL3(),
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 进度轨道
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isDark) TrackDark else TrackLight)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFill.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(barBrush)
                )
            }

            if (hintText != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.bodySmall,
                    color = stateColor
                )
            }
        }
    }
}
