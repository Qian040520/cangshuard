package com.cangshu.ui.components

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.expenseColor
import com.cangshu.ui.theme.incomeColor
import com.cangshu.ui.theme.textL3
import com.cangshu.ui.theme.trackColor
import com.cangshu.viewmodel.OverviewStats

/**
 * 自定义状态色板（苹果语义色，按状态顺序取色，响应深浅模式）
 * 服役中=主蓝 · 已退役=L3 灰 · 已卖出=语义红 · 其余：橙/绿
 */
@Composable
fun statusColor(index: Int): Color {
    val palette = listOf(
        MaterialTheme.colorScheme.primary,   // 蓝 - 服役中
        textL3(),                            // 灰 - 已退役
        expenseColor(),                      // 红 - 已卖出
        Color(0xFFFF9500),                   // 橙
        incomeColor()                        // 绿
    )
    return palette[index % palette.size]
}

/**
 * 资产总览卡片 — UI 2.2
 * - 三列均分 + 发丝分割线（物品数 | 总资产 | 日均）
 * - 状态分布条：8dp 全圆角裁切 + 段间 2dp 间隙
 * - 图例为胶囊标签（状态色 12% 底 + 状态色文字）
 */
@Composable
fun OverviewCard(
    stats: OverviewStats,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = CangshuTokens.Radius.lg,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Column {
            StatRow(
                entries = listOf(
                    StatEntry(label = "物品数", value = "${stats.count}"),
                    StatEntry(label = "总资产", value = formatCurrency(stats.totalAssetValue), emphasis = true, numeric = stats.totalAssetValue),
                    StatEntry(label = "日均", value = formatCurrency(stats.totalDailyCost), numeric = stats.totalDailyCost)
                )
            )

            // 状态分布条 + 胶囊图例
            if (stats.statusCounts.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                StatusSegmentedBar(stats)
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    stats.statusCounts.forEachIndexed { index, (name, count) ->
                        StatusPill(color = statusColor(index), label = "$name $count")
                    }
                }
            }
        }
    }
}

/**
 * 分段进度条 — 整体一个全圆角容器裁切，先铺 track 底色，
 * 各段按占比取宽、段间 2dp 间隙、色值 alpha 0.85
 */
@Composable
private fun StatusSegmentedBar(stats: OverviewStats) {
    val total = stats.statusCounts.sumOf { it.second }.coerceAtLeast(1)
    val shown = stats.statusCounts.count { it.second > 0 }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(trackColor()),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        stats.statusCounts.forEachIndexed { index, (_, count) ->
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .weight(count.toFloat() / total)
                        .fillMaxHeight()
                        .background(statusColor(index).copy(alpha = 0.85f))
                )
            }
        }
        // 占比为 0 的状态份额留给 track 底色，保证可见段比例真实
        if (total > shown) {
            Box(Modifier.weight((total - shown).toFloat() / total))
        }
    }
}

/**
 * 胶囊图例：状态色 12% 底 + 状态色文字 + 全圆角
 */
@Composable
private fun StatusPill(color: Color, label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
        color = color,
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}
