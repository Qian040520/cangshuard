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
 * 快捷记账设置区：
 * - 主路径为选付款截图 OCR（无需任何授权）
 * - 无障碍读支付页为可开关的实验选项，默认关闭；打开后显示服务状态与开启入口
 * - 定位授权（可选，无障碍路径静默定位用）
 */
@Composable
internal fun QuickAccountSetupSection() {
    val context = LocalContext.current
    val app = context.applicationContext as CangshuApp
    var autoCaptureEnabled by remember { mutableStateOf(app.quickAccountConfigStore.autoCaptureEnabled) }

    var serviceOn by remember { mutableStateOf(AutoAccountService.isRunning()) }
    var locationGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
        )
    }

    // 从系统「无障碍 / 权限」设置页返回时刷新状态
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                serviceOn = AutoAccountService.isRunning()
                locationGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> locationGranted = granted }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 无障碍读支付页开关（实验性，默认关闭；说明默认折叠，点击展开）
        var detailExpanded by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("无障碍读支付页（实验性）", style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = if (detailExpanded) {
                        "在微信/支付宝付款页下拉通知栏点磁贴，直接读取页面金额。部分手机读不到、且可能影响应用商店审核，默认关闭。"
                    } else {
                        "实验性功能 · 点此查看说明"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { detailExpanded = !detailExpanded }
                )
            }
            CangshuSwitch(
                checked = autoCaptureEnabled,
                onCheckedChange = { checked ->
                    autoCaptureEnabled = checked
                    app.quickAccountConfigStore.autoCaptureEnabled = checked
                }
            )
        }

        // 开关打开后显示无障碍服务状态 + 开启入口 + 定位授权
        if (autoCaptureEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(
                            if (serviceOn) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            RoundedCornerShape(4.dp)
                        )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (serviceOn) "识别服务运行中 · 磁贴直接读支付页"
                    else "识别服务未开启 · 点磁贴会退回截图记账",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton(
                    onClick = {
                        context.startActivity(
                            Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        )
                    },
                    modifier = Modifier.weight(1f),
                    height = 36.dp
                ) {
                    Icon(Icons.Outlined.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp), tint = textL1())
                    Spacer(Modifier.width(6.dp))
                    Text(if (serviceOn) "查看服务" else "开启服务", maxLines = 1, color = textL1())
                }
                GlassButton(
                    onClick = { locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                    modifier = Modifier.weight(1f),
                    height = 36.dp
                ) {
                    Text(if (locationGranted) "定位已授权" else "授权定位", maxLines = 1, color = textL1())
                }
            }
        }

        Text(
            text = "小贴士：截图识别结果先填入表单，确认无误后点「保存」即生成账单卡片；金额识别不到时手动补一下即可。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
