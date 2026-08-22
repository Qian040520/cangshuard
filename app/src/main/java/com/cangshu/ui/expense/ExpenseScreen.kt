package com.cangshu.ui.expense

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Bill
import com.cangshu.domain.BillFilterMode
import com.cangshu.domain.BillSortRule
import com.cangshu.ui.components.BillCard
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.GlassBar
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.theme.LocalEmphasis
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.util.ImageStorage
import com.cangshu.util.OcrHelper
import com.cangshu.viewmodel.ExpenseStats
import com.cangshu.viewmodel.ExpenseViewModel
import com.cangshu.viewmodel.OcrDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 记账 Tab（对齐 iOS 藏书主页：左上日期 + 右上统计面板 + 排序 + 年/月/日分层 + 相册式卡片流）
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ExpenseScreen(
    viewModel: ExpenseViewModel,
    onAddBill: () -> Unit,
    onOpenBill: (Bill) -> Unit,
    onSnapshotBill: (String) -> Unit
) {
    val bills by viewModel.bills.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val filterMode by viewModel.filterMode.collectAsState()
    val customRange by viewModel.customRange.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current

    var showSortSheet by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 快捷记账：选一张支付截图 → OCR 提取字段 → 预填充记账表单（免屏幕录制授权，稳定可靠）
    val pickSnapshot = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { selected ->
            val path = ImageStorage.saveImage(context, selected, "snap")
            if (path != null) {
                scope.launch {
                    val bitmap = withContext(Dispatchers.Default) {
                        OcrHelper.decode(context, selected)
                    }
                    val ocr = bitmap?.let { b ->
                        val r = withContext(Dispatchers.Default) { OcrHelper.recognize(b) }
                        b.recycle()
                        r
                    }
                    viewModel.ocrDraft.value = OcrDraft(
                        amount = ocr?.amount,
                        merchant = ocr?.merchant,
                        location = ocr?.location,
                        paymentMethod = ocr?.paymentMethod,
                        dateMs = ocr?.dateMs,
                        snapshotPath = path
                    )
                    onSnapshotBill(path)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    // 左上角：当前年月日时间
                    DateTitle()
                },
                actions = {
                    // 右上角：快捷记账（选截图）+ 统计面板 + 排序
                    IconButton(onClick = {
                        pickSnapshot.launch(
                            androidx.activity.result.PickVisualMediaRequest(
                                androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    }) {
                        Icon(
                            Icons.Outlined.CameraAlt,
                            contentDescription = "快捷记账",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showStatsSheet = true }) {
                        Icon(
                            Icons.Outlined.Insights,
                            contentDescription = "统计",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showSortSheet = true }) {
                        Icon(
                            Icons.Outlined.Sort,
                            contentDescription = "排序",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddBill,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新增账单")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 年/月/日 分层管理
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BillFilterMode.entries.forEach { mode ->
                    FilterChip(
                        selected = filterMode == mode && customRange == null,
                        onClick = { viewModel.setFilterMode(mode) },
                        label = { Text(mode.label) },
                        colors = cangshuFilterChipColors()
                    )
                }
                if (customRange != null) {
                    FilterChip(
                        selected = true,
                        onClick = { viewModel.setCustomRange(null, null) },
                        label = { Text("自定义 ✕") },
                        colors = cangshuFilterChipColors()
                    )
                }
            }

            // 期间切换 + 统计
            StatsHeader(viewModel = viewModel, stats = stats)

            // 相册风格瀑布流
            if (bills.isEmpty()) {
                EmptyState(message = "暂无账单，点 + 记一笔")
            } else {
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalItemSpacing = 12.dp
                ) {
                    items(bills, key = { it.id }) { bill ->
                        BillCard(
                            bill = bill,
                            onClick = { onOpenBill(bill) }
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        SortSheet(
            current = viewModel.sortRule.value,
            onSelect = { viewModel.setSortRule(it); showSortSheet = false },
            onDismiss = { showSortSheet = false }
        )
    }

    if (showStatsSheet) {
        StatsRangeSheet(
            onSelect = { range, title ->
                viewModel.setCustomRange(range, title)
                showStatsSheet = false
            },
            onReset = {
                viewModel.setCustomRange(null, null)
                showStatsSheet = false
            },
            onDismiss = { showStatsSheet = false }
        )
    }
}

/** 左上角日期标题：大号「8月18日」+ 小号年份/星期 */
@Composable
private fun DateTitle() {
    val now = Calendar.getInstance()
    val monthDay = String.format(
        Locale.CHINA, "%d月%d日",
        now.get(Calendar.MONTH) + 1,
        now.get(Calendar.DAY_OF_MONTH)
    )
    val weekDay = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")[now.get(Calendar.DAY_OF_WEEK) - 1]
    Column {
        Text(
            text = monthDay,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
        )
        Text(
            text = "${now.get(Calendar.YEAR)}年 · $weekDay",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 期间标题 + 收支统计（玻璃卡）
 */
@Composable
private fun StatsHeader(viewModel: ExpenseViewModel, stats: ExpenseStats) {
    val header by viewModel.headerText.collectAsState()
    GlassBar(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        cornerRadius = 20.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 期间标题 + 前后切换
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { viewModel.goPrevious() }) {
                    Text("◀", color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    text = header,
                    style = MaterialTheme.typography.titleMedium
                )
                TextButton(onClick = { viewModel.goNext() }) {
                    Text("▶", color = MaterialTheme.colorScheme.primary)
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatBlock("总支出", formatCurrency(stats.totalExpense), Modifier.weight(1f))
                StatBlock(
                    "总收入",
                    formatCurrency(stats.totalIncome),
                    Modifier.weight(1f),
                    valueColor = LocalEmphasis.current
                )
                StatBlock("净消费", formatCurrency(stats.net), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun StatBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/**
 * 排序弹窗（金额 / 时间 + 正序 / 倒序）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSheet(
    current: BillSortRule,
    onSelect: (BillSortRule) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "排序",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text("按字段", style = MaterialTheme.typography.titleSmall)
            listOf(BillSortRule.DATE_DESC, BillSortRule.DATE_ASC, BillSortRule.AMOUNT_DESC, BillSortRule.AMOUNT_ASC)
                .forEach { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable { onSelect(rule) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = current == rule,
                            onClick = { onSelect(rule) }
                        )
                        Text(rule.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
        }
    }
}

/**
 * 自定义时间段选择（右上角统计面板）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatsRangeSheet(
    onSelect: (Pair<Long, Long>, String) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val today = Calendar.getInstance()

    fun rangeFor(days: Int): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, -(days - 1))
        }
        val end = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun monthRange(): Pair<Long, Long> {
        val start = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val end = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
        }
        return start.timeInMillis to end.timeInMillis
    }

    val presets = listOf(
        Triple("本月", monthRange(), "本月"),
        Triple("最近 7 天", rangeFor(7), "近 7 天"),
        Triple("最近 30 天", rangeFor(30), "近 30 天"),
        Triple("今天", rangeFor(1), "今天")
    )

    val fmt = SimpleDateFormat("MM.dd", Locale.CHINA)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "统计面板",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = onReset) {
                    Text("恢复年/月/日", color = MaterialTheme.colorScheme.primary)
                }
            }

            presets.forEach { (label, range, title) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .clickable { onSelect(range, title) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Insights,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 12.dp)
                    )
                    Column {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "${fmt.format(range.first)} - ${fmt.format(range.second)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
