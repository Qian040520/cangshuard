package com.cangshu.ui.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.cangshu.domain.Asset
import com.cangshu.domain.AssetStats
import com.cangshu.domain.copyWithTimestamp
import com.cangshu.domain.SortDirection
import com.cangshu.domain.SortRule
import com.cangshu.domain.dailyCost
import com.cangshu.domain.shouldCountInDaily
import com.cangshu.ui.components.AssetCard
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.CangshuChip
import com.cangshu.ui.components.CangshuFab
import com.cangshu.ui.components.CangshuSegmentedControl
import com.cangshu.ui.components.CangshuSheet
import com.cangshu.ui.components.EmptyState
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassCard
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.GlassTextButton
import com.cangshu.ui.components.OverviewCard
import com.cangshu.ui.components.amountFontScale
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.formatDailyCost
import com.cangshu.ui.components.liquidGlass
import com.cangshu.ui.components.GlassTier
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.components.listEntrance
import com.cangshu.ui.components.rememberListEntrance
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.cardGlassFill
import com.cangshu.ui.theme.glassSeparator
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.AmountMStyle
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.theme.textL3
import com.cangshu.viewmodel.AssetViewModel
import com.cangshu.viewmodel.OverviewStats

/**
 * 批量模式底部操作栏 —— iOS 悬浮磨砂工具条
 *
 * 被替换掉的是 Material `Surface(tonalElevation = 3.dp)`：它的 surface tint 会把白卡
 * 染成浅蓝，加上图标竖排 + 文字，是安卓工具栏的形态，和全 App 的 iOS 磨砂语言对不上。
 *
 * 现在：一条悬浮磨砂玻璃条（与卡片/底栏同一 liquidGlass 材质），内部四个等宽**纯文字**
 * 动作，动作之间细分割线，删除取语义红、其余取主蓝；无水波纹，按压只回落透明度。
 * 左右留 12dp、底部留 6dp，让它读起来是浮在 Tab 栏上方的一条工具条，而不是又一块通栏色带。
 */
@Composable
internal fun SelectionBottomBar(
    onDelete: () -> Unit,
    onMoveToWishlist: () -> Unit,
    onCategory: () -> Unit,
    onTag: () -> Unit
) {
    val actions = listOf(
        Triple("删除", onDelete, MaterialTheme.colorScheme.error),
        Triple("分类", onCategory, MaterialTheme.colorScheme.primary),
        Triple("转心愿", onMoveToWishlist, MaterialTheme.colorScheme.primary),
        Triple("标签", onTag, MaterialTheme.colorScheme.primary)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .liquidGlass(
                RoundedCornerShape(CangshuTokens.Radius.md),
                GlassTier.Card,
                fill = cardGlassFill()
            )
    ) {
        actions.forEachIndexed { i, (label, onClick, color) ->
            if (i > 0) {
                Box(
                    Modifier
                        .width(0.5.dp)
                        .height(24.dp)
                        .background(glassSeparator())
                )
            }
            SelectionAction(
                label = label,
                color = color,
                modifier = Modifier.weight(1f),
                onClick = onClick
            )
        }
    }
}

/** 单个文字动作：等宽、居中、无水波纹，按压只回落透明度 */
@Composable
private fun SelectionAction(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .alpha(if (pressed) PRESS_ALPHA else 1f)
            .rippleClickable(interaction, onClickLabel = label, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = color
        )
    }
}
