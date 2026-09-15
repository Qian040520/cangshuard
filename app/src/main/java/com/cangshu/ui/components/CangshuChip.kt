package com.cangshu.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.Accent
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.systemFill
import com.cangshu.ui.theme.textL2

/**
 * 统一筛选 Chip — 替代 Material3 FilterChip
 *
 * 规格：高 32dp · rFull 胶囊 · 内边距 H14 · 最小宽 64dp 内容居中
 * 选中 = 主蓝实底白字；未选中 = systemFill 实心底 L2 字
 * 按压态 scale 0.96（Apple 全系统统一微交互）
 */
@Composable
fun CangshuChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        label = "chipScale"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        modifier = modifier
            .scale(scale)
            .background(if (selected) Accent else systemFill(), RoundedCornerShape(50))
            .height(32.dp)
    ) {
        // 不能用 fillMaxSize：不可横滚的 Row 里会让首个胶囊吃满整行，挤掉其余胶囊
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .defaultMinSize(minWidth = 64.dp)
                .padding(horizontal = 14.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) Color.White else textL2(),
                maxLines = 1
            )
        }
    }
}

/**
 * iOS 风格分段控件 — 2~3 个互斥选项时替代 Chip 横滚
 *
 * 规格：高 36dp · rFull · 液态玻璃轨道 · 滑块白底（卡片色）带位移动画
 * 选中 = 白底主蓝字；未选中 = L2 灰字
 */
@Composable
fun CangshuSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .height(36.dp)
            // 液态玻璃轨道：折射真实背景（含自定义壁纸），与底栏/图标圆同材质体系
            .liquidGlass(RoundedCornerShape(50), GlassTier.Compact)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex.coerceAtLeast(0),
            label = "segThumb"
        )

        // 滑块（卡片色，rFull，滑动动画）
        if (selectedIndex >= 0) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .background(cardBg(), RoundedCornerShape(50))
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, option ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (index == selectedIndex) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            textL2()
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}
