package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import com.cangshu.ui.theme.LocalEmphasis

/**
 * 资产卡片（「有数」风格双列网格）：
 * 左上缩略图 + 名称 / 价格（绿色高亮）/ 时长分层排版 + 右上角状态小圆点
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
        cornerRadius = 24.dp,
        elevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            // 左上角缩略图 + 右上角状态圆点
            Box {
                AssetImageView(
                    imagePath = asset.imagePath,
                    imageData = asset.imageData,
                    contentDescription = asset.name,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
                StatusDot(
                    status = asset.status,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            // 信息分层：名称 → 价格（绿）→ 时长/日均
            Column(modifier = Modifier.weight(1f)) {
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
                    color = LocalEmphasis.current,
                    modifier = Modifier.padding(top = 6.dp)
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
                        color = LocalEmphasis.current
                    )
                }
            }
        }
    }
}

/**
 * 右上角状态小圆点（自定义状态按顺序取色；兼容旧固定状态）
 */
@Composable
fun StatusDot(status: String?, modifier: Modifier = Modifier) {
    val index = when {
        status?.startsWith("s") == true -> status.removePrefix("s").toIntOrNull() ?: 0
        else -> AssetStatus.from(status ?: "").ordinal
    }
    Box(
        modifier = modifier
            .size(10.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(5.dp))
            .padding(1.5.dp)
            .background(statusColor(index), RoundedCornerShape(5.dp))
    )
}
