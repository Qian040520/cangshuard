package com.cangshu.ui.assets

import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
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
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.cardBg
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
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    title = { Text("已选 ${selectedIds.size} 项") },
                    navigationIcon = {
                        GlassIconButton(
                            icon = Icons.Outlined.Close,
                            description = "关闭",
                            onClick = { viewModel.exitSelectionMode() },
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    },
                    actions = {
                        GlassTextButton(
                            text = "全选",
                            tinted = false,
                            onClick = { viewModel.selectAll() },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = MaterialTheme.colorScheme.onPrimary,
                        navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                        actionIconContentColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            } else if (isSearching) {
                // 搜索模式：输入框
                TopAppBar(
                    title = {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            placeholder = { Text("搜索名称或标签") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(RoundedCornerShape(14.dp)),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                focusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                                unfocusedBorderColor = androidx.compose.ui.graphics.Color.Transparent,
                                cursorColor = MaterialTheme.colorScheme.primary,
                                focusedTextColor = textL1(),
                                unfocusedTextColor = textL1(),
                                focusedPlaceholderColor = textL3(),
                                unfocusedPlaceholderColor = textL3()
                            )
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
 * 书架视图：按分类分组，每组标题 + 组内横向滑动卡片
 * 「把生活，收进书阁」的沉浸式书架体验
 */
@Composable
private fun ShelfView(
    assets: List<Asset>,
    overview: OverviewStats,
    viewModel: AssetViewModel,
    category: String?,
    status: String?,
    activeTag: String?,
    searchQuery: String,
    onShowSort: () -> Unit,
    onShowTags: () -> Unit,
    onOpenAsset: (Asset) -> Unit
) {
    // 按分类分组（空分类归入「未分类」），组内保持列表排序
    val grouped = assets.groupBy { it.category?.takeIf { c -> c.isNotBlank() } ?: "未分类" }
    val searchQueryBlank = searchQuery.isBlank()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item(key = "shelf_header") {
            AssetsHeader(
                overviewText = overview,
                viewModel = viewModel,
                category = category,
                status = status,
                activeTag = activeTag,
                onShowSort = onShowSort,
                onShowTags = onShowTags,
                onEnterSelection = { viewModel.enterSelectionMode() }
            )
        }

        if (assets.isEmpty()) {
            item(key = "shelf_empty") {
                EmptyState(
                    message = if (searchQueryBlank) "藏书阁还是空的" else "没有匹配的藏书",
                    icon = Icons.Outlined.Book,
                    hint = if (searchQueryBlank) "点右下角 + 收进第一件物品" else "换个关键词试试",
                    modifier = Modifier.height(320.dp)
                )
            }
        }

        grouped.forEach { (groupLabel, groupAssets) ->
            item(key = "shelf_group_$groupLabel") {
                Column {
                    // 分组标题：分类名 + 件数 + 小计
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = groupLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = textL1()
                            )
                            Spacer(Modifier.padding(end = 8.dp))
                            Text(
                                text = "${groupAssets.size} 件",
                                style = MaterialTheme.typography.bodySmall,
                                color = textL3()
                            )
                        }
                        Text(
                            text = "小计 ${formatCurrency(groupAssets.sumOf { it.price })}",
                            style = MaterialTheme.typography.bodySmall,
                            color = textL3()
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    // 组内横向滑动卡片
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(groupAssets, key = { it.id }) { asset ->
                            ShelfCard(asset = asset, onClick = { onOpenAsset(asset) })
                        }
                    }
                }
            }
        }

        // 底部留白避让 FAB
        item(key = "shelf_footer") { Spacer(Modifier.height(80.dp)) }
    }
}

/**
 * 书架卡片：竖版紧凑布局（图 + 名 + 价格 + 日均胶囊）
 */
@Composable
private fun ShelfCard(
    asset: Asset,
    onClick: () -> Unit
) {
    GlassCard(
        onClick = onClick,
        cornerRadius = 16.dp
    ) {
        Column(modifier = Modifier.padding(10.dp).width(130.dp)) {
            AssetImageView(
                imagePath = asset.imagePath,
                contentDescription = asset.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
                cornerRadius = 10.dp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = asset.name.ifBlank { "未命名" },
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                ),
                color = textL1(),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            val priceText = formatCurrency(asset.price)
            Text(
                text = priceText,
                style = AmountMStyle.copy(
                    fontSize = AmountMStyle.fontSize * amountFontScale(priceText)
                ),
                color = textL1(),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            // 服役中才显示日均
            if (asset.shouldCountInDaily) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatDailyCost(asset.dailyCost),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 头部区域：OverviewCard + 分类标签 + 状态筛选 + 操作按钮
 */
@Composable
private fun AssetsHeader(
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
            style = MaterialTheme.typography.bodySmall,
            color = textL3(),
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

/**
 * 批量模式底部操作栏（对齐 iOS：删除 / 分类 / 标签 / 转心愿）
 */
@Composable
private fun SelectionBottomBar(
    onDelete: () -> Unit,
    onMoveToWishlist: () -> Unit,
    onCategory: () -> Unit,
    onTag: () -> Unit
) {
    Surface(
        color = cardBg(),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BottomBarAction(Icons.Outlined.Delete, "删除", onDelete)
            BottomBarAction(Icons.AutoMirrored.Outlined.Label, "分类", onCategory)
            BottomBarAction(Icons.Outlined.FavoriteBorder, "转心愿", onMoveToWishlist)
            BottomBarAction(Icons.Outlined.Sell, "标签", onTag)
        }
    }
}

@Composable
private fun BottomBarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * 批量修改分类弹窗（动态自定义分类 + 支持新增）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchCategorySheet(
    categories: List<String>,
    onAddCategory: (String) -> Unit,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var newCategory by remember { mutableStateOf("") }
    CangshuSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "批量设置分类",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newCategory,
                    onValueChange = { newCategory = it },
                    label = { Text("新增分类（无上限）") },
                    singleLine = true,
                    colors = cangshuTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    if (newCategory.isNotBlank()) {
                        onAddCategory(newCategory.trim())
                        newCategory = ""
                    }
                }) {
                    Icon(Icons.Outlined.Add, contentDescription = "新增分类")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .clickable { onSelect(null) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "清除分类",
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            categories.forEach { c ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .clickable { onSelect(c) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = c,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}

/**
 * 批量添加标签弹窗
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchTagSheet(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var tagInput by remember { mutableStateOf("") }
    CangshuSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "批量添加标签",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            OutlinedTextField(
                value = tagInput,
                onValueChange = { tagInput = it },
                label = { Text("标签名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = cangshuTextFieldColors()
            )
            Spacer(Modifier.height(12.dp))
            GlassButton(
                onClick = { if (tagInput.isNotBlank()) onConfirm(tagInput.trim()) },
                modifier = Modifier.fillMaxWidth(),
                tinted = true,
                enabled = tagInput.isNotBlank()
            ) {
                Text("应用到所选项目", color = Color.White)
            }
        }
    }
}

/**
 * 排序弹窗（7 排序 + 正序/倒序，ModalBottomSheet）。
 * 选择只更新本地选中态，点「完成」才应用并关闭，避免「选规则即关窗」导致方向选不到。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortSheet(
    currentRule: SortRule,
    currentDirection: SortDirection,
    onSelect: (SortRule, SortDirection) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRule by remember { mutableStateOf(currentRule) }
    var selectedDirection by remember { mutableStateOf(currentDirection) }
    CangshuSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text(
                text = "排序",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            SortRule.entries.forEach { rule ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { selectedRule = rule },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedRule == rule,
                        onClick = { selectedRule = rule }
                    )
                    Text(rule.label, style = MaterialTheme.typography.bodyLarge)
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text("排序方向", style = MaterialTheme.typography.titleSmall)
            SortDirection.entries.forEach { direction ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { selectedDirection = direction },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedDirection == direction,
                        onClick = { selectedDirection = direction }
                    )
                    Text(direction.label, style = MaterialTheme.typography.bodyLarge)
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassButton(
                onClick = { onSelect(selectedRule, selectedDirection) },
                modifier = Modifier.fillMaxWidth(),
                tinted = true
            ) {
                Text("完成", color = Color.White)
            }
        }
    }
}

/**
 * 标签筛选弹窗（ModalBottomSheet，空标签时显示占位）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TagFilterSheet(
    tags: List<String>,
    selectedTag: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    CangshuSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "标签筛选",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (tags.isEmpty()) {
                Text(
                    text = "暂无标签，去资产详情中添加吧",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                // 「全部」选项
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable { onSelect(null) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selectedTag == null,
                        onClick = { onSelect(null) }
                    )
                    Text("全部", style = MaterialTheme.typography.bodyLarge)
                }
                // 各标签
                tags.forEach { t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable { onSelect(t) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedTag == t,
                            onClick = { onSelect(t) }
                        )
                        Text("#$t", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
