package com.cangshu.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.cangshu.ui.components.CangshuSegmentedControl
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.theme.BackgroundPrefs
import com.cangshu.ui.theme.BackgroundState
import com.cangshu.ui.theme.BackgroundType
import com.cangshu.ui.theme.ThemeMode
import com.cangshu.util.ImageStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 界面与主题（设置子页）：
 * ① 浅色深色模式 — 拨动开关（深色 on / 浅色 off），附「跟随系统」开关
 * ② 主题设置 — 背景三类型（默认 / 纯色 / 图片）+ 颜色压暗、模糊调节，全局生效
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InterfaceThemeScreen(
    onBack: () -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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

    val systemDark = isSystemInDarkTheme()
    // 当前实际生效的暗色状态（跟随系统时取系统值）
    val darkNow = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("界面与主题", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onSurface) },
                navigationIcon = {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        description = "返回",
                        onClick = onBack,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ① 浅色深色模式（拨动开关，全局生效）
            SettingsCard(title = "浅色深色模式") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("深色模式", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "开启为黑夜配色，关闭为白天配色，全局界面随之变化",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    CangshuSwitch(
                        checked = darkNow,
                        onCheckedChange = { onThemeModeChange(if (it) ThemeMode.DARK else ThemeMode.LIGHT) }
                    )
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("跟随系统", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "随系统白天 / 黑夜自动切换，开启后覆盖上方手动选择",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    CangshuSwitch(
                        checked = themeMode == ThemeMode.SYSTEM,
                        onCheckedChange = {
                            onThemeModeChange(
                                if (it) ThemeMode.SYSTEM
                                else if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
                            )
                        }
                    )
                }
            }

            // ② 主题设置（背景三类型 + 颜色 / 模糊调节，全局生效）
            SettingsCard(title = "主题设置") {
                Text(
                    text = "选择全局背景并调节颜色，全部页面生效",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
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
        }
    }
}
