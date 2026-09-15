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
 * 批量修改分类弹窗（动态自定义分类 + 支持新增）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BatchCategorySheet(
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
internal fun BatchTagSheet(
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
internal fun SortSheet(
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
internal fun TagFilterSheet(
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
