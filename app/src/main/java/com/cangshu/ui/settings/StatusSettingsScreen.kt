package com.cangshu.ui.settings

import android.widget.Toast
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassCard
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.StatusDot
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.textL1
import com.cangshu.viewmodel.AssetViewModel

/**
 * 藏书-状态设置页：自定义状态管理（最多 4 个，可新增、改名）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusSettingsScreen(
    viewModel: AssetViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val statuses by viewModel.statuses.collectAsState()
    var newName by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<com.cangshu.data.config.StatusItem?>(null) }
    var editName by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("状态设置", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onSurface) },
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
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "最多可设置 4 个状态（当前 ${statuses.size}/4）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // 新增状态
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = CangshuTokens.Radius.lg,
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("新状态名称") },
                        singleLine = true,
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.weight(1f),
                        enabled = statuses.size < 4
                    )
                    Spacer(Modifier.width(8.dp))
                    GlassButton(
                        onClick = {
                            val ok = viewModel.addStatus(newName)
                            if (ok) {
                                newName = ""
                                if (statuses.size < 4) {
                                    // 已存在同名称时静默；新增成功提示
                                }
                            } else {
                                Toast.makeText(context, "已达上限（最多 4 个状态），无法继续新增", Toast.LENGTH_SHORT).show()
                            }
                        },
                        tinted = true,
                        enabled = newName.isNotBlank() && statuses.size < 4
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = Color.White)
                        Text("新增", color = Color.White)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 状态列表（改名）
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(statuses, key = { it.id }) { item ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CangshuTokens.Radius.md,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusDot(item.id)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textL1(),
                                modifier = Modifier.weight(1f)
                            )
                            val renameInteraction = remember { MutableInteractionSource() }
                            val renamePressed by renameInteraction.collectIsPressedAsState()
                            Text(
                                text = "改名",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .alpha(if (renamePressed) 0.7f else 1f)
                                    .rippleClickable(
                                        renameInteraction,
                                        onClickLabel = "改名 ${item.name}",
                                        onClick = {
                                            editing = item
                                            editName = item.name
                                        }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // 改名对话框
    editing?.let { target ->
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("修改状态名称") },
            text = {
                OutlinedTextField(
                    value = editName,
                    onValueChange = { editName = it },
                    label = { Text("状态名称") },
                    singleLine = true,
                    colors = cangshuTextFieldColors()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (editName.isNotBlank()) {
                        viewModel.renameStatus(target.id, editName)
                    }
                    editing = null
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("取消") }
            }
        )
    }
}
