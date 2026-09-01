package com.cangshu.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import com.cangshu.domain.AssetStats
import com.cangshu.domain.AssetStatus
import com.cangshu.domain.Bill
import com.cangshu.domain.dailyCost
import com.cangshu.domain.shouldCountInDaily
import com.cangshu.domain.shouldCountInTotal
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.statusColor
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.viewmodel.AssetViewModel
import com.cangshu.viewmodel.ExpenseViewModel
import java.util.Calendar

/** 趋势视图数据源：藏书表 / 记账表（两表隔离） */
private enum class TrendMode(val label: String) {
    ASSETS("藏书"),
    BILLS("记账")
}

/**
 * 趋势 Tab（双视图切换）：【藏书】读藏书表 / 【记账】读记账表，数据互相隔离
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendsScreen(
    viewModel: AssetViewModel,
    expenseViewModel: ExpenseViewModel,
    onBack: (() -> Unit)? = null
) {
    var mode by remember { mutableStateOf(TrendMode.ASSETS) }
    var modeDropdownOpen by remember { mutableStateOf(false) }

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
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "返回"
                            )
                        }
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TrendMode.entries.forEach { m ->
                            FilterChip(
                                selected = mode == m,
                                onClick = { mode = m },
                                label = { Text(m.label) },
                                colors = cangshuFilterChipColors()
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        when (mode) {
            TrendMode.ASSETS -> AssetsTrends(viewModel = viewModel, innerPadding = innerPadding)
            TrendMode.BILLS -> BillsTrends(viewModel = expenseViewModel, innerPadding = innerPadding)
        }
    }
}

/** 藏书视图（读藏书表） */
@Composable
private fun AssetsTrends(viewModel: AssetViewModel, innerPadding: PaddingValues) {
    val assets by viewModel.allAssets.collectAsState()

    // 统计口径统一走 domain/AssetStats，与藏书页总览同源，避免两处数字漂移
    val customStatuses by viewModel.statuses.collectAsState()
    val summary = AssetStats.summarize(assets, customStatuses)
    val totalValue = summary.totalValue
    val totalDaily = summary.totalDailyCost

    // 环形图数据：自定义状态分布（动态）
    val donutData = customStatuses.mapNotNull { s ->
        val c = assets.count { AssetStats.statusMatches(it.status, s.id) }
        if (c > 0) Triple(s.name, c.toDouble(), statusColor(customStatuses.indexOf(s))) else null
    }

    val categoryData = AssetStats.topByCategory(assets)
    val dailyCostData = AssetStats.topByDailyCost(assets)
    val valueData = AssetStats.topByValue(assets)

    if (assets.isEmpty()) {
        EmptyState(message = "藏书暂无数据", modifier = Modifier.padding(innerPadding))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        OverviewBanner(
            totalValue = totalValue,
            totalDaily = totalDaily,
            count = assets.size
        )

        ChartCard(title = "资产状态分布") {
            DonutChart(data = donutData)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                donutData.forEach { (label, _, color) ->
                    Legend(color = color, label = label)
                }
            }
        }

        if (categoryData.isNotEmpty()) {
            ChartCard(title = "分类价值") {
                HorizontalBarChart(
                    data = categoryData,
                    colorProvider = { index -> navyGradient(index) }
                )
            }
        }

        if (dailyCostData.isNotEmpty()) {
            ChartCard(title = "每日成本排行（服役中）") {
                HorizontalBarChart(
                    data = dailyCostData,
                    colorProvider = { index -> navyGradient(index) }
                )
            }
        }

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

/** 记账视图（读记账表，与藏书表隔离） */
@Composable
private fun BillsTrends(viewModel: ExpenseViewModel, innerPadding: PaddingValues) {
    val bills by viewModel.allBills.collectAsState()

    val totalExpense = bills.filter { it.isExpense }.sumOf { it.amount }
    val totalIncome = bills.filter { !it.isExpense }.sumOf { it.amount }
    val net = totalExpense - totalIncome

    // 支付方式分布（环形图）
    val payDonut = bills.groupBy { it.paymentMethod }
        .map { (k, v) -> k to v.sumOf { it.amount } }
        .sortedByDescending { it.second }
        .take(6)
        .mapIndexed { i, (label, value) -> Triple(label, value, navyGradient(i)) }

    // 近 6 个月支出/收入（月度趋势柱状图）
    val monthly = (0L..5L).map { back ->
        val cal = Calendar.getInstance().apply { add(Calendar.MONTH, -back.toInt()) }
        cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }.reversed().map { (y, m) ->
        val monthBills = bills.filter { it.year == y && it.month == m }
        val expense = monthBills.filter { it.isExpense }.sumOf { it.amount }
        val income = monthBills.filter { !it.isExpense }.sumOf { it.amount }
        Triple("${m}月", expense, income)
    }

    if (bills.isEmpty()) {
        EmptyState(message = "记账暂无数据", modifier = Modifier.padding(innerPadding))
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BannerItem("总支出", formatCurrency(totalExpense), true)
                BannerItem("总收入", formatCurrency(totalIncome), false)
                BannerItem("净消费", formatCurrency(net), false)
                BannerItem("账单数", "${bills.size}", false)
            }
        }

        if (payDonut.isNotEmpty()) {
            ChartCard(title = "支付方式分布") {
                DonutChart(data = payDonut)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    payDonut.take(4).forEach { (label, _, color) ->
                        Legend(color = color, label = label)
                    }
                }
            }
        }

        ChartCard(title = "近 6 个月收支趋势") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("支出", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalBarChart(
                    data = monthly.map { (label, e, _) -> label to e },
                    colorProvider = { index -> navyGradient(index) }
                )
                Text(
                    "收入",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
                HorizontalBarChart(
                    data = monthly.map { (label, _, i) -> label to i },
                    colorProvider = { index -> navyGradient(index + 3) }
                )
            }
        }
    }
}

/** 蓝白主题：柔和蓝渐变取色 */
private fun navyGradient(index: Int): Color {
    val colors = listOf(
        Color(0xFF3B82F6),
        Color(0xFF4E90F7),
        Color(0xFF6FA8F9),
        Color(0xFF2563EB),
        Color(0xFF3B82F6),
        Color(0xFF93BEFB)
    )
    return colors[index % colors.size]
}

@Composable
private fun OverviewBanner(totalValue: Double, totalDaily: Double, count: Int) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BannerItem("总资产", formatCurrency(totalValue), true)
            BannerItem("日均消耗", formatCurrency(totalDaily), false)
            BannerItem("物品数", "$count", false)
        }
    }
}

@Composable
private fun BannerItem(label: String, value: String, isPrimary: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (isPrimary) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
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

/** 环形图（Canvas 自绘，按数值占比画弧） */
@Composable
private fun DonutChart(data: List<Triple<String, Double, Color>>) {
    val total = data.sumOf { it.second }.coerceAtLeast(0.01)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
    ) {
        val strokeWidth = size.minDimension * 0.16f
        var startAngle = -90f
        data.forEach { (_, value, color) ->
            val sweep = (value / total * 360f).toFloat()
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweep - 2f,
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

/** 水平柱状图（Canvas 自绘，数值标注在柱尾） */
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
        val maxValue = data.maxOfOrNull { it.second }?.coerceAtLeast(0.01) ?: 0.01
        data.forEachIndexed { index, (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val labelLayout = textMeasurer.measure(label, labelStyle)
                Canvas(modifier = Modifier.width(52.dp).height(16.dp)) {
                    drawText(labelLayout, topLeft = Offset(0f, (size.height - labelLayout.size.height) / 2f))
                }
                Spacer(Modifier.width(8.dp))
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
