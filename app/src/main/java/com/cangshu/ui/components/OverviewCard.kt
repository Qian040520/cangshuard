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
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.LocalEmphasis
import com.cangshu.viewmodel.OverviewStats

/** 自定义状态色板（按状态顺序取色） */
fun statusColor(index: Int): Color {
    val palette = listOf(
        Color(0xFF3B82F6), // 蓝
        Color(0xFFB8C0C8), // 灰
        Color(0xFFFF5B4D), // 红
        Color(0xFFF59E0B), // 橙
        Color(0xFF10B981)  // 绿
    )
    return palette[index % palette.size]
}

/**
 * 资产总览卡片：物品数 / 总资产（蓝色高亮）/ 日均 + 自定义状态分布分段条（动态）
 */
@Composable
fun OverviewCard(
    stats: OverviewStats,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                StatItem(
                    label = "物品数",
                    value = "${stats.count}",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatItem(
                    label = "总资产",
                    value = formatCurrency(stats.totalAssetValue),
                    valueColor = LocalEmphasis.current,
                    valueStyle = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1.5f)
                )
                StatItem(
                    label = "日均",
                    value = formatCurrency(stats.totalDailyCost),
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1.5f)
                )
            }

            if (stats.statusCounts.isNotEmpty()) {
                Spacer(Modifier.height(20.dp))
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

@Composable
private fun StatItem(
    label: String,
    value: String,
    valueColor: Color,
    valueStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = valueStyle,
            color = valueColor,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** 分段进度条：按自定义状态数量占比着色（动态） */
@Composable
private fun StatusSegmentedBar(stats: OverviewStats) {
    val total = stats.statusCounts.sumOf { it.second }.coerceAtLeast(1)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(
                color = Color(0xFFF2F2F2),
                shape = RoundedCornerShape(4.dp)
            )
    ) {
        stats.statusCounts.forEachIndexed { index, (_, count) ->
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .weight(count.toFloat() / total)
                        .fillMaxWidth()
                        .height(8.dp)
                        .background(statusColor(index), RoundedCornerShape(4.dp))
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
                .size(8.dp)
                .background(color, RoundedCornerShape(4.dp))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
