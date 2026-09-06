package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.hairline
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL3
import com.cangshu.ui.theme.trackColor
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

private val WheelSelectedStyle = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 20.sp,
    fontFeatureSettings = "tnum"
)

private val WheelDimStyle = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    fontFeatureSettings = "tnum"
)

/**
 * 通用滚轮选择器（iOS 闹钟风格，UI 2.2）：
 * LazyColumn + snap 吸附，40dp 行高、可见 5 项；
 * 中心高亮带常驻、上下与卡面同色渐隐、选中行 20sp L1 / 其余 16sp L3；
 * 每经过一格触发 TextHandleMove 级轻震动并回调选中项。
 */
@Composable
fun <T> WheelPicker(
    items: List<T>,
    modifier: Modifier = Modifier,
    initialIndex: Int = 0,
    itemHeight: Dp = 40.dp,
    visibleCount: Int = 5,
    format: (T) -> String = { it.toString() },
    onItemSelected: (T, Int) -> Unit = { _, _ -> }
) {
    val state = rememberLazyListState(
        initialFirstVisibleItemIndex = initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    )
    val haptics = LocalHapticFeedback.current

    // 选中项 = 距视口中心最近的可见项
    val selectedIndex by remember {
        derivedStateOf {
            val layout = state.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { info ->
                abs(info.offset + info.size / 2 - center)
            }?.index ?: 0
        }
    }

    // 每经过一格：轻震动 + 选中回调（drop(1) 跳过初始值，弹窗打开不震）
    LaunchedEffect(state) {
        snapshotFlow { selectedIndex }
            .distinctUntilChanged()
            .drop(1)
            .collect { index ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                items.getOrNull(index)?.let { onItemSelected(it, index) }
            }
    }

    Box(modifier = modifier.height(itemHeight * visibleCount)) {
        val surfaceColor = cardBg()
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(vertical = itemHeight * (visibleCount / 2)),
            flingBehavior = rememberSnapFlingBehavior(lazyListState = state)
        ) {
            itemsIndexed(items) { index, item ->
                val selected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .height(itemHeight)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = format(item),
                        style = if (selected) WheelSelectedStyle else WheelDimStyle,
                        color = if (selected) textL1() else textL3()
                    )
                }
            }
        }

        // 上下渐隐遮罩（与卡面同色，不消费触摸）
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to surfaceColor,
                        0.26f to Color.Transparent,
                        0.74f to Color.Transparent,
                        1f to surfaceColor
                    )
                )
        )

        // 中心高亮带
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(itemHeight)
                .background(trackColor(), RoundedCornerShape(12.dp))
                .border(0.5.dp, hairline(), RoundedCornerShape(12.dp))
        )
    }
}
