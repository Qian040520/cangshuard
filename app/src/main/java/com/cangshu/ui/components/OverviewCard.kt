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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.StatusInService
import com.cangshu.ui.theme.StatusRetired
import com.cangshu.ui.theme.StatusSold
import com.cangshu.viewmodel.OverviewStats

/**
 * 资产总览卡片（液态玻璃版）：
 * 海军蓝半透明玻璃 + 数量/总资产/日均 + 状态分布分段进度条
 */
@Composable
fun OverviewCard(
    stats: OverviewStats,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        darkVariant = true,
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(20.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatItem(label = "物品数", value = "${stats.count}", modifier = Modifier.weight(1f))
                StatItem(
                    label = "总资产",
                    value = formatCurrency(stats.totalAssetValue),
                    modifier = Modifier.weight(1.5f)
                )
                StatItem(
                    label = "日均",
                    value = formatCurrency(stats.totalDailyCost),
                    modifier = Modifier.weight(1.5f)
                )
            }

            Spacer(Modifier.height(18.dp))

            // 状态分布分段进度条
            StatusSegmentedBar(stats)

            Spacer(Modifier.height(10.dp))

            // 图例
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LegendItem(color = StatusInService, label = "服役中 ${stats.inService}")
                LegendItem(color = StatusRetired, label = "已退役 ${stats.retired}")
                LegendItem(color = StatusSold, label = "已卖出 ${stats.sold}")
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** 分段进度条：按 inService / retired / sold 数量占比着色 */
@Composable
private fun StatusSegmentedBar(stats: OverviewStats) {
    val total = (stats.inService + stats.retired + stats.sold).coerceAtLeast(1)
    val segments = listOf(
        stats.inService.toFloat() / total to StatusInService,
        stats.retired.toFloat() / total to StatusRetired,
        stats.sold.toFloat() / total to StatusSold
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .background(
                color = Color.White.copy(alpha = 0.15f),
                shape = RoundedCornerShape(3.dp)
            )
    ) {
        segments.forEach { (fraction, color) ->
            if (fraction > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(fraction)
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(color, RoundedCornerShape(3.dp))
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
                .background(color, RoundedCornerShape(2.dp))
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
        )
    }
}
