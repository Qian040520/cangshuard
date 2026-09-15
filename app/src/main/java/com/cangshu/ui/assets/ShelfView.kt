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
 * 书架视图：按分类分组，每组标题 + 组内横向滑动卡片
 * 「把生活，收进书阁」的沉浸式书架体验
 */
@Composable
internal fun ShelfView(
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
internal fun ShelfCard(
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
