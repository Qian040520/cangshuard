package com.cangshu.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.Accent
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.PRESS_SCALE
import com.cangshu.ui.theme.glassSeparator
import com.cangshu.ui.theme.textL2

/**
 * iOS 单选项行 —— 替代 Android 圆圈 RadioButton
 *
 * 规范：每行一个选项，左侧文字，选中项右侧显示蓝色对勾；组内行之间用细分割线，
 * 分割线左侧留缩进（与 iOS 设置列表同一处理）。整行可点，无水波纹。
 *
 * 行高 ≥ 44dp（iOS 最小触控目标）；对勾用 alpha + scale 淡入，不是硬切。
 */
@Composable
fun IosOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = Accent,
    trailingChevron: Boolean = false,
    showDivider: Boolean = true,
    dividerInset: androidx.compose.ui.unit.Dp = if (leadingIcon != null) 52.dp else 16.dp
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val rowAlpha by animateFloatAsState(
        targetValue = if (pressed) PRESS_ALPHA else 1f,
        label = "iosRowAlpha"
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        label = "iosCheckAlpha"
    )
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.6f,
        label = "iosCheckScale"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(rowAlpha)
                .rippleClickable(interactionSource, onClick = onClick)
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = leadingTint,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = textL2()
                    )
                }
            }
            // 行尾二选一：导航行是灰色 >，选择行是选中才出现的蓝色对勾
            if (trailingChevron) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = textL2(),
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = if (selected) "已选择" else null,
                    tint = Accent,
                    modifier = Modifier
                        .size(22.dp)
                        .alpha(checkAlpha)
                        .scale(checkScale)
                )
            }
        }
        if (showDivider) {
            // 缩进必须写在 fillMaxWidth 之前：Compose 的 padding 在尺寸修饰符之后只内缩、不右移起点
            Box(
                Modifier
                    .padding(start = dividerInset)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(glassSeparator())
            )
        }
    }
}

/**
 * iOS 单选组容器 —— 大圆角磨砂卡片包裹一组 IosOptionRow
 *
 * 规范「分组容器：大圆角磨砂卡片，组内行之间用细分割线」。
 * last 索引自动去掉末行分割线，调用方不需要手工判断。
 */
@Composable
fun IosOptionGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 16.dp
    ) {
        Column {
            if (!title.isNullOrEmpty()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = textL2(),
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 2.dp)
                )
            }
            options.forEachIndexed { index, option ->
                IosOptionRow(
                    label = option,
                    selected = index == selectedIndex,
                    onClick = { onSelect(index) },
                    showDivider = index != options.lastIndex
                )
            }
        }
    }
}
