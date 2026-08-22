package com.cangshu.ui.wishlist

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Asset
import com.cangshu.domain.copyWithTimestamp
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.formatCurrency
import com.cangshu.viewmodel.AssetViewModel

/**
 * 心愿 Tab（对齐 iOS WishlistView）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishlistScreen(
    viewModel: AssetViewModel,
    onAddWish: () -> Unit,
    onOpenWish: (Asset) -> Unit,
    onConverted: () -> Unit
) {
    // 注意：isAsset 视角由 MainActivity 在 Tab 切换时中心化控制（心愿 Tab = false）
    val wishes by viewModel.assets.collectAsState()
    val totalValue = wishes.filter { !it.excludeFromTotal }.sumOf { it.price }

    var sortByPrice by remember { mutableStateOf(false) }
    var showDetail by remember { mutableStateOf<Asset?>(null) }

    // 进入心愿页时清空藏书页的分类/状态/标签筛选，避免串扰
    LaunchedEffect(Unit) {
        viewModel.categoryFilter.value = null
        viewModel.statusFilter.value = null
        viewModel.tagFilter.value = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "心愿",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                actions = {
                    IconButton(onClick = {
                        sortByPrice = !sortByPrice
                        viewModel.setSortRule(
                            if (sortByPrice) com.cangshu.domain.SortRule.ITEM_VALUE
                            else com.cangshu.domain.SortRule.ADDED_TIME
                        )
                        viewModel.setSortDirection(com.cangshu.domain.SortDirection.DESCENDING)
                    }) {
                        Icon(Icons.Outlined.Sort, contentDescription = "排序")
                    }
                    Text(
                        text = if (sortByPrice) "按价格" else "按时间",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(end = 12.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddWish,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Filled.Add, contentDescription = "新增心愿")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 总览横幅
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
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
                    Column {
                        Text(
                            text = "心愿总价值",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                        )
                        Text(
                            text = formatCurrency(totalValue),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                        Text(
                            text = "数量",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f)
                        )
                        Text(
                            text = "${wishes.size}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            if (wishes.isEmpty()) {
                EmptyState(message = "添加你想拥有的物品")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(wishes, key = { it.id }) { wish ->
                        WishCard(
                            wish = wish,
                            onClick = { showDetail = wish }
                        )
                    }
                }
            }
        }
    }

    // 详情 Sheet
    showDetail?.let { wish ->
        WishDetailSheet(
            wish = wish,
            viewModel = viewModel,
            onDismiss = { showDetail = null },
            onConvert = {
                viewModel.upsert(
                    wish.copy(isAsset = true).copyWithTimestamp()
                )
                showDetail = null
                onConverted()
            },
            onDelete = {
                viewModel.delete(wish)
                showDetail = null
            }
        )
    }
}

@Composable
private fun WishCard(wish: Asset, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            AssetImageView(
                imagePath = wish.imagePath,
                imageData = wish.imageData,
                contentDescription = wish.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            )
            Column(modifier = Modifier.padding(12.dp)) {
                wish.category?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = wish.name.ifBlank { "未命名" },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = formatCurrency(wish.price),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/**
 * 心愿详情 Sheet：查看 / 转为资产 / 删除
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WishDetailSheet(
    wish: Asset,
    viewModel: AssetViewModel,
    onDismiss: () -> Unit,
    onConvert: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            AssetImageView(
                imagePath = wish.imagePath,
                imageData = wish.imageData,
                contentDescription = wish.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .padding(bottom = 16.dp)
            )
            Text(
                text = wish.name.ifBlank { "未命名" },
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = formatCurrency(wish.price),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp)
            )
            wish.notes?.takeIf { it.isNotBlank() }?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp)
                )
            }

            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                ) { Text("删除") }
                Button(
                    onClick = onConvert,
                    modifier = Modifier.weight(1.4f)
                ) { Text("转为资产") }
            }
        }
    }
}
