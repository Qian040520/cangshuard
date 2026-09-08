package com.cangshu.ui.ai

import android.speech.tts.Voice
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cangshu.ai.ChatMessage
import com.cangshu.ai.Role
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.util.AiTts
import com.cangshu.viewmodel.AiAssistantViewModel

/**
 * AI 助手聊天界面：气泡列表 + 快捷问题 + 输入框。
 * 纯本地规则引擎，数据不出设备。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    viewModel: AiAssistantViewModel,
    onBack: (() -> Unit)? = null
) {
    val messages by viewModel.messages.collectAsState()
    val input by viewModel.input.collectAsState()
    val thinking by viewModel.thinking.collectAsState()
    val name by viewModel.name.collectAsState()
    val ttsEnabled by viewModel.ttsEnabled.collectAsState()
    val ttsVoiceName by viewModel.ttsVoiceName.collectAsState()
    val apiBaseUrl by viewModel.apiBaseUrl.collectAsState()
    val apiKey by viewModel.apiKey.collectAsState()
    val apiModel by viewModel.apiModel.collectAsState()
    val listState = rememberLazyListState()
    var showSettings by remember { mutableStateOf(false) }

    val context = LocalContext.current

    // 初始化 TTS（应用已保存的音色）
    LaunchedEffect(Unit) {
        AiTts.init(context, viewModel.ttsVoiceName.value)
    }

    // 新消息自动滚到底部
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            viewModel.persona.label + " · " + viewModel.persona.tagline,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "助手设置")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { ChatBubble(it) }
                if (thinking) {
                    item { TypingIndicator() }
                }
            }

            QuickQuestions(viewModel.quickQuestions) { viewModel.sendQuick(it) }

            InputBar(
                input = input,
                onInput = { viewModel.input.value = it },
                onSend = { viewModel.send(input) }
            )
        }
    }

    // 助手设置面板
    if (showSettings) {
        AiAssistantSettingsSheet(
            name = name,
            ttsEnabled = ttsEnabled,
            currentVoiceName = ttsVoiceName,
            apiBaseUrl = apiBaseUrl,
            apiKey = apiKey,
            apiModel = apiModel,
            onDismiss = { showSettings = false },
            onNameChange = viewModel::setName,
            onTtsToggle = viewModel::setTtsEnabled,
            onVoiceSelect = viewModel::setTtsVoice,
            onApiBaseUrlChange = viewModel::setApiBaseUrl,
            onApiKeyChange = viewModel::setApiKey,
            onApiModelChange = viewModel::setApiModel
        )
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == Role.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp
                    )
                )
                .background(
                    if (isUser) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                message.text,
                color = if (isUser) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/**
 * AI 思考中指示器 — iMessage 式三点脉冲气泡
 * 参考 Uiverse.io 点加载器（staggered pulse）：7dp 圆点 · 400ms alpha 往返 · 150ms 逐点错峰
 */
@Composable
private fun TypingIndicator() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val transition = rememberInfiniteTransition(label = "typingDot$index")
                    val dotAlpha by transition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(400),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(index * 150)
                        ),
                        label = "typingDotAlpha$index"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(dotAlpha)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickQuestions(
    questions: List<String>,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        questions.forEach { q ->
            FilterChip(
                selected = false,
                onClick = { onSelect(q) },
                label = { Text(q) },
                colors = cangshuFilterChipColors()
            )
        }
    }
}

@Composable
private fun InputBar(
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = onInput,
            modifier = Modifier.weight(1f),
            placeholder = { Text("问问你的藏书和账单…") },
            shape = RoundedCornerShape(24.dp),
            colors = cangshuTextFieldColors(),
            maxLines = 4
        )
        Spacer(Modifier.width(8.dp))
        FilledIconButton(
            onClick = onSend,
            enabled = input.isNotBlank(),
            modifier = Modifier.size(48.dp)
        ) {
            Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "发送")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiAssistantSettingsSheet(
    name: String,
    ttsEnabled: Boolean,
    currentVoiceName: String?,
    apiBaseUrl: String,
    apiKey: String,
    apiModel: String,
    onDismiss: () -> Unit,
    onNameChange: (String) -> Unit,
    onTtsToggle: (Boolean) -> Unit,
    onVoiceSelect: (String?) -> Unit,
    onApiBaseUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onApiModelChange: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    var nameInput by remember { mutableStateOf(name) }
    var apiKeyInput by remember { mutableStateOf(apiKey) }
    var apiModelInput by remember { mutableStateOf(apiModel) }
    var apiBaseUrlInput by remember { mutableStateOf(apiBaseUrl) }
    val voices = remember { AiTts.chineseVoices() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("助手设置", style = MaterialTheme.typography.titleMedium)

            // 名字
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "名字",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("给助手起个名字") },
                        shape = RoundedCornerShape(12.dp),
                        colors = cangshuTextFieldColors(),
                        singleLine = true
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { onNameChange(nameInput) }) { Text("保存") }
                }
            }

            // 声音开关
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("语音朗读", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "回答后自动读出来",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CangshuSwitch(checked = ttsEnabled, onCheckedChange = onTtsToggle)
            }

            // 音色选择
            if (voices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "音色",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = currentVoiceName == null,
                            onClick = { onVoiceSelect(null) },
                            label = { Text("默认") },
                            colors = cangshuFilterChipColors()
                        )
                        voices.forEach { v ->
                            FilterChip(
                                selected = currentVoiceName == v.name,
                                onClick = { onVoiceSelect(v.name) },
                                label = { Text(v.name) },
                                colors = cangshuFilterChipColors()
                            )
                        }
                    }
                }
            } else {
                Text(
                    "暂未检测到可用的中文音色，请确认系统已安装语音引擎。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 云端大模型 API（付费）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("云端大模型（付费）", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "填了 API Key 后 AI 走云端大模型回答；留空则用本地规则引擎。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("API Key（DeepSeek 官网申请）") },
                    shape = RoundedCornerShape(12.dp),
                    colors = cangshuTextFieldColors(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = apiModelInput,
                    onValueChange = { apiModelInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("模型名，默认 deepseek-chat") },
                    shape = RoundedCornerShape(12.dp),
                    colors = cangshuTextFieldColors(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = apiBaseUrlInput,
                    onValueChange = { apiBaseUrlInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("API 地址，默认 https://api.deepseek.com") },
                    shape = RoundedCornerShape(12.dp),
                    colors = cangshuTextFieldColors(),
                    singleLine = true
                )
                TextButton(
                    onClick = {
                        onApiKeyChange(apiKeyInput)
                        onApiModelChange(apiModelInput)
                        onApiBaseUrlChange(apiBaseUrlInput)
                    },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("保存") }
            }
        }
    }
}
