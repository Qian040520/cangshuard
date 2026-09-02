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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStatus
import com.cangshu.domain.SortDirection
import com.cangshu.domain.SortRule
import com.cangshu.ui.components.AssetCard
import com.cangshu.ui.components.OverviewCard
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.viewmodel.AssetViewModel

/**
 * 藏书 Tab 首页（对齐 iOS HomeView）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetsScreen(
    viewModel: AssetViewModel,
    onAddAsset: () -> Unit,
    onOpenAsset: (Asset) -> Unit
) {
    val assets by viewModel.assets.collectAsState()
    val overview by viewModel.overview.collectAsState()
    val isSelectionMode by viewModel.isSelectionMode.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val category by viewModel.categoryFilter.collectAsState()
    val status by viewModel.statusFilter.collectAsState()
    val tag by viewModel.tagFilter.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    var isSearching by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showTagSheet by remember { mutableStateOf(false) }
    var showBatchCategorySheet by remember { mutableStateOf(false) }
    var showBatchTagSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    title = { Text("已选 ${selectedIds.size} 项") },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.exitSelectionMode() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "关闭")
                        }
                    },
                    actions = {
                        TextButton(onClick = { viewModel.selectAll() }) { Text("全选") }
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
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            viewModel.setSearchQuery("")
                            isSearching = false
                        }) {
                            Icon(Icons.Outlined.Close, contentDescription = "关闭搜索")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = "藏书",
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    actions = {
                        IconButton(onClick = { isSearching = true }) {
                            Icon(Icons.Outlined.Search, contentDescription = "搜索")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent
                    )
                )
            }
        },
        floatingActionButton = {
            if (!isSelectionMode) {
                FloatingActionButton(
                    onClick = onAddAsset,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "新增资产")
                }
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
            // 不管有没有商品，都完整展示藏书页布局：顶部 + 总览 + 筛选 + 列表/FAB
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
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
                items(assets, key = { it.id }) { asset ->
                    AssetCard(
                        asset = asset,
                        onClick = {
                            if (isSelectionMode) viewModel.toggleSelected(asset.id)
                            else onOpenAsset(asset)
                        },
                        modifier = Modifier.padding(4.dp)
                    )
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
        OverviewCard(stats = overviewText)

        // 操作按钮行
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(onClick = onShowSort) {
                Icon(Icons.Outlined.Sort, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                Text("排序")
            }
            OutlinedButton(onClick = onShowTags) {
                Icon(
                    Icons.Outlined.Label,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 4.dp),
                    tint = if (activeTag != null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(if (activeTag != null) "标签：#$activeTag" else "标签")
            }
            OutlinedButton(onClick = onEnterSelection) {
                Text("批量")
            }
        }

        // 分类标签栏（自定义分类，动态）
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
                FilterChip(
                    selected = category == c,
                    onClick = { viewModel.setCategory(c) },
                    label = { Text(c ?: "全部") },
                    colors = cangshuFilterChipColors()
                )
            }
        }

        // 状态筛选（自定义状态，动态）
        val customStatuses by viewModel.statuses.collectAsState()
        val statusOptions = listOf<String?>(null) + customStatuses.map { it.id }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            statusOptions.forEach { s ->
                FilterChip(
                    selected = status == s,
                    onClick = { viewModel.setStatus(s) },
                    label = { Text(if (s == null) "全部状态" else viewModel.statusName(s)) },
                    colors = cangshuFilterChipColors()
                )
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
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BottomBarAction(Icons.Outlined.Delete, "删除", onDelete)
            BottomBarAction(Icons.Outlined.Label, "分类", onCategory)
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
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
                    Icon(Icons.Filled.Add, contentDescription = "新增分类")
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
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
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { if (tagInput.isNotBlank()) onConfirm(tagInput.trim()) },
                modifier = Modifier.fillMaxWidth(),
                enabled = tagInput.isNotBlank()
            ) {
                Text("应用到所选项目")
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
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
            Button(
                onClick = { onSelect(selectedRule, selectedDirection) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("完成")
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
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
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
