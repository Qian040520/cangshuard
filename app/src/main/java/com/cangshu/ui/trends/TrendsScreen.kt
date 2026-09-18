package com.cangshu.ui.trends

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Book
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.PI
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStats
import com.cangshu.domain.AssetStatus
import com.cangshu.domain.Bill
import com.cangshu.domain.dailyCost
import com.cangshu.domain.shouldCountInDaily
import com.cangshu.domain.shouldCountInTotal
import com.cangshu.ui.components.CangshuSegmentedControl
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.GlassCard
import com.cangshu.ui.components.StatEntry
import com.cangshu.ui.components.StatRow
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.statusColor
import com.cangshu.ui.theme.AmountSStyle
import com.cangshu.ui.theme.AmountXLStyle
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.SystemOrange
import com.cangshu.ui.theme.expenseColor
import com.cangshu.ui.theme.glassSeparator
import com.cangshu.ui.theme.incomeColor
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.theme.textL3
import com.cangshu.ui.theme.trackColor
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
    expenseViewModel: ExpenseViewModel
) {
    var mode by remember { mutableStateOf(TrendMode.ASSETS) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "趋势",
                        style = MaterialTheme.typography.displayLarge,
                        color = textL1()
                    )
                },
                actions = {
                    CangshuSegmentedControl(
                        options = TrendMode.entries.map { it.label },
                        selectedIndex = TrendMode.entries.indexOf(mode),
                        onSelect = { mode = TrendMode.entries[it] },
                        // 必须给确定宽度：BoxWithConstraints 在 actions 槽里会吃掉整行，
                        // 把左侧「趋势」大标题挤到零宽（装机实测顶部无标题节点）
                        modifier = Modifier
                            .width(200.dp)
                            .padding(end = 16.dp)
                    )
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

    // 环形图数据：自定义状态分布（动态）+ 点击详情（数量 / 该状态资产总价）
    val donutData = customStatuses.mapNotNull { s ->
        val matched = assets.filter { AssetStats.statusMatches(it.status, s.id) }
        if (matched.isNotEmpty()) DonutSlice(
            label = s.name,
            value = matched.size.toDouble(),
            color = statusColor(customStatuses.indexOf(s)),
            countText = "${matched.size} 件",
            sumText = formatCurrency(matched.sumOf { it.price })
        ) else null
    }
    var selectedDonutSlice by remember { mutableStateOf<DonutSlice?>(null) }

    val categoryData = AssetStats.topByCategory(assets)
    val dailyCostData = AssetStats.topByDailyCost(assets)
    val valueData = AssetStats.topByValue(assets)

    if (assets.isEmpty()) {
        EmptyState(
            message = "藏书暂无数据",
            icon = Icons.Outlined.Book,
            hint = "添加资产后这里会展示分析",
            modifier = Modifier.padding(innerPadding)
        )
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
            DonutChart(data = donutData) { slice -> selectedDonutSlice = slice }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                donutData.take(6).forEach { slice ->
                    Legend(color = slice.color, label = slice.label)
                }
            }
        }

        // 点击环形区块：弹窗显示该状态数量与总价
        selectedDonutSlice?.let { slice ->
            DonutDetailDialog(
                slice = slice,
                total = donutData.sumOf { it.value },
                onDismiss = { selectedDonutSlice = null }
            )
        }

        if (categoryData.isNotEmpty()) {
            ChartCard(title = "分类价值") {
                HorizontalBarChart(
                    data = categoryData,
                    colorProvider = { index -> chartIos(index) }
                )
            }
        }

        if (dailyCostData.isNotEmpty()) {
            ChartCard(title = "每日成本排行（服役中）") {
                HorizontalBarChart(
                    data = dailyCostData,
                    colorProvider = { index -> chartIos(index) }
                )
            }
        }

        if (valueData.isNotEmpty()) {
            ChartCard(title = "资产价值排行") {
                HorizontalBarChart(
                    data = valueData,
                    colorProvider = { index -> chartIos(index) }
                )
            }
        }
    }
}

/** 记账视图（读记账表，与藏书表隔离） */
@Composable
private fun BillsTrends(viewModel: ExpenseViewModel, innerPadding: PaddingValues) {
    val bills by viewModel.allBills.collectAsState()

    val totalIncome = bills.filter { !it.isExpense }.sumOf { it.amount }
    val net = bills.filter { it.isExpense }.sumOf { it.amount } - totalIncome

    // 支付方式分布（环形图）+ 点击详情（金额 / 笔数）
    val payDonut = bills.groupBy { it.paymentMethod }
        .map { (k, v) ->
            DonutSlice(
                label = k,
                value = v.sumOf { it.amount },
                color = chartIos(0),
                countText = "${v.size} 笔",
                sumText = formatCurrency(v.sumOf { it.amount })
            )
        }
        .sortedByDescending { it.value }
        .take(6)
        .mapIndexed { i, s -> s.copy(color = chartIos(i)) }
    var selectedPaySlice by remember { mutableStateOf<DonutSlice?>(null) }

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
        EmptyState(
            message = "记账暂无数据",
            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
            hint = "记录账单后这里会展示趋势",
            modifier = Modifier.padding(innerPadding)
        )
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
        // 本月支出大数字卡（苹果风格：大标题 + 超大数值 + 每日耗尽对比）
        val now = Calendar.getInstance()
        val monthExpense = bills
            .filter { it.isExpense && it.year == now.get(Calendar.YEAR) && it.month == now.get(Calendar.MONTH) + 1 }
            .sumOf { it.amount }
        val budget by viewModel.dailyBudget.collectAsState()

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = CangshuTokens.Radius.lg,
            contentPadding = PaddingValues(20.dp)
        ) {
            Column {
                Text(
                    text = "本月支出",
                    style = MaterialTheme.typography.titleSmall,
                    color = textL2()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = formatCurrency(monthExpense),
                    style = AmountXLStyle,
                    color = expenseColor()
                )

                // 每日耗尽：本月日均 vs 预算（设置了预算才显示）
                if (budget > 0) {
                    Spacer(Modifier.height(12.dp))
                    val monthAvg = monthExpense / now.getActualMaximum(Calendar.DAY_OF_MONTH)
                    val over = monthAvg > budget
                    Text(
                        text = if (over) {
                            "日均 ${formatCurrency(monthAvg)} · 已超每日预算 ${formatCurrency(monthAvg - budget)}"
                        } else {
                            "日均 ${formatCurrency(monthAvg)} · 低于每日预算 ${formatCurrency(budget - monthAvg)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (over) SystemOrange else textL3()
                    )
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = glassSeparator())
                Spacer(Modifier.height(16.dp))
                StatRow(
                    entries = listOf(
                        StatEntry(label = "总收入", value = formatCurrency(totalIncome), numeric = totalIncome),
                        StatEntry(label = "净消费", value = formatCurrency(net), numeric = net),
                        StatEntry(label = "账单数", value = "${bills.size}")
                    ),
                    largeEmphasis = false
                )
            }
        }

        if (payDonut.isNotEmpty()) {
            ChartCard(title = "支付方式分布") {
                DonutChart(data = payDonut) { slice -> selectedPaySlice = slice }
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    payDonut.take(6).forEach { slice ->
                        Legend(color = slice.color, label = slice.label)
                    }
                }
            }
        }

        // 点击环形区块：弹窗显示该支付方式金额与笔数
        selectedPaySlice?.let { slice ->
            DonutDetailDialog(
                slice = slice,
                total = payDonut.sumOf { it.value },
                onDismiss = { selectedPaySlice = null }
            )
        }

        ChartCard(title = "近 6 个月收支趋势") {
            val expense = expenseColor()
            val income = incomeColor()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("支出", style = MaterialTheme.typography.labelSmall, color = textL2())
                HorizontalBarChart(
                    data = monthly.map { (label, e, _) -> label to e },
                    labelWidth = 44.dp,
                    colorProvider = { expense },
                    valueColor = expense
                )
                Text(
                    "收入",
                    style = MaterialTheme.typography.labelSmall,
                    color = textL2(),
                    modifier = Modifier.padding(top = 6.dp)
                )
                HorizontalBarChart(
                    data = monthly.map { (label, _, i) -> label to i },
                    labelWidth = 44.dp,
                    colorProvider = { income },
                    valueColor = income
                )
            }
        }
    }
}

/** iOS 系统色序列取色（ChartIos 唯一来源：蓝/绿/橙/红/紫/青） */
private fun chartIos(index: Int): Color =
    CangshuTokens.ChartIos[index % CangshuTokens.ChartIos.size]

@Composable
private fun OverviewBanner(totalValue: Double, totalDaily: Double, count: Int) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CangshuTokens.Radius.lg,
        contentPadding = PaddingValues(20.dp)
    ) {
        StatRow(
            entries = listOf(
                StatEntry(label = "总资产", value = formatCurrency(totalValue), emphasis = true, numeric = totalValue),
                StatEntry(label = "日均消耗", value = formatCurrency(totalDaily), numeric = totalDaily),
                StatEntry(label = "物品数", value = "$count")
            )
        )
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(color, CircleShape)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = textL2()
        )
    }
}

/** 环形图切片：主数值 + 弹窗用详情文案 */
private data class DonutSlice(
    val label: String,
    val value: Double,
    val color: Color,
    val countText: String,
    val sumText: String
)

/**
 * 环形图（Canvas 自绘，按数值占比画弧；环外扩 8dp 呼吸边距）
 * 支持点击区块：命中圆环范围时回调该切片（弹窗显示数量 / 总价）
 */
@Composable
private fun DonutChart(
    data: List<DonutSlice>,
    onSliceTap: (DonutSlice) -> Unit
) {
    val total = data.sumOf { it.value }.coerceAtLeast(0.01)
    // 自绘 Canvas 对读屏不可见：把分布摘要挂到 semantics 上
    val desc = buildString {
        append("环形图，共${data.size}组：")
        data.forEach { s ->
            append(s.label)
            append(" ${String.format(java.util.Locale.CHINA, "%.0f", s.value / total * 100)}%；")
        }
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .semantics { contentDescription = desc }
            .pointerInput(data) {
                detectTapGestures { offset ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val minDim = minOf(w, h)
                    val inset = 8.dp.toPx()
                    val diameter = minDim - inset * 2f
                    val strokeWidth = diameter * 0.14f
                    val arcRadius = (diameter - strokeWidth) / 2f
                    val center = Offset(
                        (w - minDim) / 2f + inset + diameter / 2f,
                        inset + diameter / 2f
                    )
                    val dist = (offset - center).getDistance()
                    if (dist < arcRadius - strokeWidth / 2f || dist > arcRadius + strokeWidth / 2f + 12f) {
                        return@detectTapGestures
                    }
                    var angle = atan2(offset.y - center.y, offset.x - center.x) * 180f / PI.toFloat()
                    if (angle < 0f) angle += 360f
                    val rel = (angle + 90f) % 360f
                    var start = 0f
                    data.forEach { slice ->
                        val sweep = (slice.value / total * 360f).toFloat()
                        if (rel >= start && rel < start + sweep) {
                            onSliceTap(slice)
                            return@detectTapGestures
                        }
                        start += sweep
                    }
                }
            }
    ) {
        val inset = 8.dp.toPx()
        val diameter = size.minDimension - inset * 2f
        val strokeWidth = diameter * 0.14f
        var startAngle = -90f
        data.forEach { slice ->
            val sweep = (slice.value / total * 360f).toFloat()
            drawArc(
                color = slice.color.copy(alpha = 0.92f),
                startAngle = startAngle,
                sweepAngle = sweep - 3f,
                useCenter = false,
                topLeft = Offset(
                    (size.width - size.minDimension) / 2f + inset + strokeWidth / 2f,
                    inset + strokeWidth / 2f
                ),
                size = Size(diameter - strokeWidth, diameter - strokeWidth),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            startAngle += sweep
        }
    }
}

/** 环形图点击详情弹窗：占比 + 数量 + 总价 */
@Composable
private fun DonutDetailDialog(
    slice: DonutSlice,
    total: Double,
    onDismiss: () -> Unit
) {
    val percent = if (total > 0) slice.value / total * 100 else 0.0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(slice.color, CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(slice.label)
            }
        },
        text = {
            Column {
                Text(
                    text = "占比 ${String.format(java.util.Locale.CHINA, "%.1f", percent)}%",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                Text("数量：${slice.countText}", style = MaterialTheme.typography.bodyMedium)
                Text("合计：${slice.sumText}", style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("知道了") }
        }
    )
}

/**
 * 水平进度条图（UI 2.2）：每行铺满宽 track 底轨 + 10dp 全圆角数值条，
 * 左标签 12sp L2 固定列、右金额 amountS tnum；无数据月只留灰轨 + "—"
 */
@Composable
private fun HorizontalBarChart(
    data: List<Pair<String, Double>>,
    colorProvider: (Int) -> Color,
    labelWidth: androidx.compose.ui.unit.Dp = 52.dp,
    valueColor: Color? = null
) {
    val track = trackColor()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val maxValue = data.maxOfOrNull { it.second }?.coerceAtLeast(0.01) ?: 0.01
        data.forEachIndexed { index, (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = textL2(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(labelWidth)
                )
                Spacer(Modifier.width(10.dp))
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                ) {
                    drawRoundRect(
                        color = track,
                        size = Size(size.width, size.height),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                    if (value > 0) {
                        val barWidth = size.width * (value.toFloat() / maxValue.toFloat())
                        drawRoundRect(
                            color = colorProvider(index),
                            size = Size(barWidth, size.height),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (value > 0) formatCurrency(value) else "—",
                    style = AmountSStyle,
                    color = valueColor ?: textL1(),
                    maxLines = 1
                )
            }
        }
    }
}
