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
import com.cangshu.ui.components.LoadingOverlay
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.theme.SystemOrange
import com.cangshu.ui.theme.ThemeMode
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.hairline
import com.cangshu.ui.theme.textL1
import com.cangshu.util.AutoBackup
import com.cangshu.util.DataBackup
import com.cangshu.util.ImageStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 每日耗尽预算编辑弹窗：
 * - 只允许数字和一个小数点（最多 8 位）
 * - 保存 0 / 空 = 关闭进度条
 */
@Composable
internal fun DailyBudgetDialog(
    initial: Double,
    onSave: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember {
        mutableStateOf(
            if (initial > 0 && initial == initial.toLong().toDouble()) initial.toLong().toString()
            else if (initial > 0) initial.toString()
            else ""
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("每日预算") },
        text = {
            Column {
                Text(
                    text = "设置后记账页顶部显示「每日耗尽」进度条，今日消费一目了然。清空或填 0 即关闭。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { v ->
                        val sb = StringBuilder()
                        var seenDot = false
                        v.forEach { c ->
                            when {
                                c.isDigit() -> sb.append(c)
                                c == '.' && !seenDot -> { sb.append(c); seenDot = true }
                            }
                        }
                        text = sb.toString().take(8)
                    },
                    label = { Text("金额（元 / 天）") },
                    prefix = { Text("¥") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = cangshuTextFieldColors()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(text.toDoubleOrNull() ?: 0.0) }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
