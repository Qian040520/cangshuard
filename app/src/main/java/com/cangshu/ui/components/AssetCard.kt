package com.cangshu.ui.components

import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStatus
import com.cangshu.domain.AssetStats
import com.cangshu.domain.dailyCost
import com.cangshu.domain.serviceDays
import com.cangshu.domain.shouldCountInDaily
import com.cangshu.ui.theme.AmountMStyle
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.theme.textL3
import com.cangshu.ui.theme.trackColor
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val MarkActionWidth = 152.dp

/**
 * 资产卡片（UI 2.2 三段式信息层级）：
 * 76dp 方形 Crop 缩略图 + 状态圆点 ｜ 名称 15sp Medium L1
 * → 金额 16sp SemiBold 主蓝 → 底行 服役天数（L2）/ 日均（L3）两端对齐
 *
 * 传入 onMarkStatus 时支持左滑露出快捷操作（卖出 / 退役），点击后回调并自动收起
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AssetCard(
    asset: Asset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onMarkStatus: ((asset: Asset, statusRaw: String) -> Unit)? = null
) {
    if (onMarkStatus == null) {
        AssetCardBody(asset = asset, onClick = onClick, onLongClick = onLongClick, modifier = modifier)
        return
    }

    val density = LocalDensity.current
    val actionWidthPx = with(density) { MarkActionWidth.toPx() }
    val scope = rememberCoroutineScope()

    val dragState = remember {
        AnchoredDraggableState(
            initialValue = false,
            positionalThreshold = { it * 0.5f },
            velocityThreshold = { with(density) { 125.dp.toPx() } },
            snapAnimationSpec = tween(),
            decayAnimationSpec = exponentialDecay()
        )
    }
    SideEffect {
        dragState.updateAnchors(
            DraggableAnchors {
                false at 0f
                true at -actionWidthPx
            }
        )
    }

    Box(modifier) {
        // 背景操作层（左滑露出）
        Row(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(16.dp))
                .background(trackColor()),
            horizontalArrangement = Arrangement.End
        ) {
            MarkAction(
                text = "卖出",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .width(76.dp)
                    .fillMaxHeight()
            ) {
                scope.launch { dragState.animateTo(false) }
                onMarkStatus(asset, AssetStats.STATUS_SOLD)
            }
            MarkAction(
                text = "退役",
                color = textL3(),
                modifier = Modifier
                    .width(76.dp)
                    .fillMaxHeight()
            ) {
                scope.launch { dragState.animateTo(false) }
                onMarkStatus(asset, AssetStats.STATUS_RETIRED)
            }
        }

        AssetCardBody(
            asset = asset,
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(dragState.requireOffset().roundToInt(), 0) }
                .anchoredDraggable(dragState, Orientation.Horizontal)
        )
    }
}

@Composable
private fun MarkAction(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .background(color.copy(alpha = 0.12f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            ),
            color = color
        )
    }
}

@Composable
private fun AssetCardBody(
    asset: Asset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null
) {
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        elevation = 1.dp,
        // 卡后垫滑动操作层：半透明玻璃会透出操作色，保持实底
        solid = true,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box {
                AssetImageView(
                    imagePath = asset.imagePath,
                    contentDescription = asset.name,
                    modifier = Modifier
                        .size(76.dp)
                        .shadow(2.dp, RoundedCornerShape(12.dp)),
                    cornerRadius = 12.dp,
                    contentScale = ContentScale.Crop
                )
                StatusDot(
                    status = asset.status,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                // 名称独占首行（两列网格下右列很窄，与胶囊同行会把名称挤没）
                Text(
                    text = asset.name.ifBlank { "未命名" },
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = textL1(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                // 价格（主蓝醒目，卡片核心数值；大额按字数缩档防换行）
                val priceText = formatCurrency(asset.price)
                Text(
                    text = priceText,
                    style = AmountMStyle.copy(
                        fontSize = AmountMStyle.fontSize * amountFontScale(priceText)
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                // 底部信息：服役天数、日均胶囊各占一行（两列网格右列窄，同行会互相挤压）
                Text(
                    text = "服役${asset.serviceDays}天",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = textL2(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                // 服役中才显示日均胶囊；退役/卖出的物品谈「每日耗尽」没意义
                if (asset.shouldCountInDaily) {
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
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
    }
}

/**
 * 右上角状态小圆点（自定义状态按顺序取色；兼容旧固定状态）
 */
@Composable
fun StatusDot(status: String?, modifier: Modifier = Modifier) {
    // 先归一化到配置 id：legacy raw（"sold"）直接 removePrefix 会把 "old" 当编号解析失败
    val id = AssetStats.normalizeStatusId(status) ?: ""
    val index = id.removePrefix("s").toIntOrNull()
        ?: AssetStatus.from(status ?: "").ordinal
    Box(
        modifier = modifier
            .size(10.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(5.dp))
            .padding(1.5.dp)
            .background(statusColor(index), RoundedCornerShape(5.dp))
    )
}
