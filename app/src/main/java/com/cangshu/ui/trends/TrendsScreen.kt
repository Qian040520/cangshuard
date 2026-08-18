package com.cangshu.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStatus
import com.cangshu.domain.dailyCost
import com.cangshu.domain.shouldCountInDaily
import com.cangshu.domain.shouldCountInTotal
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.theme.StatusInService
import com.cangshu.ui.theme.StatusRetired
import com.cangshu.ui.theme.StatusSold
import com.cangshu.viewmodel.AssetViewModel

/**
 * 趋势 Tab（对齐 iOS TrendsView）
 * 图表使用 Compose Canvas 自绘（环形图 + 水平柱状图），保证构建零风险、视觉与 iOS 一致
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(viewModel: AssetViewModel) {
    val assets by viewModel.allAssets.collectAsState()

    // 总览横幅数据
    val totalValue = assets.filter { it.shouldCountInTotal }.sumOf { it.price }
    val totalDaily = assets.filter { it.shouldCountInDaily }.sumOf { it.dailyCost }

    // 环形图数据：状态分布
    val donutData = listOf(
        assets.count { it.status == AssetStatus.IN_SERVICE.raw } to StatusInService,
        assets.count { it.status == AssetStatus.RETIRED.raw } to StatusRetired,
        assets.count { it.status == AssetStatus.SOLD.raw } to StatusSold
    ).filter { it.first > 0 }

    // 水平柱状图数据
    val categoryData = assets.groupBy { it.category ?: "未分类" }
        .map { (k, v) -> k to v.sumOf { it.price } }
        .sortedByDescending { it.second }
        .take(6)

    val dailyCostData = assets.filter { it.shouldCountInDaily }
        .sortedByDescending { it.dailyCost }
        .take(6)
        .map { it.name.ifBlank { "未命名" } to it.dailyCost }

    val valueData = assets.filter { it.shouldCountInTotal }
        .sortedByDescending { it.price }
        .take(6)
        .map { it.name.ifBlank { "未命名" } to it.price }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "趋势",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        if (assets.isEmpty()) {
            EmptyState(message = "暂无数据", modifier = Modifier.padding(innerPadding))
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 总览横幅
                OverviewBanner(
                    totalValue = totalValue,
                    totalDaily = totalDaily,
                    count = assets.size
                )

                // 环形图：状态分布
                ChartCard(title = "资产状态分布") {
                    DonutChart(data = donutData)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Legend(color = StatusInService, label = "服役中")
                        Legend(color = StatusRetired, label = "已退役")
                        Legend(color = StatusSold, label = "已卖出")
                    }
                }

                // 分类价值柱状图
                if (categoryData.isNotEmpty()) {
                    ChartCard(title = "分类价值") {
                        HorizontalBarChart(
                            data = categoryData.map { (label, value) -> label to value },
                            colorProvider = { index -> navyGradient(index) }
                        )
                    }
                }

                // 每日成本排行（仅服役中）
                if (dailyCostData.isNotEmpty()) {
                    ChartCard(title = "每日成本排行（服役中）") {
                        HorizontalBarChart(
                            data = dailyCostData,
                            colorProvider = { index -> navyGradient(index) }
                        )
                    }
                }

                // 资产价值排行（排除不计入项）
                if (valueData.isNotEmpty()) {
                    ChartCard(title = "资产价值排行") {
                        HorizontalBarChart(
                            data = valueData,
                            colorProvider = { index -> navyGradient(index) }
                        )
                    }
                }
            }
        }
    }
}

/** 海军蓝渐变取色 */
private fun navyGradient(index: Int): Color {
    val colors = listOf(
        Color(0xFF1A3A5C),
        Color(0xFF2C5480),
        Color(0xFF3E6EA4),
        Color(0xFF5088C8),
        Color(0xFF6CA3DB),
        Color(0xFF8FBDEB)
    )
    return colors[index % colors.size]
}

@Composable
private fun OverviewBanner(totalValue: Double, totalDaily: Double, count: Int) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BannerItem("总资产", formatCurrency(totalValue))
            BannerItem("日均消耗", formatCurrency(totalDaily))
            BannerItem("物品数", "$count")
        }
    }
}

@Composable
private fun BannerItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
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

@Composable
private fun ChartCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, RoundedCornerShape(3.dp))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 环形图（Canvas 自绘）
 */
@Composable
private fun DonutChart(data: List<Pair<Int, Color>>) {
    val total = data.sumOf { it.first }.coerceAtLeast(1)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
    ) {
        val strokeWidth = size.minDimension * 0.16f
        var startAngle = -90f
        data.forEach { (value, color) ->
            val sweep = value.toFloat() / total * 360f
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweep - 2f, // 留缝
                useCenter = false,
                topLeft = Offset(
                    (size.width - size.minDimension) / 2f + strokeWidth / 2f,
                    (size.height - size.minDimension) / 2f + strokeWidth / 2f
                ),
                size = Size(size.minDimension - strokeWidth, size.minDimension - strokeWidth),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            startAngle += sweep
        }
    }
}

/**
 * 水平柱状图（Canvas 自绘，数值标注在柱尾）
 */
@Composable
private fun HorizontalBarChart(
    data: List<Pair<String, Double>>,
    colorProvider: (Int) -> Color
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    val valueStyle = TextStyle(
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurface
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        data.forEachIndexed { index, (label, value) ->
            val maxValue = data.maxOf { it.second }.coerceAtLeast(0.01)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 标签（固定宽）
                val labelLayout = textMeasurer.measure(label, labelStyle)
                Canvas(modifier = Modifier.width(72.dp).height(16.dp)) {
                    drawText(labelLayout, topLeft = Offset(0f, (size.height - labelLayout.size.height) / 2f))
                }
                Spacer(Modifier.width(8.dp))
                // 柱体 + 数值
                Box(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Canvas(
                            modifier = Modifier
                                .weight(1f)
                                .height(14.dp)
                        ) {
                            val barWidth = size.width * (value.toFloat() / maxValue.toFloat())
                            drawRoundRect(
                                color = colorProvider(index),
                                size = Size(barWidth.coerceAtLeast(4f), size.height),
                                cornerRadius = CornerRadius(7f, 7f)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        val valueText = formatCurrency(value)
                        Text(
                            text = valueText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
