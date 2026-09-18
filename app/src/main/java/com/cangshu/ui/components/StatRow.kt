package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.AmountLStyle
import com.cangshu.ui.theme.AmountMStyle
import com.cangshu.ui.theme.glassSeparator
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2

data class StatEntry(
    val label: String,
    val value: String,
    val emphasis: Boolean = false,
    // 传数值时启用滚动动画（值变化时从 0 平滑滚到目标，代替静态 value）
    val numeric: Double? = null
)

/**
 * 统计栏（UI 2.2）：N 列 weight(1f) 均分 + 列间 1dp×20dp 发丝分割线，label 12sp L2
 * - largeEmphasis = true（藏书统计卡）：主值 AmountL 24sp L1，其余 AmountM 16sp L1
 * - largeEmphasis = false（趋势/账单页）：主值 AmountM 16sp 主蓝，其余 16sp Medium L1
 */
@Composable
fun StatRow(
    entries: List<StatEntry>,
    modifier: Modifier = Modifier,
    largeEmphasis: Boolean = true
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        entries.forEachIndexed { index, entry ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 12.dp)
                        .width(1.dp)
                        .height(20.dp)
                        .background(glassSeparator())
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = entry.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = textL2()
                )
                Spacer(Modifier.height(4.dp))
                val valueStyle: TextStyle
                val valueColor: androidx.compose.ui.graphics.Color
                if (entry.emphasis) {
                    valueStyle = if (largeEmphasis) AmountLStyle else AmountMStyle
                    valueColor = if (largeEmphasis) {
                        textL1()
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                } else {
                    valueStyle = if (largeEmphasis) {
                        AmountMStyle
                    } else {
                        AmountMStyle.copy(fontWeight = FontWeight.SemiBold)
                    }
                    valueColor = textL1()
                }
                if (entry.numeric != null) {
                    RollingAmount(
                        target = entry.numeric,
                        style = valueStyle,
                        color = valueColor
                    )
                } else {
                    Text(
                        text = entry.value,
                        style = valueStyle.copy(fontSize = valueStyle.fontSize * amountFontScale(entry.value)),
                        color = valueColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
