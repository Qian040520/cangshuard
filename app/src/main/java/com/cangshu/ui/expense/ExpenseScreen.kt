package com.cangshu.ui.expense

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Bill
import com.cangshu.domain.BillFilterMode
import com.cangshu.domain.BillSortRule
import com.cangshu.ui.components.BillCard
import com.cangshu.ui.components.CangshuChip
import com.cangshu.ui.components.CangshuFab
import com.cangshu.ui.components.CangshuSheet
import com.cangshu.ui.components.CangshuSegmentedControl
import com.cangshu.ui.components.DailyDepleteBar
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.GlassCard
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.IosOptionGroup
import com.cangshu.ui.components.IosOptionRow
import com.cangshu.ui.components.StatEntry
import com.cangshu.ui.components.StatRow
import com.cangshu.ui.components.SetNowButton
import com.cangshu.ui.components.listEntrance
import com.cangshu.ui.components.rememberListEntrance
import com.cangshu.ui.components.pressEffect
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.glassSeparator
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.viewmodel.ExpenseStats
import com.cangshu.viewmodel.ExpenseViewModel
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
    onQuickSnapshot: () -> Unit
) {
    val bills = viewModel.pagedBills.collectAsLazyPagingItems()
    val stats by viewModel.stats.collectAsState()
    val filterMode by viewModel.filterMode.collectAsState()
    val customRange by viewModel.customRange.collectAsState()
    val dailyBudget by viewModel.dailyBudget.collectAsState()
    val todayExpense by viewModel.todayExpense.collectAsState()

    var showSortSheet by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    // 左上角：当前年月日时间
                    DateTitle()
                },
                actions = {
                    // 右上角：快捷记账（选截图）+ 统计面板 + 排序（液态玻璃图标圆）
                    GlassIconButton(
                        icon = Icons.Outlined.CameraAlt,
                        description = "快捷记账",
                        onClick = onQuickSnapshot,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    GlassIconButton(
                        icon = Icons.Outlined.Insights,
                        description = "统计",
                        onClick = { showStatsSheet = true },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Outlined.Sort,
                        description = "排序",
                        onClick = { showSortSheet = true },
                        modifier = Modifier.padding(end = 4.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        floatingActionButton = {
            CangshuFab(onClick = onAddBill, contentDescription = "新增账单")
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 年/月/日 分层管理（分段控件 + 自定义期间 Chip）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CangshuSegmentedControl(
                    options = BillFilterMode.entries.map { it.label },
                    selectedIndex = if (customRange == null) BillFilterMode.entries.indexOf(filterMode) else -1,
                    onSelect = { viewModel.setFilterMode(BillFilterMode.entries[it]) },
                    modifier = Modifier.weight(1f)
                )
                if (customRange != null) {
                    CangshuChip(
                        label = "自定义 ✕",
                        selected = true,
                        onClick = { viewModel.setCustomRange(null, null) }
                    )
                }
            }

            // 每日耗尽进度条（设置预算后显示）
            if (dailyBudget > 0.0) {
                DailyDepleteBar(
                    spent = todayExpense,
                    budget = dailyBudget,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // 期间切换 + 统计
            StatsHeader(viewModel = viewModel, stats = stats)

            // 相册风格瀑布流（分页加载；首屏卡片交错入场）
            val entranceActive = rememberListEntrance(bills.itemCount)
            // 首屏加载完成且一条都没有才显示空态，避免刷新中途闪「暂无账单」
            if (bills.itemCount == 0 && bills.loadState.refresh is LoadState.NotLoading) {
                EmptyState(
                    message = "暂无账单",
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    hint = "点右下角 + 记一笔"
                )
            } else {
                // 规范账单卡是单行式列表（左缩略图 / 右金额时间），配单列滚动；
                // 原来是双列瀑布流 + 顶部通栏截图
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        count = bills.itemCount,
                        key = bills.itemKey { it.id }
                    ) { index ->
                        bills[index]?.let { bill ->
                            BillCard(
                                bill = bill,
                                onClick = { onOpenBill(bill) },
                                modifier = Modifier.listEntrance(index, entranceActive)
                            )
                        }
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

/** 左上角日期标题：统一 28sp L1「9月6日」+ 小号 L2 年份/星期 */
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
            style = MaterialTheme.typography.displayLarge,
            color = textL1()
        )
        Text(
            text = "${now.get(Calendar.YEAR)}年 · $weekDay",
            style = MaterialTheme.typography.bodySmall,
            color = textL2()
        )
    }
}

/**
 * 期间标题 + 收支统计（标准白卡 + 发丝边，与其余卡片一致）
 */
@Composable
private fun StatsHeader(viewModel: ExpenseViewModel, stats: ExpenseStats) {
    val header by viewModel.headerText.collectAsState()
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        cornerRadius = CangshuTokens.Radius.lg,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column {
            // 期间标题 + 前后切换
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 卡片内的期间导航用细线箭头即可，不加磨砂底盘（底盘给顶栏图标按钮）；
                // 原来的 IconButton 自带水波纹，规范要求全站关闭
                PeriodArrow(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                    description = "上一期间",
                    onClick = { viewModel.goPrevious() }
                )
                Text(
                    text = header,
                    style = MaterialTheme.typography.titleMedium,
                    color = textL1()
                )
                PeriodArrow(
                    icon = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    description = "下一期间",
                    onClick = { viewModel.goNext() }
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = glassSeparator()
            )

            StatRow(
                entries = listOf(
                    StatEntry(label = "总支出", value = formatCurrency(stats.totalExpense), numeric = stats.totalExpense),
                    StatEntry(label = "总收入", value = formatCurrency(stats.totalIncome), numeric = stats.totalIncome),
                    StatEntry(label = "净消费", value = formatCurrency(stats.net), numeric = stats.net)
                )
            )
        }
    }
}

/** 期间导航箭头：无水波纹，按压走规范 0.96 + 0.85 */
@Composable
private fun PeriodArrow(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = Modifier
            .size(40.dp)
            .pressEffect(pressed)
            .rippleClickable(interaction, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(26.dp)
        )
    }
}

/**
 * 排序弹窗（金额 / 时间）。选择只更新本地选中态，点「完成」才应用并关闭，
 * 避免「点一下规则就关窗」导致用户无法继续调整。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSheet(
    current: BillSortRule,
    onSelect: (BillSortRule) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(current) }
    CangshuSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "排序",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            // 规范「单选/选项列表」：每行一个选项，选中项右侧蓝色对勾，组内细分割线
            val rules = listOf(BillSortRule.DATE_DESC, BillSortRule.DATE_ASC, BillSortRule.AMOUNT_DESC, BillSortRule.AMOUNT_ASC)
            IosOptionGroup(
                options = rules.map { it.label },
                selectedIndex = rules.indexOf(selected),
                onSelect = { selected = rules[it] }
            )
            Spacer(Modifier.height(20.dp))
            GlassButton(
                onClick = { onSelect(selected) },
                modifier = Modifier.fillMaxWidth(),
                tinted = true
            ) {
                Text("完成", color = Color.White)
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

    CangshuSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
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
                SetNowButton(
                    onClick = onReset,
                    label = "恢复年/月/日"
                )
            }

            // GlassCard 的 content 是普通 lambda（不是 ColumnScope），
            // 不套 Column 会让所有行画在同一位置 —— 装机实测过四行叠成一坨。
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp
            ) {
                Column {
                    presets.forEachIndexed { i, preset ->
                        val (label, range, title) = preset
                        IosOptionRow(
                            label = label,
                            selected = false,
                            subtitle = "${fmt.format(range.first)} - ${fmt.format(range.second)}",
                            leadingIcon = Icons.Outlined.Insights,
                            trailingChevron = true,
                            showDivider = i != presets.lastIndex,
                            onClick = { onSelect(range, title) }
                        )
                    }
                }
            }
        }
    }
}
