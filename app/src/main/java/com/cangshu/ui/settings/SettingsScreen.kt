package com.cangshu.ui.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import com.cangshu.ui.components.CangshuSegmentedControl
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.LoadingOverlay
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.theme.BackgroundPrefs
import com.cangshu.ui.theme.BackgroundState
import com.cangshu.ui.theme.BackgroundType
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
import coil3.compose.AsyncImage
import java.io.File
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

    // 自定义背景：系统相册选择器（Photo Picker，无需存储权限），
    // 采样落私有目录后写入 BackgroundState 并切到图片类型，GradientBackground 全局即时生效
    val bgPrefs = remember { BackgroundPrefs(context) }
    val wallpaperPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val path = withContext(Dispatchers.IO) { ImageStorage.saveWallpaper(context, uri) }
                if (path != null) {
                    bgPrefs.setImage(path)
                    bgPrefs.setType(BackgroundType.IMAGE)
                    Toast.makeText(context, "背景已更新，全局生效", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "图片读取失败，请换一张试试", Toast.LENGTH_LONG).show()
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

            // ①.5 背景（参考 QQ 音乐：默认 / 纯色 / 图片三类型，模糊与压暗可调，全局生效）
            SettingsCard(title = "背景") {
                val background = BackgroundState.config
                val wallpaperPath = background.effectiveImagePath()
                CangshuSegmentedControl(
                    options = BackgroundType.entries.map { it.label },
                    selectedIndex = background.type.ordinal,
                    onSelect = { bgPrefs.setType(BackgroundType.entries[it]) },
                    modifier = Modifier.fillMaxWidth()
                )
                when (background.type) {
                    BackgroundType.DEFAULT -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "使用系统默认背景（跟随白天 / 黑夜主题），全部页面生效。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // 切回默认后背景图不再渲染但文件仍占存储，留一个清除入口
                        if (background.imagePath != null) {
                            TextButton(onClick = { bgPrefs.reset(context) }) {
                                Text("清除已存背景图，释放空间")
                            }
                        }
                    }

                    BackgroundType.COLOR -> {
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BackgroundPrefs.PRESET_COLORS.forEachIndexed { i, c ->
                                val selected = background.colorIndex == i
                                Box(
                                    modifier = Modifier
                                        .size(if (selected) 32.dp else 28.dp)
                                        .clip(CircleShape)
                                        .background(c)
                                        .then(
                                            if (selected) Modifier.border(
                                                BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                                                CircleShape
                                            ) else Modifier
                                        )
                                        .clickable { bgPrefs.setColor(i) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            Icons.Outlined.Check,
                                            contentDescription = "已选中",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "颜色压暗 ${(background.dim * 100).toInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = background.dim,
                            onValueChange = { bgPrefs.setDim(it) },
                            valueRange = 0f..0.85f
                        )
                    }

                    BackgroundType.IMAGE -> {
                        Spacer(Modifier.height(12.dp))
                        if (wallpaperPath != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = File(wallpaperPath),
                                    contentDescription = "当前背景预览",
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Column {
                                    Text("自定义背景生效中", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "模糊 ${background.blurDp.toInt()}dp · 压暗 ${(background.dim * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "背景模糊（毛玻璃感）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = background.blurDp,
                                onValueChange = { bgPrefs.setBlur(it) },
                                valueRange = 0f..BackgroundPrefs.MAX_BLUR_DP
                            )
                            Text(
                                "背景压暗（保证内容可读）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = background.dim,
                                onValueChange = { bgPrefs.setDim(it) },
                                valueRange = 0f..0.85f
                            )
                        } else {
                            Text(
                                "从相册选择一张图片作为全局背景，可再调整模糊与压暗程度。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        GlassButton(
                            onClick = {
                                wallpaperPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            tinted = true
                        ) {
                            Text(
                                if (wallpaperPath != null) "更换图片" else "从相册选择",
                                color = Color.White
                            )
                        }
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
