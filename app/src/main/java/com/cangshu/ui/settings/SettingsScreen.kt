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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showChangelog = true }
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("版本号", style = MaterialTheme.typography.bodyLarge)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "v$versionName · 更新内容",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // ① 外观（白天 / 黑夜 / 跟随系统，全局生效）
            SettingsCard(title = "外观") {
                Text(
                    text = "切换白天与黑夜模式，全局界面配色随之变化",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { m ->
                        FilterChip(
                            selected = themeMode == m,
                            onClick = { onThemeModeChange(m) },
                            label = { Text(m.label) },
                            colors = cangshuFilterChipColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 每日耗尽（预算 + 记账页进度条）
            SettingsCard(title = "每日耗尽") {
                Text(
                    text = "设置每日消费预算，记账页顶部实时显示今日消耗进度；临近额度变橙，超支变红。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("每日预算", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = if (dailyBudget > 0) {
                                "${formatCurrency(dailyBudget)} / 天"
                            } else {
                                "未设置 · 记账页不显示进度条"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { showBudgetDialog = true }) {
                        Text(if (dailyBudget > 0) "修改" else "设置")
                    }
                }
            }

            // ② 藏书专项配置
            SettingsCard(title = "藏书") {
                SettingsNavRow(
                    icon = { Icon(Icons.Outlined.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    title = "状态设置",
                    subtitle = "自定义藏书状态（最多 4 个）",
                    onClick = onOpenStatus
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("图片缓存", style = MaterialTheme.typography.bodyLarge)
                            Text(storageUsage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    TextButton(onClick = { showClearConfirm = true }) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("清除")
                    }
                }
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
                HorizontalDivider(color = hairline())
                Spacer(Modifier.height(12.dp))
                val autoMode by app.autoBackupConfigStore.mode.collectAsState()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("定时自动备份", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = AutoBackup.lastBackupText(app.autoBackupConfigStore)
                                ?.let { "上次：$it" }
                                ?: "备份位置：${AutoBackup.describeLocation(context)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    CangshuSwitch(
                        checked = autoMode != AutoBackupConfigStore.Mode.OFF,
                        onCheckedChange = { on ->
                            app.autoBackupConfigStore.setMode(
                                if (on) AutoBackupConfigStore.Mode.DAILY else AutoBackupConfigStore.Mode.OFF
                            )
                        }
                    )
                }
                if (autoMode != AutoBackupConfigStore.Mode.OFF) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AutoBackupConfigStore.Mode.DAILY, AutoBackupConfigStore.Mode.WEEKLY)
                            .forEach { m ->
                                FilterChip(
                                    selected = autoMode == m,
                                    onClick = { app.autoBackupConfigStore.setMode(m) },
                                    label = { Text(m.label) },
                                    colors = cangshuFilterChipColors()
                                )
                            }
                    }
                }
            }

            // ④ 关于软件（点击进入详情页）
            SettingsCard(title = "关于软件", onClick = onOpenAbout) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("别凶小怪兽", style = MaterialTheme.typography.bodyLarge)
                        Text("由 别凶小怪兽 著作 · 藏书书里的生活", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    ChangelogItem("玻璃新规格", "液态玻璃光学对齐新规格：近透明底、上下对称 1.4px 亮边描边、内嵌顶部高光，去除旧式外阴影，质感更透更净")
                    ChangelogItem("底栏升级", "底部 Tab 新增 iOS 风格滑动玻璃指示器；修复切换页面时圆角玻璃条露出白色直角边的问题")
                    ChangelogItem("弹窗霜化", "底部弹窗叠加真实画面内容的磨砂霜化效果并统一顶部圆角，不支持的机型自动回退厚材质")
                    ChangelogItem("细节修复", "统一全局圆角阶、修复浅色输入框隐形、觅回冷启动数据竞态")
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

/**
 * 每日耗尽预算编辑弹窗：
 * - 只允许数字和一个小数点（最多 8 位）
 * - 保存 0 / 空 = 关闭进度条
 */
@Composable
private fun DailyBudgetDialog(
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

/** 更新内容条目：加粗标题 + 灰色说明 */
@Composable
private fun ChangelogItem(title: String, description: String) {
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

@Composable
private fun SettingsCard(
    title: String,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg()),
        border = BorderStroke(0.5.dp, hairline()),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            content()
        }
    }
}

/**
 * 快捷记账设置区：
 * - 主路径为选付款截图 OCR（无需任何授权）
 * - 无障碍读支付页为可开关的实验选项，默认关闭；打开后显示服务状态与开启入口
 * - 定位授权（可选，无障碍路径静默定位用）
 */
@Composable
private fun QuickAccountSetupSection() {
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

@Composable
private fun SettingsNavRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .clickable { onClick() },
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
