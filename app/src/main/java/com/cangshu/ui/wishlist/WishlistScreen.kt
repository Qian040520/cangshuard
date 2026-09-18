package com.cangshu.ui.wishlist

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Asset
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.CangshuFab
import com.cangshu.ui.components.CangshuSheet
import com.cangshu.ui.components.DetailActionBar
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.GlassCard
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.RollingAmount
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.listEntrance
import com.cangshu.ui.components.rememberListEntrance
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.theme.AmountMStyle
import com.cangshu.ui.theme.AmountXLStyle
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.theme.textL3
import com.cangshu.viewmodel.AssetViewModel

/**
 * 心愿 Tab（对齐 iOS WishlistView）
 *
 * v3 嵌套心愿：心愿大类（isWishGroup）是可展开的抽屉卡片，
 * 点开弹 BottomSheet，里面是小心愿卡片网格，可继续添加；大类价格 = 子项汇总。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WishlistScreen(
    viewModel: AssetViewModel,
    onAddWish: () -> Unit,
    onOpenWish: (Asset) -> Unit,
    onAddWishToGroup: (Asset) -> Unit,
    onEditWish: (Asset) -> Unit,
    onConverted: () -> Unit
) {
    // 全部心愿（含大类与子项，不受藏书页筛选影响）
    val allWishes by viewModel.allWishes.collectAsState()

    var sortByPrice by remember { mutableStateOf(false) }
    var showDetail by remember { mutableStateOf<Asset?>(null) }
    var openGroup by remember { mutableStateOf<Asset?>(null) }
    var confirmDeleteGroup by remember { mutableStateOf<Asset?>(null) }

    // 进入心愿页时清空藏书页的分类/状态/标签筛选，避免串扰
    LaunchedEffect(Unit) {
        viewModel.categoryFilter.value = null
        viewModel.statusFilter.value = null
        viewModel.tagFilter.value = null
    }

    // 顶层 = 未归属大类的心愿 + 大类本身
    fun displayPrice(wish: Asset): Double =
        if (wish.isWishGroup) {
            allWishes.filter { it.parentWishId == wish.id }.sumOf { it.price }
        } else wish.price

    val topWishes = remember(allWishes, sortByPrice) {
        val list = allWishes.filter { it.parentWishId == null }
        if (sortByPrice) list.sortedByDescending { displayPrice(it) } else list
    }
    val totalValue = allWishes
        .filter { !it.isWishGroup && !it.excludeFromTotal }
        .sumOf { it.price }
    val itemCount = allWishes.count { !it.isWishGroup }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "心愿",
                        style = MaterialTheme.typography.displayLarge,
                        color = textL1()
                    )
                },
                actions = {
                    // 规范：右侧就一个「按时间」文字按钮；原来图标按钮 + 文字标签是
                    // 同一个开关的两半，收成一枚蓝色文字按钮
                    val sortInteraction = remember { MutableInteractionSource() }
                    val sortPressed by sortInteraction.collectIsPressedAsState()
                    Text(
                        text = if (sortByPrice) "按价格" else "按时间",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .alpha(if (sortPressed) PRESS_ALPHA else 1f)
                            .rippleClickable(
                                sortInteraction,
                                onClickLabel = "切换排序方式",
                                onClick = { sortByPrice = !sortByPrice }
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        },
        floatingActionButton = {
            CangshuFab(onClick = onAddWish, contentDescription = "新增心愿")
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // 总览卡：标准白卡 + 主蓝大数字（对齐趋势页「本月支出」模式，靠排版而非色块创造层级）
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                cornerRadius = CangshuTokens.Radius.lg,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "心愿总价值",
                            style = MaterialTheme.typography.labelSmall,
                            color = textL2()
                        )
                        RollingAmount(
                            target = totalValue,
                            style = AmountXLStyle,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "数量",
                            style = MaterialTheme.typography.labelSmall,
                            color = textL2()
                        )
                        Text(
                            text = "$itemCount 件",
                            style = AmountMStyle,
                            color = textL1(),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            if (topWishes.isEmpty()) {
                EmptyState(
                    message = "添加你想拥有的物品",
                    icon = Icons.Outlined.FavoriteBorder,
                    hint = "点右下角 + 写下第一个心愿"
                )
            } else {
                // 首屏心愿卡交错入场
                val entranceActive = rememberListEntrance(topWishes.size)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        topWishes,
                        key = { it.id }
                    ) { wish ->
                        Box(modifier = Modifier.listEntrance(topWishes.indexOf(wish), entranceActive)) {
                            if (wish.isWishGroup) {
                                // 大类抽屉卡：独占整行
                                WishGroupCard(
                                    group = wish,
                                    childCount = allWishes.count { it.parentWishId == wish.id },
                                    total = displayPrice(wish),
                                    onClick = { openGroup = wish }
                                )
                            } else {
                                WishCard(
                                    wish = wish,
                                    onClick = { showDetail = wish }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 心愿详情 Sheet（普通心愿 / 抽屉内小心愿共用）
    showDetail?.let { wish ->
        WishDetailSheet(
            wish = wish,
            viewModel = viewModel,
            onDismiss = { showDetail = null },
            onConvert = {
                viewModel.convertWishToAsset(wish)
                showDetail = null
                onConverted()
            },
            onDelete = {
                viewModel.delete(wish)
                showDetail = null
            }
        )
    }

    // 大类抽屉：子心愿网格 + 继续添加
    openGroup?.let { group ->
        val children = allWishes.filter { it.parentWishId == group.id }
        WishGroupDrawerSheet(
            group = group,
            children = children,
            onDismiss = { openGroup = null },
            onAddChild = { onAddWishToGroup(group) },
            onEditGroup = {
                openGroup = null
                onEditWish(group)
            },
            onRequestDelete = { confirmDeleteGroup = group },
            onChildClick = { showDetail = it }
        )
    }

    // 删除大类确认：子心愿一起删除
    confirmDeleteGroup?.let { group ->
        val childCount = allWishes.count { it.parentWishId == group.id }
        AlertDialog(
            onDismissRequest = { confirmDeleteGroup = null },
            title = { Text("删除大类「${group.name.ifBlank { "未命名" }}」？") },
            text = {
                Text(
                    if (childCount > 0) "组内 $childCount 个小心愿会一起删除。"
                    else "该大类还没有小心愿。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteWishGroup(group)
                    confirmDeleteGroup = null
                    openGroup = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteGroup = null }) { Text("取消") }
            }
        )
    }
}

/**
 * 心愿大类卡（抽屉入口，独占整行）：
 * 封面图 + 名称 + 件数 / 汇总价（子项决定）+ 展开箭头
 */
@Composable
private fun WishGroupCard(
    group: Asset,
    childCount: Int,
    total: Double,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssetImageView(
                imagePath = group.imagePath,
                contentDescription = group.name,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp)),
                cornerRadius = 14.dp
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = group.name.ifBlank { "未命名大类" },
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = textL1(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    // 大类角标
                    Box(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 8.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "大类",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (childCount > 0) "抽屉 · $childCount 个小心愿" else "抽屉 · 还是空的",
                    style = MaterialTheme.typography.bodySmall,
                    color = textL2(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatCurrency(total),
                    style = AmountMStyle,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Icon(
                Icons.Outlined.ExpandMore,
                contentDescription = "展开抽屉",
                tint = textL3()
            )
        }
    }
}

/**
 * 大类抽屉（BottomSheet）：子心愿卡片网格，可继续往里加
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WishGroupDrawerSheet(
    group: Asset,
    children: List<Asset>,
    onDismiss: () -> Unit,
    onAddChild: () -> Unit,
    onEditGroup: () -> Unit,
    onRequestDelete: () -> Unit,
    onChildClick: (Asset) -> Unit
) {
    CangshuSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            // 抽屉头：封面 + 名称 + 编辑 / 删除
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssetImageView(
                    imagePath = group.imagePath,
                    contentDescription = group.name,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    cornerRadius = 12.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = group.name.ifBlank { "未命名大类" },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${children.size} 个小心愿 · 合计 ${formatCurrency(children.sumOf { it.price })}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                GlassIconButton(
                    icon = Icons.Outlined.Edit,
                    description = "编辑大类",
                    onClick = onEditGroup
                )
                Spacer(Modifier.width(8.dp))
                GlassIconButton(
                    icon = Icons.Outlined.Delete,
                    description = "删除大类",
                    onClick = onRequestDelete
                )
            }

            Spacer(Modifier.height(16.dp))

            if (children.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Outlined.Inventory2,
                            contentDescription = null,
                            tint = textL3(),
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "抽屉还是空的，往里面加点心愿吧",
                            style = MaterialTheme.typography.bodySmall,
                            color = textL2(),
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(1),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(children, key = { it.id }) { wish ->
                        WishCard(wish = wish, onClick = { onChildClick(wish) })
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 往抽屉里加小心愿
            GlassButton(
                onClick = onAddChild,
                modifier = Modifier.fillMaxWidth(),
                tinted = true
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text("添加小心愿", color = Color.White)
            }
        }
    }
}

/**
 * 心愿卡片 —— iOS 规范列表行
 *
 * 规范：磨砂玻璃，左侧缩略图圆角，右侧名称 + 价格。
 * 与账单卡同一形态（原来顶部通栏大图 + 下方文字），配合心愿页的单列滚动。
 * 分类作为名称下方的小标签保留。
 */
@Composable
private fun WishCard(wish: Asset, onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssetImageView(
                imagePath = wish.imagePath,
                contentDescription = wish.name,
                modifier = Modifier.size(64.dp),
                cornerRadius = CangshuTokens.Radius.sm
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = wish.name.ifBlank { "未命名" },
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = textL1(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                wish.category?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = formatCurrency(wish.price),
                style = AmountMStyle,
                color = MaterialTheme.colorScheme.primary
            )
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
    CangshuSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            AssetImageView(
                imagePath = wish.imagePath,
                contentDescription = wish.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                cornerRadius = CangshuTokens.Radius.sheet
            )
            Spacer(Modifier.height(16.dp))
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
            DetailActionBar {
                GlassButton(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f)
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
                GlassButton(
                    onClick = onConvert,
                    modifier = Modifier.weight(1.4f),
                    tinted = true
                ) { Text("转为资产", color = Color.White) }
            }
        }
    }
}
