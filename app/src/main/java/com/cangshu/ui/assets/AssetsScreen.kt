package com.cangshu.ui.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStats
import com.cangshu.domain.copyWithTimestamp
import com.cangshu.domain.SortDirection
import com.cangshu.domain.SortRule
import com.cangshu.domain.dailyCost
import com.cangshu.domain.shouldCountInDaily
import com.cangshu.ui.components.AssetCard
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.CangshuChip
import com.cangshu.ui.components.CangshuFab
import com.cangshu.ui.components.LabelSearchField
import com.cangshu.ui.components.CangshuSegmentedControl
import com.cangshu.ui.components.CangshuSheet
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassCard
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.GlassTextButton
import com.cangshu.ui.components.OverviewCard
import com.cangshu.ui.components.amountFontScale
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.formatDailyCost
import com.cangshu.ui.components.liquidGlass
import com.cangshu.ui.components.listEntrance
import com.cangshu.ui.components.rememberListEntrance
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.systemFill
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.AmountMStyle
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.theme.textL3
import com.cangshu.viewmodel.AssetViewModel
import com.cangshu.viewmodel.OverviewStats

/**
 * 藏书 Tab 首页（对齐 iOS HomeView）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetsScreen(
    viewModel: AssetViewModel,
    onAddAsset: () -> Unit,
    onOpenAsset: (Asset) -> Unit,
    onEnterMihui: () -> Unit = {}
) {
    val assets by viewModel.assets.collectAsState()
    val overview by viewModel.overview.collectAsState()
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val category by viewModel.categoryFilter.collectAsState()
    val status by viewModel.statusFilter.collectAsState()
    val tag by viewModel.tagFilter.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val haptic = LocalHapticFeedback.current

    var isSearching by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showTagSheet by remember { mutableStateOf(false) }
    var showBatchCategorySheet by remember { mutableStateOf(false) }
    var showBatchTagSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // 书架 / 网格 视图切换（书架 = 分类分组 + 横向滑动）
    var isShelfView by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            if (isSelectionMode) {
                // iOS 编辑态：透明顶栏 + 左右两枚蓝色文字按钮。
                // 原来整条实心主蓝是全 App 唯一的纯色蓝带，与其余磨砂透明顶栏对不上。
                TopAppBar(
                    title = {
                        Text(
                            text = "已选 ${selectedIds.size} 项",
                            style = MaterialTheme.typography.headlineMedium,
                            color = textL1(),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    navigationIcon = {
                        Text(
                            text = "取消",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .rippleClickable(
                                    remember { MutableInteractionSource() },
                                    onClickLabel = "退出批量选择",
                                    onClick = { viewModel.exitSelectionMode() }
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    },
                    actions = {
                        Text(
                            text = "全选",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .rippleClickable(
                                    remember { MutableInteractionSource() },
                                    onClickLabel = "全选",
                                    onClick = { viewModel.selectAll() }
                                )
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent
                    )
                )
            } else if (isSearching) {
                // 搜索模式：浮动标签搜索框（Uiverse Li-Deheng/stupid-jellyfish-61 的 1:1 移植）
                val keyboard = LocalSoftwareKeyboardController.current
                // 模版的搜索键要骑到胶囊上沿外 14dp，顶栏 Surface 会裁掉超出的部分。
                // 给搜索框留 14dp 顶部空间后，顶栏行高按 defaultMinSize 自动长到 68dp：
                // 胶囊落在下半部，上面 14dp 正好容纳搜索键和浮动标签药丸。
                TopAppBar(
                    title = {
                        LabelSearchField(
                            modifier = Modifier.padding(top = 14.dp),
                            value = searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            label = "搜索名称或标签",
                            onSearchClick = { keyboard?.hide() },
                            onClearClick = { viewModel.setSearchQuery("") }
                        )
                    },
                    navigationIcon = {
                        GlassIconButton(
                            icon = Icons.Outlined.Close,
                            description = "关闭搜索",
                            onClick = {
                                viewModel.setSearchQuery("")
                                isSearching = false
                            },
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = "藏书阁",
                            style = MaterialTheme.typography.displayLarge,
                            color = textL1()
                        )
                    },
                    actions = {
                        GlassIconButton(
                            icon = if (isShelfView) Icons.Outlined.GridView else Icons.Outlined.ViewHeadline,
                            description = if (isShelfView) "切换网格视图" else "切换书架视图",
                            onClick = { isShelfView = !isShelfView },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        GlassIconButton(
                            icon = Icons.Outlined.Search,
                            description = "搜索",
                            onClick = { isSearching = true },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent
                    )
                )
            }
        },
        floatingActionButton = {
            if (!isSelectionMode) {
                CangshuFab(onClick = onAddAsset, contentDescription = "新增资产")
            }
        },
        bottomBar = {
            if (isSelectionMode) {
                SelectionBottomBar(
                    onDelete = { showDeleteConfirm = true },
                    onMoveToWishlist = { viewModel.moveSelectedToWishlist() },
                    onCategory = { showBatchCategorySheet = true },
                    onTag = { showBatchTagSheet = true }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            // 书架视图：分类分组 + 组内横向滑动（批量选择/搜索时自动回网格）
            if (isShelfView && !isSelectionMode) {
                ShelfView(
                    assets = assets,
                    overview = overview,
                    viewModel = viewModel,
                    category = category,
                    status = status,
                    activeTag = tag,
                    searchQuery = searchQuery,
                    onShowSort = { showSortSheet = true },
                    onShowTags = { showTagSheet = true },
                    onOpenAsset = onOpenAsset
                )
            } else {
                // 不管有没有商品，都完整展示藏书页布局：顶部 + 总览 + 筛选 + 列表/FAB
                val entranceActive = rememberListEntrance(assets.size)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 88.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                        // 头部：总览 + 筛选（放在网格首行，随内容滚动）
                        AssetsHeader(
                            overviewText = overview,
                            viewModel = viewModel,
                            category = category,
                            status = status,
                            activeTag = tag,
                            onShowSort = { showSortSheet = true },
                            onShowTags = { showTagSheet = true },
                            onEnterSelection = { viewModel.enterSelectionMode() }
                        )
                    }
                    if (assets.isEmpty()) {
                        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(2) }) {
                            EmptyState(
                                message = if (searchQuery.isNotBlank()) "没有匹配的藏书" else "藏书阁还是空的",
                                icon = Icons.Outlined.Book,
                                hint = if (searchQuery.isNotBlank()) "换个关键词试试"
                                else "点右下角 + 收进第一件物品",
                                modifier = Modifier.height(320.dp)
                            )
                        }
                    }
                    itemsIndexed(assets, key = { _, it -> it.id }) { index, asset ->
                        AssetCard(
                            asset = asset,
                            onClick = {
                                if (isSelectionMode) viewModel.toggleSelected(asset.id)
                                else onOpenAsset(asset)
                            },
                            // 长按直达「觅回」3D 藏书预览（卖出/退役走左滑，编辑走详情页）
                            onLongClick = if (isSelectionMode) null else {
                                {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onEnterMihui()
                                }
                            },
                            onMarkStatus = { a, statusRaw ->
                                viewModel.upsert(
                                    a.copy(
                                        status = statusRaw,
                                        isSold = AssetStats.normalizeStatusId(statusRaw) ==
                                            AssetStats.STATUS_SOLD
                                    ).copyWithTimestamp()
                                )
                            },
                            modifier = Modifier
                                .padding(4.dp)
                                .listEntrance(index, entranceActive)
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        SortSheet(
            currentRule = viewModel.sortRule.value,
            currentDirection = viewModel.sortDirection.value,
            onSelect = { rule, direction ->
                viewModel.setSortRule(rule)
                viewModel.setSortDirection(direction)
                showSortSheet = false
            },
            onDismiss = { showSortSheet = false }
        )
    }

    if (showTagSheet) {
        TagFilterSheet(
            tags = viewModel.allTags(),
            selectedTag = tag,
            onSelect = { t ->
                viewModel.setTagFilter(t)
                showTagSheet = false
            },
            onDismiss = { showTagSheet = false }
        )
    }

    if (showBatchCategorySheet) {
        BatchCategorySheet(
            categories = viewModel.availableCategories(),
            onAddCategory = { viewModel.addCategory(it) },
            onSelect = { c ->
                viewModel.setCategoryForSelected(c)
                showBatchCategorySheet = false
            },
            onDismiss = { showBatchCategorySheet = false }
        )
    }

    if (showBatchTagSheet) {
        BatchTagSheet(
            onConfirm = { t ->
                viewModel.addTagForSelected(t)
                showBatchTagSheet = false
            },
            onDismiss = { showBatchTagSheet = false }
        )
    }

    // 批量删除二次确认：删除会连带清理磁盘图片，不可恢复
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除所选资产？") },
            text = { Text("将删除已选 ${selectedIds.size} 项资产及其关联图片，此操作不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSelected()
                    showDeleteConfirm = false
                }) { Text("确认删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            }
        )
    }
}

/**
 * 头部区域：OverviewCard + 分类标签 + 状态筛选 + 操作按钮
 */
@Composable
internal fun AssetsHeader(
    overviewText: com.cangshu.viewmodel.OverviewStats,
    viewModel: AssetViewModel,
    category: String?,
    status: String?,
    activeTag: String?,
    onShowSort: () -> Unit,
    onShowTags: () -> Unit,
    onEnterSelection: () -> Unit
) {
    Column(modifier = Modifier.padding(bottom = 12.dp)) {
        // 藏书阁标语（呼应宣传页「把生活，收进书阁」）
        Text(
            text = "把生活，收进书阁",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = textL2(),
            modifier = Modifier.padding(bottom = 10.dp)
        )
        OverviewCard(stats = overviewText)

        // 操作按钮行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassButton(onClick = onShowSort, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = null, modifier = Modifier.padding(end = 4.dp), tint = textL2())
                Text("排序", color = textL1())
            }
            GlassButton(onClick = onShowTags, modifier = Modifier.weight(1f)) {
                Icon(
                    Icons.AutoMirrored.Outlined.Label,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 4.dp),
                    tint = if (activeTag != null) MaterialTheme.colorScheme.primary
                    else textL2()
                )
                Text(if (activeTag != null) "标签：#$activeTag" else "标签", color = textL1())
            }
            GlassButton(onClick = onEnterSelection, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Checklist, contentDescription = null, modifier = Modifier.padding(end = 4.dp), tint = textL2())
                Text("批量", color = textL1())
            }
        }

        // 分类标签栏（自定义分类，动态；统一 CangshuChip 规格）
        val customCategories by viewModel.categories.collectAsState()
        val categories = listOf<String?>(null) + customCategories
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { c ->
                CangshuChip(
                    label = c ?: "全部",
                    selected = category == c,
                    onClick = { viewModel.setCategory(c) }
                )
            }
        }

        // 状态筛选（自定义状态，动态；2 项时升级为分段控件，多项保持 Chip 滚动）
        val customStatuses by viewModel.statuses.collectAsState()
        val statusOptions = listOf<String?>(null) + customStatuses.map { it.id }
        if (statusOptions.size == 2) {
            CangshuSegmentedControl(
                options = statusOptions.map { s -> if (s == null) "全部状态" else viewModel.statusName(s) },
                selectedIndex = statusOptions.indexOf(status).coerceAtLeast(0),
                onSelect = { viewModel.setStatus(statusOptions[it]) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                statusOptions.forEach { s ->
                    CangshuChip(
                        label = if (s == null) "全部状态" else viewModel.statusName(s),
                        selected = status == s,
                        onClick = { viewModel.setStatus(s) }
                    )
                }
            }
        }
    }
}
