package com.cangshu.ui.assets

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStatus
import com.cangshu.domain.copyWithTimestamp
import com.cangshu.domain.dailyCost
import com.cangshu.domain.serviceDays
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.formatDate
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.viewmodel.AssetViewModel

/**
 * 资产详情 Sheet（查看 / 编辑 / 删除 / 状态切换）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetDetailSheet(
    asset: Asset,
    viewModel: AssetViewModel,
    onDismiss: () -> Unit,
    onEdit: (Asset) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
        ) {
            // 头部图片
            AssetImageView(
                imagePath = asset.imagePath,
                imageData = asset.imageData,
                contentDescription = asset.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .padding(bottom = 16.dp)
            )

            // 名称 + 状态
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = asset.name.ifBlank { "未命名" },
                    style = MaterialTheme.typography.titleLarge
                )
                StatusChip(asset.status)
            }

            // 价格与统计
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailStat("购入价", formatCurrency(asset.price), Modifier.weight(1f))
                DetailStat("市场价", formatCurrency(asset.marketPrice), Modifier.weight(1f))
                DetailStat("服役", "${asset.serviceDays}天", Modifier.weight(1f))
                DetailStat("日均", formatCurrency(asset.dailyCost), Modifier.weight(1f))
            }

            // 详情信息
            Spacer(Modifier.height(16.dp))
            DetailInfo("购买日期", asset.purchaseDate?.let { formatDate(it) } ?: "未设置")
            DetailInfo("类别", asset.category ?: "未分类")
            if (asset.tags.isNotEmpty()) {
                DetailInfo("标签", asset.tags.joinToString(" · "))
            }
            asset.notes?.takeIf { it.isNotBlank() }?.let { DetailInfo("备注", it) }
            if (asset.revenueRecords.isNotEmpty()) {
                DetailInfo("收益记录", asset.revenueRecords.joinToString("；") {
                    "${formatCurrency(it.amount)}${it.date?.let { d -> " @${formatDate(d)}" } ?: ""}"
                })
            }
            if (asset.customFields.isNotEmpty()) {
                DetailInfo("附加项", asset.customFields.joinToString("；") { "${it.key}: ${it.value}" })
            }

            // 操作按钮
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { viewModel.delete(asset); onDismiss() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("删除")
                }
                Button(
                    onClick = { onEdit(asset) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                    Text("编辑")
                }
            }

            // 状态切换（自定义状态，动态）
            Spacer(Modifier.height(12.dp))
            val customStatuses by viewModel.statuses.collectAsState()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                customStatuses.forEach { s ->
                    FilterChip(
                        selected = viewModel.statusMatches(asset.status, s.id),
                        onClick = {
                            val isSold = s.name.contains("卖") || s.name.contains("售")
                            viewModel.upsert(asset.copy(status = s.id, isSold = isSold).copyWithTimestamp())
                        },
                        label = { Text(s.name) },
                        colors = cangshuFilterChipColors()
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusChip(status: String) {
    val label = AssetStatus.from(status).label
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DetailStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun DetailInfo(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(84.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
    }
}
