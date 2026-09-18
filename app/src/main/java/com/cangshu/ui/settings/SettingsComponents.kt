package com.cangshu.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.cangshu.AutoAccountService
import com.cangshu.CangshuApp
import com.cangshu.data.config.AutoBackupConfigStore
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassCard
import com.cangshu.ui.components.LoadingOverlay
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.SystemOrange
import com.cangshu.ui.theme.ThemeMode
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.glassSeparator
import com.cangshu.ui.theme.hairline
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.util.AutoBackup
import com.cangshu.util.DataBackup
import com.cangshu.util.ImageStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置页分组 —— iOS 规范形态：灰色分组标题在卡外，下面一张大圆角磨砂卡片
 *
 * 签名保持不变（title + 可选整卡点击 + 内容），所以整页分组一次改到位。
 * 卡片内统一 16dp 横向内边距，行与行之间的细分割线由 [SettingsRow] 自己画，
 * 起点自然缩进到文字左缘 —— 与 iOS 设置列表同一处理。
 */
@Composable
internal fun SettingsCard(
    title: String,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = textL2(),
            modifier = Modifier.padding(start = 16.dp, bottom = 6.dp)
        )
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onClick,
            cornerRadius = CangshuTokens.Radius.md
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                content()
            }
        }
    }
}

/**
 * 设置页通用行 —— 左图标 + 标题 + 副标题 + 右侧任意控件。
 *
 * 规范：整行可点且无水波纹（按压只回落透明度），组内行之间用细分割线、
 * 分割线左侧留缩进。trailing 放开关、蓝色文字或箭头。
 */
@Composable
internal fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null,
    showDivider: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (pressed && onClick != null) PRESS_ALPHA else 1f)
            .then(
                if (onClick != null) Modifier.rippleClickable(interaction, onClick = onClick)
                else Modifier
            )
            .padding(vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon?.let {
                it()
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = textL1()
                )
                if (!subtitle.isNullOrEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = textL2()
                    )
                }
            }
            trailing?.let {
                Spacer(Modifier.width(10.dp))
                it()
            }
        }
        if (showDivider) {
            // 缩进写在 fillMaxWidth 之前，否则只会内缩不会右移起点
            Box(
                Modifier
                    .padding(start = if (icon != null) 46.dp else 0.dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(glassSeparator())
            )
        }
    }
}

/** 导航行（右侧灰色 >）：iOS 设置列表最常见的一档 */
@Composable
internal fun SettingsNavRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    showDivider: Boolean = false,
    onClick: () -> Unit
) {
    SettingsRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        showDivider = showDivider,
        onClick = onClick,
        trailing = {
            Icon(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = textL2()
            )
        }
    )
}

/** 更新内容条目：加粗标题 + 灰色说明 */
@Composable
internal fun ChangelogItem(title: String, description: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
            ),
            color = textL1()
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}
