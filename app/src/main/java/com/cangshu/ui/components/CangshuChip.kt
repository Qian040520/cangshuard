package com.cangshu.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.LocalIsDark
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.PRESS_SCALE
import com.cangshu.ui.theme.controlGlassFill
import com.cangshu.ui.theme.segmentThumbFill
import com.cangshu.ui.theme.segmentTrackFill
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2

/**
 * 统一筛选 Chip —— iOS 规范磨砂胶囊
 *
 * 规格：高 32dp · 半高胶囊 · 内边距 H14 · 最小宽 64dp 内容居中
 * - 选中：主蓝磨砂玻璃（liquidGlass tinted 档）+ 白字
 * - 未选中：半透明白磨砂 + 次要灰字
 * - 按压：scale 0.96 + alpha 0.85，无水波纹
 *
 * 材质由 liquidGlass 统一提供；无 Haze source / API<31 时自动退化为静态磨砂，
 * 调用方不需要关心降级。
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
        targetValue = if (pressed) PRESS_SCALE else 1f,
        label = "chipScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) PRESS_ALPHA else 1f,
        label = "chipAlpha"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(scale)
            .alpha(alpha)
            .height(32.dp)
            .then(
                Modifier.liquidGlass(
                    PercentShape50,
                    GlassTier.Compact,
                    tinted = selected,
                    fill = if (selected) Color.Unspecified else controlGlassFill()
                )
            )
            .clip(PercentShape50)
            .rippleClickable(interactionSource, onClick = onClick)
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
 * iOS 风格分段控件 — 2~4 个互斥选项时替代 Chip 横滚
 *
 * 规范：容器半透明白磨砂 + 圆角 12dp；选中滑块浅色 + 圆角 10dp + 横向滑动动画；
 * 文字选中深色 / 未选中灰。
 *
 * 与规范的一处偏离：滑块文字色。规范写「选中黑色/深色」是浅色模式的量；
 * 深色模式下 iOS 的选中块是 #636366 浅灰、其上为白字，
 * 黑字压在该滑块上不可读，故深色档取白色（见 segmentThumbFill 令牌）。
 */
@Composable
fun CangshuSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDark.current
    val trackShape = RoundedCornerShape(CangshuTokens.Radius.seg)
    val thumbShape = RoundedCornerShape(CangshuTokens.Radius.segThumb)

    BoxWithConstraints(
        modifier = modifier
            .height(36.dp)
            // 磨砂轨道：折射真实背景（含自定义壁纸），与底栏/卡片同一材质体系
            .liquidGlass(
                trackShape,
                GlassTier.Compact,
                fill = segmentTrackFill()
            )
            .clip(trackShape)
            .padding(3.dp)
    ) {
        val segmentWidth = maxWidth / options.size.coerceAtLeast(1)
        val thumbOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex.coerceAtLeast(0),
            label = "segThumb"
        )

        // 滑块：浅色磨砂块，切换时横向滑动
        if (selectedIndex >= 0) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .width(segmentWidth)
                    .fillMaxHeight()
                    .clip(thumbShape)
                    .background(segmentThumbFill(), thumbShape)
            )
        }

        Row(modifier = Modifier.fillMaxSize()) {
            options.forEachIndexed { index, option ->
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .alpha(if (pressed) 0.7f else 1f)
                        .rippleClickable(interactionSource, onClick = { onSelect(index) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (index == selectedIndex) {
                            if (isDark) Color.White else textL1()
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
