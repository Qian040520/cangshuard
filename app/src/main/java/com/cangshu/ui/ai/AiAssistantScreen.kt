package com.cangshu.ui.ai

import android.speech.tts.Voice
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cangshu.ai.ChatMessage
import com.cangshu.ai.Role
import com.cangshu.ui.components.AiChatInputBar
import com.cangshu.ui.components.AiThinkingLoader
import com.cangshu.ui.components.CangshuSheet
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.GlassTier
import com.cangshu.ui.components.liquidGlass
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.theme.Accent
import com.cangshu.ui.theme.LocalIsDark
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.SystemPurple
import com.cangshu.ui.theme.controlGlassFill
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.textL1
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
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            name,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        // 不再用人设 tagline（「专业管家 · 稳妥克制，只报数据」），
                        // 换成对用户的固定定位文案
                        Text(
                            "你的随身藏书&账本搭子",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (onBack != null) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            description = "返回",
                            onClick = onBack,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                },
                actions = {
                    GlassIconButton(
                        icon = Icons.Outlined.Settings,
                        description = "助手设置",
                        onClick = { showSettings = true },
                        modifier = Modifier.padding(end = 12.dp)
                    )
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
                // 首次进入（仅欢迎语、还没问过）：简短引导话术模板
                if (messages.size <= 1 && !thinking) {
                    item {
                        FirstRunGuide(
                            templates = viewModel.quickQuestions.take(3),
                            onSelect = { viewModel.sendQuick(it) }
                        )
                    }
                }
                if (thinking) {
                    item { TypingIndicator() }
                }
            }

            QuickQuestions(viewModel.quickQuestions) { viewModel.sendQuick(it) }

            InputBar(
                input = input,
                onInput = { viewModel.input.value = it },
                onSend = { viewModel.send(input) },
                thinking = thinking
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

/**
 * AI 助手头像 —— 40dp 圆角方形，蓝→紫渐变底 + 四芒星
 *
 * AI 消息气泡与加载气泡共用同一个，让「思考中 → 回答」在头像位上完全连续。
 */
@Composable
private fun AiAvatar() {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    listOf(Accent, SystemPurple)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.AutoAwesome,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * AI 侧气泡底：半透明白磨砂玻璃。
 *
 * 规范给的是深色模式的白 10% + 背景模糊；浅色页底近白，同值会看不见，
 * 按全局口径取同族高不透明值（透底由模糊提供）。
 */
@Composable
private fun aiBubbleFill(): Color =
    if (LocalIsDark.current) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.78f)

@Composable
private fun ChatBubble(message: ChatMessage) {
    val isUser = message.role == Role.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            AiAvatar()
            Spacer(Modifier.width(8.dp))
        }
        // 靠头像那侧的角收成 8dp，其余 18dp —— 气泡视觉上"长"在头像上
        val bubbleShape = RoundedCornerShape(
            topStart = 18.dp,
            topEnd = 18.dp,
            bottomEnd = if (isUser) 4.dp else 18.dp,
            bottomStart = if (isUser) 18.dp else 8.dp
        )
        Box(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .then(
                    if (isUser) Modifier.clip(bubbleShape).background(MaterialTheme.colorScheme.primary)
                    // AI 侧走真实玻璃：liquidGlass 内部已按 RoundedCornerShape 裁切
                    else Modifier.liquidGlass(bubbleShape, GlassTier.Card, fill = aiBubbleFill())
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(
                message.text,
                color = if (isUser) MaterialTheme.colorScheme.onPrimary else textL1(),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

/**
 * AI 思考中指示器 —— 占在回答位上，回答到达后由 ChatBubble 顶替
 *
 * 与正常 AI 消息同一套外壳（左侧头像 + 右侧磨砂圆角气泡），只把内容换成加载动画，
 * 避免原来那块「深灰方块里塞个转圈环」的突兀跳变。
 *
 * 动画本体是 Uiverse fanishah/terrible-snake-34 的 1:1 移植 [AiThinkingLoader]
 * （40dp 是下限，再小 16/128 的线宽会把虫糊成色块）；这里只通过 tint 把它染成主蓝，
 * 几何、关键帧、遮罩逻辑一行没动。
 */
@Composable
private fun TypingIndicator() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        AiAvatar()
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .liquidGlass(
                    RoundedCornerShape(18.dp, 18.dp, 18.dp, 8.dp),
                    GlassTier.Card,
                    fill = aiBubbleFill()
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            AiThinkingLoader(size = 40.dp, tint = Accent)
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
            QuestionPill(text = q, onClick = { onSelect(q) })
        }
    }
}

/** 快捷问题：磨砂胶囊（白 12% + 背景模糊），圆角 20dp，左右 16 / 上下 8 */
@Composable
private fun QuestionPill(
    text: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .alpha(if (pressed) PRESS_ALPHA else 1f)
            .liquidGlass(shape, GlassTier.Card, fill = controlGlassFill())
            .rippleClickable(interaction, onClickLabel = text, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = textL1()
        )
    }
}

/** 首次进入引导：欢迎语下方给 3 条话术模板，点一下直接问 */
@Composable
private fun FirstRunGuide(
    templates: List<String>,
    onSelect: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "不知道问什么？试试这些",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        templates.forEach { q ->
            QuestionPill(
                text = q,
                onClick = { onSelect(q) }
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun InputBar(
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    thinking: Boolean
) {
    AiChatInputBar(
        input = input,
        onInput = onInput,
        onSend = onSend,
        thinking = thinking,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        placeholder = "问问你的藏书和账单…"
    )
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
    var apiKeyVisible by remember { mutableStateOf(false) }
    var apiModelInput by remember { mutableStateOf(apiModel) }
    var apiBaseUrlInput by remember { mutableStateOf(apiBaseUrl) }
    var voiceMenuExpanded by remember { mutableStateOf(false) }
    val voices = remember { AiTts.chineseVoices() }

    CangshuSheet(
        onDismiss = onDismiss,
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

            // 音色选择（下拉菜单，长音色名截断显示）
            if (voices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "音色",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val selectedVoiceLabel = voices
                        .firstOrNull { it.name == currentVoiceName }?.name ?: "默认"
                    ExposedDropdownMenuBox(
                        expanded = voiceMenuExpanded,
                        onExpandedChange = { voiceMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedVoiceLabel,
                            onValueChange = {},
                            readOnly = true,
                            placeholder = { Text("默认") },
                            shape = RoundedCornerShape(12.dp),
                            colors = cangshuTextFieldColors(),
                            singleLine = true,
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = voiceMenuExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = voiceMenuExpanded,
                            onDismissRequest = { voiceMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("默认") },
                                onClick = {
                                    onVoiceSelect(null)
                                    voiceMenuExpanded = false
                                }
                            )
                            voices.forEach { v ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            v.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    onClick = {
                                        onVoiceSelect(v.name)
                                        voiceMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    "暂未检测到可用中文音色，请确认已安装语音引擎",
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
                    singleLine = true,
                    visualTransformation = if (apiKeyVisible) VisualTransformation.None
                    else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                            Icon(
                                imageVector = if (apiKeyVisible) Icons.Outlined.VisibilityOff
                                else Icons.Outlined.Visibility,
                                contentDescription = if (apiKeyVisible) "隐藏密钥" else "显示密钥",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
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
