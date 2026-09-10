package com.cangshu.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2

/**
 * 表单分组标题：主蓝小竖条 + 15sp SemiBold 标题，浅灰底通栏区分功能区块
 */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    container: Boolean = true
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (container) {
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                } else Modifier
            )
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(14.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = textL1(),
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

/**
 * 必填标签：红色 * 加粗在标题前方 + 字段名
 */
@Composable
fun RequiredLabel(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = " *",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
        )
        Text(text)
    }
}

/**
 * 带左右渐变遮罩的横向滚动行：内容超出屏幕时两侧渐隐提示可滑动
 */
@Composable
fun FadeScrollRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(8.dp),
    fadeWidth: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable RowScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    val showLeft by remember {
        derivedStateOf { scrollState.value > 4 }
    }
    val showRight by remember {
        derivedStateOf { scrollState.value < scrollState.maxValue - 4 }
    }
    val bg = cardBg()

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(contentPadding),
            horizontalArrangement = horizontalArrangement,
            content = content
        )
        // 左侧渐变遮罩：滚动离开起点后浮现（纯视觉层，触摸穿透到内容）
        if (showLeft) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(end = fadeWidth)
                    .background(
                        Brush.horizontalGradient(0f to bg, 1f to Color.Transparent)
                    )
            )
        }
        // 右侧渐变遮罩：未滚动到底时浮现
        if (showRight) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(start = fadeWidth)
                    .background(
                        Brush.horizontalGradient(0f to Color.Transparent, 1f to bg)
                    )
            )
        }
    }
}

/**
 * 折叠面板：长表单收纳次要模块，点击标题展开/收起，箭头随状态旋转
 */
@Composable
fun CollapsibleSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggle
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = textL1(),
                modifier = Modifier.weight(1f)
            )
            badge?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = tween(220),
                label = "collapseArrow"
            )
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                tint = textL2(),
                modifier = Modifier
                    .size(22.dp)
                    .rotate(rotation)
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(200)) + expandVertically(tween(220)),
            exit = fadeOut(tween(180)) + shrinkVertically(tween(200))
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                content()
            }
        }
    }
}

/**
 * 现代单选项：20dp 圆环 + 选中主蓝圆心填充，整行可点击
 */
@Composable
fun CangshuRadioOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Transparent)
                .border(
                    width = if (selected) 6.dp else 1.5.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else textL2().copy(alpha = 0.4f),
                    shape = RoundedCornerShape(50)
                )
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = textL1(),
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}
