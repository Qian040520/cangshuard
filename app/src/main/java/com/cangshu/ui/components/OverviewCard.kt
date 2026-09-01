package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.Accent
import com.cangshu.ui.theme.AmountStyle
import com.cangshu.ui.theme.LabelSecondary
import com.cangshu.ui.theme.LocalEmphasis
import com.cangshu.viewmodel.OverviewStats

/**
 * 自定义状态色板（苹果语义色，按状态顺序取色）
 * 颜色更克制，不使用高饱和色
 */
fun statusColor(index: Int): Color {
    val palette = listOf(
        Accent,                     // 蓝 - 服役中
        Color(0xFFC7C7CC),          // 灰 - 已退役
        Color(0xFFFF3B30),          // 红 - 已卖出
        Color(0xFFFF9500),          // 橙
        Color(0xFF34C759)           // 绿
    )
    return palette[index % palette.size]
}

/**
 * 资产总览卡片 — 苹果极简风格
 *
 * 设计要点：
 * - 数字是绝对主角，标签文字极轻
 * - 左对齐而非居中，更像 iOS 小组件
 * - 总资产用大号强调色，其他数据用标准字重
 * - 分段条更细（4dp），圆角更圆润
 * - 充足的留白，呼吸感强
 */
@Composable
fun OverviewCard(
    stats: OverviewStats,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Column {
            // 主统计区：总资产（大号突出）+ 物品数 / 日均
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // 物品数 - 小号
                StatItem(
                    label = "物品数",
                    value = "${stats.count}",
                    valueSize = StatSize.Small,
                    modifier = Modifier.weight(1f)
                )
                // 总资产 - 大号突出（视觉中心）
                StatItem(
                    label = "总资产",
                    value = formatCurrency(stats.totalAssetValue),
                    valueColor = LocalEmphasis.current,
                    valueSize = StatSize.Large,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1.5f)
                )
                // 日均 - 小号
                StatItem(
                    label = "日均",
                    value = formatCurrency(stats.totalDailyCost),
                    valueColor = LabelSecondary,
                    valueSize = StatSize.Small,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }

            // 状态分布条
            if (stats.statusCounts.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                StatusSegmentedBar(stats)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    stats.statusCounts.forEachIndexed { index, (name, count) ->
                        LegendItem(color = statusColor(index), label = "$name $count")
                    }
                }
            }
        }
    }
}

/**
 * 统计项尺寸规格
 */
private enum class StatSize {
    Small,  // 辅助数据
    Medium, // 标准数据
    Large   // 突出数据
}

@Composable
private fun StatItem(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    valueSize: StatSize = StatSize.Medium,
    textAlign: TextAlign = TextAlign.Start,
    modifier: Modifier = Modifier
) {
    val (labelStyle, valueStyle) = when (valueSize) {
        StatSize.Small -> Pair(
            MaterialTheme.typography.bodySmall,
            MaterialTheme.typography.titleMedium
        )
        StatSize.Medium -> Pair(
            MaterialTheme.typography.bodySmall,
            MaterialTheme.typography.headlineSmall
        )
        StatSize.Large -> Pair(
            MaterialTheme.typography.bodySmall,
            AmountStyle
        )
    }

    Column(
        modifier = modifier,
        horizontalAlignment = when (textAlign) {
            TextAlign.Center -> Alignment.CenterHorizontally
            TextAlign.End -> Alignment.End
            else -> Alignment.Start
        }
    ) {
        Text(
            text = label,
            style = labelStyle,
            color = LabelSecondary
        )
        Text(
            text = value,
            style = valueStyle,
            color = valueColor,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/**
 * 分段进度条 — 苹果风格
 * 更细（4dp）、更圆润、背景色更浅
 */
@Composable
private fun StatusSegmentedBar(stats: OverviewStats) {
    val total = stats.statusCounts.sumOf { it.second }.coerceAtLeast(1)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(
                color = Color(0xFFE8E8ED),
                shape = RoundedCornerShape(3.dp)
            )
    ) {
        stats.statusCounts.forEachIndexed { index, (_, count) ->
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .weight(count.toFloat() / total)
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(statusColor(index), RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(color, RoundedCornerShape(3.dp))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary
        )
    }
}
