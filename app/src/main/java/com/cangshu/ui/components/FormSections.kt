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
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.cardGlassFill
import com.cangshu.ui.theme.controlGlassFill
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2

/**
 * 表单分组标题：主蓝小竖条 + 15sp SemiBold 标题 + 控件档磨砂底
 */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    container: Boolean = true
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (container) {
                    Modifier
                        .liquidGlass(shape, GlassTier.Compact, fill = controlGlassFill())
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
 * 必填标签：字段名 + 红色 *（iOS 习惯星号后置）。
 *
 * 必须是**一个** Text：拆成「 *」+「金额」两个 TextView 会让无障碍读成「* 金额」，
 * 也让 `onNodeWithText("金额 *")` 这类选择器全部落空——UI 用例从 v1.0.1 起就一直没跑到这几个字段。
 */
@Composable
fun RequiredLabel(text: String) {
    val errorColor = MaterialTheme.colorScheme.error
    Text(
        buildAnnotatedString {
            append(text)
            withStyle(SpanStyle(color = errorColor, fontWeight = FontWeight.Bold)) {
                append(" *")
            }
        }
    )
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
 *
 * 容器是卡片档磨砂玻璃（大圆角），与其余分组卡同一材质；点击走无水波纹的
 * rippleClickable，按压只回落透明度。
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
    val headerInteraction = remember { MutableInteractionSource() }
    val headerPressed by headerInteraction.collectIsPressedAsState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                RoundedCornerShape(CangshuTokens.Radius.md),
                GlassTier.Card,
                fill = cardGlassFill()
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (headerPressed) PRESS_ALPHA else 1f)
                .rippleClickable(headerInteraction, onClick = onToggle)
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
