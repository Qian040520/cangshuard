package com.cangshu.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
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
import com.cangshu.ui.components.PercentShape50
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.viewmodel.AssetViewModel

/**
 * 藏书-分类设置页：自定义分类管理（无数量上限，可新增）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySettingsScreen(
    viewModel: AssetViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val categories by viewModel.categories.collectAsState()
    var newCategory by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("分类设置", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onSurface) },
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
                text = "分类无数量上限（当前 ${categories.size} 个）",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp)
            )

            // 新增分类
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
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = { Text("新分类名称（99+ 无上限）") },
                        singleLine = true,
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    GlassButton(
                        onClick = {
                            if (newCategory.isNotBlank()) {
                                viewModel.addCategory(newCategory)
                                newCategory = ""
                            }
                        },
                        tinted = true,
                        enabled = newCategory.isNotBlank()
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = Color.White)
                        Text("新增", color = Color.White)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 分类列表
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(categories, key = { it }) { item ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CangshuTokens.Radius.md,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 分类名：静态主蓝磨砂胶囊（原 FilterChip 不可点，只是标签）
                            Text(
                                text = item,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        PercentShape50
                                    )
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                            Spacer(Modifier.weight(1f))
                            val delInteraction = remember { MutableInteractionSource() }
                            val delPressed by delInteraction.collectIsPressedAsState()
                            Text(
                                text = "删除",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .alpha(if (delPressed) 0.7f else 1f)
                                    .rippleClickable(
                                        delInteraction,
                                        onClickLabel = "删除分类 $item",
                                        onClick = { pendingDelete = item }
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // 删除确认
    pendingDelete?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除分类") },
            text = { Text("确定删除分类「$name」吗？已有该分类的条目会保留原分类文字。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteCategory(name)
                    pendingDelete = null
                    Toast.makeText(context, "已删除", Toast.LENGTH_SHORT).show()
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }
}
