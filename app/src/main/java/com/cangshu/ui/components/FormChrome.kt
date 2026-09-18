package com.cangshu.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.ui.theme.Accent
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.controlGlassFill
import com.cangshu.ui.theme.glassSeparator
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2

/**
 * 表单顶栏 —— iOS 规范导航：左 X 圆形磨砂按钮 / 中间标题居中 / 右侧蓝色胶囊「保存」。
 *
 * 三个表单（资产、账单、心愿）共用一份，避免各写一版 TopAppBar 而标题对齐不一致。
 * M3 普通 TopAppBar 的标题槽恒左对齐，所以这里给标题 fillMaxWidth + 居中；
 * 不换 CenterAlignedTopAppBar —— 它把 navigationIcon 槽算进居中位，标题会偏右。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormTopBar(
    title: String,
    onClose: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saveLabel: String = "保存",
    enabled: Boolean = true
) {
    TopAppBar(
        modifier = modifier,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = textL1(),
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth()
            )
        },
        navigationIcon = {
            GlassIconButton(
                icon = Icons.Outlined.Close,
                description = "关闭",
                onClick = onClose,
                modifier = Modifier.padding(start = 8.dp)
            )
        },
        actions = {
            GlassTextButton(
                text = saveLabel,
                onClick = onSave,
                enabled = enabled,
                modifier = Modifier.padding(end = 12.dp)
            )
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent
        )
    )
}

/**
 * 图片位 —— 规范「大圆角磨砂占位 + 中间三角/方/圆图标 + 下方蓝色更换图片按钮」。
 *
 * 无图时画磨砂占位面板 + 三个几何形；有图时交给 [AssetImageView]。
 * 两种状态共用同一圆角与高度，切图时不会跳版式。
 */
@Composable
fun ImagePickerSlot(
    imagePath: String?,
    contentDescription: String,
    actionText: String,
    onPick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp
) {
    val shape = RoundedCornerShape(CangshuTokens.Radius.lg)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.Center
    ) {
        if (imagePath == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlass(shape, GlassTier.Card, fill = controlGlassFill()),
                contentAlignment = Alignment.Center
            ) {
                ImagePlaceholderGlyphs()
            }
        } else {
            AssetImageView(
                imagePath = imagePath,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = CangshuTokens.Radius.lg
            )
        }
        GlassButton(
            onClick = onPick,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
            tinted = true,
            height = 40.dp
        ) {
            Icon(
                imageVector = Icons.Outlined.PhotoCamera,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Color.White
            )
            Spacer(Modifier.width(6.dp))
            Text(actionText, color = Color.White)
        }
    }
}

/** 占位几何形：圆 + 方 + 三角一排（规范「中间三角+方形+圆形图标」） */
@Composable
private fun ImagePlaceholderGlyphs() {
    val tint = textL2()
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.5f))
        )
        Box(
            Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(tint.copy(alpha = 0.35f))
        )
        androidx.compose.foundation.Canvas(Modifier.size(24.dp)) {
            val pad = size.width * 0.08f
            drawPath(
                path = Path().apply {
                    moveTo(size.width / 2f, pad)
                    lineTo(size.width - pad, size.height - pad)
                    lineTo(pad, size.height - pad)
                    close()
                },
                color = tint.copy(alpha = 0.22f)
            )
        }
    }
}

/**
 * 日期/时间选择行 —— 规范「一行，左侧日历图标+文字，右侧『设为当前』蓝色文字」。
 *
 * 资产与账单两个表单原本各写了一份几乎相同的 Row，且都带水波纹 TextButton；
 * 统一到这里后整行无水波纹，蓝色取主蓝而非按钮默认主题色。
 */
@Composable
fun DateFieldRow(
    label: String,
    value: String,
    onPick: () -> Unit,
    onSetNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(CangshuTokens.Radius.sm)
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(shape, GlassTier.Card, fill = controlGlassFill())
            .rippleClickable(interaction, onClickLabel = label, onClick = onPick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.CalendarMonth,
            contentDescription = null,
            tint = Accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = textL2()
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = Accent
            )
        }
        SetNowButton(onClick = onSetNow)
    }
}

/** 行尾蓝色文字按钮：iOS 列表右侧那种纯文字操作（「设为当前」「设置」「修改」），无水波纹 */
@Composable
fun SetNowButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "设为当前"
) {
    val interaction = remember { MutableInteractionSource() }
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
        color = Accent,
        modifier = modifier
            .rippleClickable(interaction, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

/**
 * 详情页信息行 —— 左标签右值 + 行间细分割线（缩进对齐 iOS 设置列表）。
 * 规范「信息区：磨砂背景，行式排列」，分组容器由调用方用 [GlassCard] 提供。
 */
@Composable
fun DetailInfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
    valueColor: Color = Color.Unspecified
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = textL2(),
                modifier = Modifier.width(84.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = if (valueColor != Color.Unspecified) valueColor else textL1(),
                modifier = Modifier.weight(1f)
            )
        }
        if (showDivider) {
            // 缩进必须写在 fillMaxWidth 之前，否则只会内缩不会右移起点
            Box(
                Modifier
                    .padding(start = 16.dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(glassSeparator())
            )
        }
    }
}

/** 详情页底部操作栏：磨砂容器包住「删除 / 编辑」，与内容区分层 */
@Composable
fun DetailActionBar(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                RoundedCornerShape(CangshuTokens.Radius.md),
                GlassTier.Card,
                fill = controlGlassFill()
            )
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}
