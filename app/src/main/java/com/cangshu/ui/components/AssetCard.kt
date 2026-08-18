package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStatus
import com.cangshu.domain.dailyCost
import com.cangshu.domain.serviceDays
import com.cangshu.ui.theme.StatusInService
import com.cangshu.ui.theme.StatusRetired
import com.cangshu.ui.theme.StatusSold

/**
 * 资产卡片（液态玻璃版，两列网格）：图 + 状态标 + 名称 + 价格 + 服役天数 + 日均消耗
 */
@Composable
fun AssetCard(
    asset: Asset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        cornerRadius = 20.dp,
        elevation = 1.dp
    ) {
        Column {
            // 图片区 + 状态标签
            Box {
                AssetImageView(
                    imagePath = asset.imagePath,
                    imageData = asset.imageData,
                    contentDescription = asset.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.2f)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                )
                StatusBadge(
                    status = asset.status,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                )
            }

            // 内容区
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = asset.name.ifBlank { "未命名" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatCurrency(asset.price),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${asset.serviceDays}天",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "¥${String.format(java.util.Locale.CHINA, "%.2f", asset.dailyCost)}/天",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * 状态标签（右上角彩色 chip）
 */
@Composable
fun StatusBadge(status: String, modifier: Modifier = Modifier) {
    val (label, color) = when (AssetStatus.from(status)) {
        AssetStatus.IN_SERVICE -> "服役中" to StatusInService
        AssetStatus.RETIRED -> "已退役" to StatusRetired
        AssetStatus.SOLD -> "已卖出" to StatusSold
    }
    Box(
        modifier = modifier
            .background(color.copy(alpha = 0.92f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White
        )
    }
}
