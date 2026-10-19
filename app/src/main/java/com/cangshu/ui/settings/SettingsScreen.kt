package com.cangshu.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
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
import com.cangshu.ui.components.CangshuChip
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.LoadingOverlay
import com.cangshu.ui.components.SetNowButton
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.theme.BackgroundState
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
 * 设置页：
 * ① 常规设置（占位，可扩展）
 * ② 快捷记账（磁贴一键识别支付页 + 一次性设置引导）
 * ③ 缓存管理（清除缓存）
 * ④ 关于软件（作者：别凶小怪兽）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenCategory: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenInterfaceTheme: () -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as CangshuApp

    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.0"
        } catch (e: Exception) {
            "1.0"
        }
    }

    var storageUsage by remember { mutableStateOf(app.storageUsage()) }
    var showClearConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 每日耗尽预算（响应式：弹窗保存后立即刷新）
    val dailyBudget by app.dailyBudgetConfigStore.dailyBudget.collectAsState()
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showChangelog by remember { mutableStateOf(false) }

    /**
     * 清除图片缓存：只删数据库未引用的孤儿文件，绝不动用户已保存的图片。
     * 旧实现直接删空 filesDir/images，而藏书主图 / 附加图 / 账单截图都存在这里，会永久丢图。
     */
    fun clearCache() {
        scope.launch {
            val removed = withContext(Dispatchers.IO) {
                val referenced = app.referencedImagePaths()
                ImageStorage.deleteOrphans(context, referenced)
            }
            storageUsage = app.storageUsage()
            Toast.makeText(
                context,
                if (removed > 0) "已清除 $removed 个未使用的图片" else "没有可清除的缓存",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // ---- 数据备份：导出 / 导入（SAF 系统文件选择器，无需存储权限） ----
    var showImportConfirm by remember { mutableStateOf(false) }
    var backupBusy by remember { mutableStateOf(false) }

    fun backupFileName(): String =
        "cangshu-backup-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.CHINA)
            .format(java.util.Date()) + ".zip"

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupBusy = true
                val result = DataBackup.export(context, app.assetRepository, app.billRepository, uri)
                backupBusy = false
                result.onSuccess { n ->
                    Toast.makeText(context, "已导出 $n 条记录（含图片）", Toast.LENGTH_LONG).show()
                }.onFailure { e ->
                    Toast.makeText(context, "导出失败：${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                backupBusy = true
                val result = DataBackup.import(context, app.assetRepository, app.billRepository, uri)
                backupBusy = false
                storageUsage = app.storageUsage()
                result.onSuccess { n ->
                    Toast.makeText(context, "已导入 $n 条记录", Toast.LENGTH_LONG).show()
                }.onFailure { e ->
                    Toast.makeText(context, "导入失败：${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "设置",
                        style = MaterialTheme.typography.displayLarge,
                        color = textL1()
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ① 常规设置（版本号点击查看本版更新内容）
            SettingsCard(title = "常规") {
                SettingsRow(
                    title = "版本号",
                    onClick = { showChangelog = true },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "v$versionName · 更新内容",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }

            // ① 界面与主题（浅色深色切换 + 背景与颜色调节，点入子页设置，全局生效）
            SettingsCard(title = "界面与主题", onClick = onOpenInterfaceTheme) {
                SettingsRow(
                    title = "浅色深色 · 主题背景",
                    subtitle = "${themeMode.label} · ${BackgroundState.config.type.label}背景",
                    trailing = {
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = textL2()
                        )
                    }
                )
            }

            // 每日耗尽（预算 + 记账页进度条）
            SettingsCard(title = "每日耗尽") {
                Text(
                    text = "设置每日消费预算，记账页顶部实时显示今日消耗进度；临近额度变橙，超支变红。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                SettingsRow(
                    title = "每日预算",
                    subtitle = if (dailyBudget > 0) {
                        "${formatCurrency(dailyBudget)} / 天"
                    } else {
                        "未设置 · 记账页不显示进度条"
                    },
                    trailing = {
                        SetNowButton(
                            onClick = { showBudgetDialog = true },
                            label = if (dailyBudget > 0) "修改" else "设置"
                        )
                    }
                )
            }

            // ② 藏书专项配置
            SettingsCard(title = "藏书") {
                SettingsNavRow(
                    icon = { Icon(Icons.Outlined.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    title = "状态设置",
                    subtitle = "自定义藏书状态（最多 4 个）",
                    showDivider = true,
                    onClick = onOpenStatus
                )
                SettingsNavRow(
                    icon = { Icon(Icons.Outlined.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    title = "分类设置",
                    subtitle = "自定义藏书分类（无上限）",
                    onClick = onOpenCategory
                )
            }

            // ② 快捷记账（主推选付款截图 OCR，无障碍读支付页为可开关的实验选项）
            SettingsCard(title = "快捷记账") {
                Text(
                    text = "付款后截一张图，点记账页右上角相机图标（或下拉通知栏点「快捷记账」磁贴），选这张支付截图，金额、商户、支付方式自动识别并填入新账单。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                QuickAccountSetupSection()
            }

            // ③ 缓存管理
            SettingsCard(title = "缓存管理") {
                SettingsRow(
                    title = "图片缓存",
                    subtitle = storageUsage,
                    icon = {
                        Icon(
                            Icons.Outlined.Storage,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailing = {
                        SetNowButton(
                            onClick = { showClearConfirm = true },
                            label = "清除"
                        )
                    }
                )
            }

            // ③ 数据备份（导出 zip 含图片 / 导入合并恢复 / 定时自动备份）
            SettingsCard(title = "数据备份") {
                Text(
                    text = "注意：所有数据只存在本机，卸载或换机会丢失。请定期导出备份。",
                    style = MaterialTheme.typography.bodySmall,
                    color = SystemOrange,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton(
                        onClick = { exportLauncher.launch(backupFileName()) },
                        enabled = !backupBusy,
                        modifier = Modifier.weight(1f),
                        tinted = true
                    ) {
                        Text(if (backupBusy) "处理中…" else "导出备份", maxLines = 1, color = Color.White)
                    }
                    GlassButton(
                        onClick = { showImportConfirm = true },
                        enabled = !backupBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("导入恢复", maxLines = 1, color = textL1())
                    }
                }

                // 定时自动备份（每日 / 每周，冷启动到期即导出）
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = glassSeparator())
                Spacer(Modifier.height(4.dp))
                val autoMode by app.autoBackupConfigStore.mode.collectAsState()
                SettingsRow(
                    title = "定时自动备份",
                    subtitle = AutoBackup.lastBackupText(app.autoBackupConfigStore)
                        ?.let { "上次：$it" }
                        ?: "备份位置：${AutoBackup.describeLocation(context)}",
                    trailing = {
                        CangshuSwitch(
                            checked = autoMode != AutoBackupConfigStore.Mode.OFF,
                            onCheckedChange = { on ->
                                app.autoBackupConfigStore.setMode(
                                    if (on) AutoBackupConfigStore.Mode.DAILY else AutoBackupConfigStore.Mode.OFF
                                )
                            }
                        )
                    }
                )
                if (autoMode != AutoBackupConfigStore.Mode.OFF) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AutoBackupConfigStore.Mode.DAILY, AutoBackupConfigStore.Mode.WEEKLY)
                            .forEach { m ->
                                CangshuChip(
                                    label = m.label,
                                    selected = autoMode == m,
                                    onClick = { app.autoBackupConfigStore.setMode(m) }
                                )
                            }
                    }
                }
            }

            // ④ 关于软件（点击进入详情页）
            SettingsCard(title = "关于软件", onClick = onOpenAbout) {
                SettingsRow(
                    title = "别凶小怪兽",
                    subtitle = "由 别凶小怪兽 著作 · 藏书书里的生活",
                    icon = {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    trailing = {
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = textL2()
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "藏书 Cangshu v$versionName · 数据全部存储在本机，无任何网络上传",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 数据导出 / 导入统一 loading 遮罩
        LoadingOverlay(visible = backupBusy, text = "正在处理…")
        }
    }

    // 每日耗尽预算编辑弹窗
    if (showBudgetDialog) {
        DailyBudgetDialog(
            initial = dailyBudget,
            onSave = {
                app.dailyBudgetConfigStore.setDailyBudget(it)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false }
        )
    }

    // 本版更新内容
    if (showChangelog) {
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text("v$versionName 更新内容") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ChangelogItem("付款截图识别", "微信/支付宝转账与支付成功页的金额、商户现在能认出来；大字「¥」被读成字母或星号时不再整页丢金额；状态栏的「微信」不再把支付宝判成微信；成功页下方一整屏广告也不会冒充实付金额")
                    ChangelogItem("识别失败会说话", "截图没认出金额时明确提示缺哪个字段，不再空着表单让你猜是没识别还是没点到")
                    ChangelogItem("弹窗观感", "底部弹窗改成不透光的圆角卡片：修掉圆角外残留的白色小三角、收起后的方形影子，以及右下角图标旁的半透明高亮")
                    ChangelogItem("流畅度", "页面卡片不再逐张做实时背景折射，壁纸模糊改成加载时一次算好，长列表滚动与中低端机明显减负")
                    ChangelogItem("必填标签", "星号改到标题后面并合成一个整体，读屏软件不再念成「星 金额」，表单必填项也终于能被自动化用例点到")
                }
            },
            confirmButton = {
                TextButton(onClick = { showChangelog = false }) { Text("好") }
            }
        )
    }

    // 清除缓存二次确认：文案明确说明不会删除已保存的图片
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("清除图片缓存？") },
            text = {
                Text(
                    "仅删除未被任何藏书或账单引用的图片；你已保存的藏书主图、附加图和账单截图不受影响。",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    clearCache()
                }) { Text("清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("取消") }
            }
        )
    }

    // 导入前确认：说明合并策略（同 id 覆盖，其余保留），避免误以为会清空现有数据
    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = { showImportConfirm = false },
            title = { Text("导入备份？") },
            text = {
                Text(
                    "导入将与现有数据合并：相同记录会被备份覆盖，现有其他记录保留不动。建议先导出一份当前数据。",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showImportConfirm = false
                    importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                }) { Text("选择备份文件") }
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirm = false }) { Text("取消") }
            }
        )
    }
}
