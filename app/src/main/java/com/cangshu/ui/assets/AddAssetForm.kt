package com.cangshu.ui.assets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.domain.*
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.CangshuChip
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.components.CollapsibleSection
import com.cangshu.ui.components.DateFieldRow
import com.cangshu.ui.components.DateTimeWheelSheet
import com.cangshu.ui.components.FadeScrollRow
import com.cangshu.ui.components.FormTopBar
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassTier
import com.cangshu.ui.components.liquidGlass
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.GlassTextButton
import com.cangshu.ui.components.IosOptionGroup
import com.cangshu.ui.components.ImagePickerSlot
import com.cangshu.ui.components.LoadingOverlay
import com.cangshu.ui.components.PercentShape50
import com.cangshu.ui.components.RequiredLabel
import com.cangshu.ui.components.SectionTitle
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.rememberCangshuToast
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.cardGlassFill
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.glassSeparator
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.util.ImageStorage
import com.cangshu.viewmodel.AssetViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun AddAssetForm(
    viewModel: AssetViewModel,
    existing: Asset?,
    defaultIsAsset: Boolean,
    defaultParentWishId: String?,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = rememberCangshuToast()

    // ---- 表单状态 ----
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var price by remember { mutableStateOf(existing?.price?.toString() ?: "") }
    var isAsset by remember { mutableStateOf(existing?.isAsset ?: defaultIsAsset) }
    // 心愿嵌套：大类标记 + 所属大类（从抽屉里进来时由 defaultParentWishId 预填）
    var isWishGroup by remember { mutableStateOf(existing?.isWishGroup ?: false) }
    var parentWishId by remember { mutableStateOf(existing?.parentWishId ?: defaultParentWishId) }
    var purchaseDate by remember { mutableStateOf(existing?.purchaseDate) }
    var category by remember { mutableStateOf(existing?.category) }
    // Snapshot 状态列表：原地增删也能触发重组
    val tags = remember {
        mutableStateListOf<String>().apply { existing?.tags?.let(::addAll) }
    }
    var tagInput by remember { mutableStateOf("") }
    var costCalcRule by remember { mutableStateOf(existing?.costCalcRule ?: CostCalcRule.PER_DAY.raw) }
    var targetDailyMode by remember { mutableStateOf(existing?.targetDailyMode ?: TargetDailyMode.NOT_SET.raw) }
    var targetDailyValue by remember { mutableStateOf(existing?.targetDailyValue?.toString() ?: "") }
    val revenueRecords = remember {
        mutableStateListOf<RevenueRecord>().apply { existing?.revenueRecords?.let(::addAll) }
    }
    var marketPrice by remember { mutableStateOf(existing?.marketPrice?.toString() ?: "") }
    val customFields = remember {
        mutableStateListOf<CustomField>().apply { existing?.customFields?.let(::addAll) }
    }
    var isPinned by remember { mutableStateOf(existing?.isPinned ?: false) }
    var excludeFromTotal by remember { mutableStateOf(existing?.excludeFromTotal ?: false) }
    var excludeFromDailyCost by remember { mutableStateOf(existing?.excludeFromDailyCost ?: false) }
    // 自定义状态（兼容旧 raw 值；isSold 由所选状态名推断）
    var statusId by remember {
        mutableStateOf(
            com.cangshu.data.config.AssetConfigStore.legacyStatusId(existing?.status)
                ?: existing?.status
                ?: "s0"
        )
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var mainImagePath by remember { mutableStateOf(existing?.imagePath) }
    val additionalImages = remember {
        mutableStateListOf<String>().apply { existing?.additionalImages?.let(::addAll) }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var nameFieldError by remember { mutableStateOf(false) }
    var priceFieldError by remember { mutableStateOf(false) }
    // 图片保存状态：loading / 失败弹窗
    var savingImage by remember { mutableStateOf(false) }
    var imageSaveError by remember { mutableStateOf(false) }
    // 折叠面板
    var moreExpanded by remember { mutableStateOf(false) }

    fun saveMainImage(uri: Uri) {
        savingImage = true
        scope.launch {
            val path = withContext(Dispatchers.IO) { ImageStorage.saveImage(context, uri, "main") }
            savingImage = false
            if (path != null) mainImagePath = path else imageSaveError = true
        }
    }

    fun saveAdditionalImages(uris: List<Uri>) {
        savingImage = true
        scope.launch {
            val paths = withContext(Dispatchers.IO) {
                uris.mapNotNull { ImageStorage.saveImage(context, it, "extra") }
            }
            savingImage = false
            if (paths.isEmpty()) {
                imageSaveError = true
            } else {
                additionalImages.addAll(paths)
            }
        }
    }

    // Photo Picker（Android 13+ 免权限）
    val pickMainImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let(::saveMainImage)
    }

    // 多选附加图片
    val pickAdditionalImages = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) saveAdditionalImages(uris)
    }

    fun addTag() {
        val t = tagInput.trim()
        if (t.isNotBlank() && !tags.contains(t)) {
            tags.add(t)
            tagInput = ""
        }
    }

    Scaffold(
        // 不透明背景：覆盖底层 startDestination（tab_assets）残留，避免"藏书"标题透出
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            FormTopBar(
                title = when {
                    existing != null -> if (existing.isWishGroup) "编辑心愿大类" else if (existing.isAsset) "编辑资产" else "编辑心愿"
                    defaultIsAsset -> "新增资产"
                    isWishGroup -> "新增心愿大类"
                    defaultParentWishId != null -> "新增小心愿"
                    else -> "新增心愿"
                },
                onClose = onClose,
                onSave = {
                    // 必填校验：名称 + 价格
                    val nameError = name.isBlank()
                    val priceError = price.isBlank() || (price.toDoubleOrNull() ?: -1.0) < 0
                    nameFieldError = nameError
                    priceFieldError = priceError
                    if (nameError || priceError) return@FormTopBar

                    // 自定义状态：isSold 由状态名是否含"卖/售"推断
                    val statusNameNow = viewModel.statusName(statusId)
                    val soldByStatus = statusNameNow.contains("卖") || statusNameNow.contains("售")

                    val asset = Asset(
                        id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                        name = name.trim(),
                        category = category,
                        price = price.toDoubleOrNull() ?: 0.0,
                        purchaseDate = purchaseDate,
                        status = statusId,
                        costCalcRule = costCalcRule,
                        targetDailyMode = targetDailyMode,
                        targetDailyValue = targetDailyValue.toDoubleOrNull() ?: 0.0,
                        marketPrice = marketPrice.toDoubleOrNull() ?: 0.0,
                        isAsset = isAsset,
                        isPinned = isPinned,
                        isSold = soldByStatus,
                        excludeFromTotal = excludeFromTotal,
                        excludeFromDailyCost = excludeFromDailyCost,
                        isWishGroup = isWishGroup && !isAsset,
                        // 大类只能是顶层：升级为大类时清掉归属，避免出现「大类套大类」
                        parentWishId = if (!isAsset && !isWishGroup) parentWishId else null,
                        imagePath = mainImagePath,
                        notes = notes,
                        tags = tags.toList(),
                        revenueRecords = revenueRecords.toList(),
                        customFields = customFields.toList(),
                        additionalImages = additionalImages.toList(),
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    ).copyWithTimestamp()
                    viewModel.upsert(asset)
                    // 大类降级为普通心愿：组内子心愿升为顶层，避免悬空归组
                    if (existing?.isWishGroup == true && !asset.isWishGroup) {
                        viewModel.detachChildren(asset.id)
                    }
                    toast("已保存")
                    onClose()
                }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. 主图（无图=磨砂占位+几何形；下方蓝色更换图片）
                item {
                    ImagePickerSlot(
                        imagePath = mainImagePath,
                        contentDescription = "主图",
                        actionText = if (mainImagePath == null) "添加图片" else "更换图片",
                        onPick = {
                            pickMainImage.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                    )
                }

                // 2. 基础信息分组
                item { SectionTitle("基础信息") }

                // 2.1 名称（必填）
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            if (nameFieldError && it.isNotBlank()) nameFieldError = false
                        },
                        label = { RequiredLabel("名称") },
                        isError = nameFieldError,
                        supportingText = {
                            if (nameFieldError) Text("请填写物品名称")
                        },
                        singleLine = true,
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 2.2 价格（必填，非负）
                item {
                    OutlinedTextField(
                        value = price,
                        onValueChange = {
                            price = it
                            if (priceFieldError && it.toDoubleOrNull() != null && it.toDoubleOrNull()!! >= 0) {
                                priceFieldError = false
                            }
                        },
                        label = { RequiredLabel("购入价格") },
                        prefix = { Text("¥") },
                        isError = priceFieldError,
                        supportingText = {
                            if (priceFieldError) Text("请输入有效的非负价格")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 2.3 购买日期：点击弹滚筒选择器 + 「设为当前」联动
                item {
                    DateFieldRow(
                        label = "购买日期",
                        value = purchaseDate?.let {
                            com.cangshu.ui.components.formatDate(it)
                        } ?: "点击选择",
                        onPick = { showDatePicker = true },
                        onSetNow = { purchaseDate = System.currentTimeMillis() }
                    )
                }

                // 2.4 类型（心愿 / 心愿大类，仅心愿模式显示）
                if (!isAsset) {
                    item {
                        Text("类型", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CangshuChip(
                                label = "心愿",
                                selected = !isWishGroup,
                                onClick = { isWishGroup = false }
                            )
                            CangshuChip(
                                label = "心愿大类",
                                selected = isWishGroup,
                                onClick = { isWishGroup = true }
                            )
                        }
                        Text(
                            text = if (isWishGroup) {
                                "大类像抽屉：点开后往里面添加一个个小心愿，价格自动汇总。"
                            } else {
                                "一个普通心愿；也可以从某个大类抽屉里添加，自动归组。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 2.5 所属大类（子心愿归属，仅普通心愿且在抽屉里新增时显示）
                if (!isAsset && !isWishGroup && parentWishId != null) {
                    item {
                        val allWishes by viewModel.allWishes.collectAsState()
                        val groupName = allWishes
                            .firstOrNull { it.id == parentWishId && it.isWishGroup }?.name
                            ?: "未命名大类"
                        OutlinedButton(onClick = { }, enabled = false, modifier = Modifier.fillMaxWidth()) {
                            Text("归属于大类「$groupName」")
                        }
                    }
                }

                // 3. 状态 + 类别：sticky 悬浮条（滚动到底部也能快速改分类）
                stickyHeader(key = "status-category-bar") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            // 悬浮条同样走卡片档磨砂玻璃：实色 cardBg 在自定义壁纸上会糊成一块灰
                            .liquidGlass(
                                RoundedCornerShape(CangshuTokens.Radius.md),
                                GlassTier.Card,
                                fill = cardGlassFill()
                            )
                            .padding(vertical = 6.dp)
                    ) {
                        val customStatuses by viewModel.statuses.collectAsState()
                        FadeScrollRow(
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            customStatuses.forEach { s ->
                                CangshuChip(
                                    label = s.name,
                                    selected = statusId == s.id || viewModel.statusMatches(statusId, s.id),
                                    onClick = { statusId = s.id }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        val customCategories by viewModel.categories.collectAsState()
                        val categories = listOf<String?>(null) + customCategories
                        FadeScrollRow(
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            categories.forEach { c ->
                                CangshuChip(
                                    label = c ?: "未分类",
                                    selected = category == c,
                                    onClick = { category = c }
                                )
                            }
                        }
                    }
                }

                // 4. 标签
                item {
                    SectionTitle("标签")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = tagInput,
                            onValueChange = { tagInput = it },
                            placeholder = { Text("输入标签，回车或点 + 添加") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            colors = cangshuTextFieldColors(),
                            keyboardActions = KeyboardActions(onDone = { addTag() })
                        )
                        IconButton(onClick = ::addTag) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "添加标签",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (tags.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            tags.forEach { t ->
                                val chipInteraction = remember { MutableInteractionSource() }
                                val chipPressed by chipInteraction.collectIsPressedAsState()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .alpha(if (chipPressed) 0.7f else 1f)
                                        .rippleClickable(
                                            chipInteraction,
                                            onClickLabel = "删除标签 $t",
                                            onClick = { tags.remove(t) }
                                        )
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                            PercentShape50
                                        )
                                        .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                                ) {
                                    Text(
                                        text = t,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(start = 6.dp)
                                            .size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. 成本与估值
                item { SectionTitle("成本与估值") }

                item {
                    Text("成本计算规则", style = MaterialTheme.typography.titleSmall)
                    val costRules = CostCalcRule.entries.toList()
                    IosOptionGroup(
                        options = costRules.map { it.label },
                        selectedIndex = costRules.indexOfFirst { it.raw == costCalcRule },
                        onSelect = { costCalcRule = costRules[it].raw }
                    )
                }

                item {
                    Text("目标日均", style = MaterialTheme.typography.titleSmall)
                    val dailyModes = TargetDailyMode.entries.toList()
                    IosOptionGroup(
                        options = dailyModes.map { it.label },
                        selectedIndex = dailyModes.indexOfFirst { it.raw == targetDailyMode },
                        onSelect = { targetDailyMode = dailyModes[it].raw }
                    )
                    if (targetDailyMode == TargetDailyMode.BY_PRICE.raw ||
                        targetDailyMode == TargetDailyMode.BY_DATE.raw ||
                        targetDailyMode == TargetDailyMode.CUSTOM.raw
                    ) {
                        OutlinedTextField(
                            value = targetDailyValue,
                            onValueChange = { targetDailyValue = it },
                            label = { Text("目标日均数值") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            colors = cangshuTextFieldColors(),
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }
                }

                // 收益记录
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("收益记录", style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { revenueRecords.add(RevenueRecord()) }) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = "添加收益",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                revenueRecords.forEach { record ->
                    item(key = record.id) {
                        RevenueRecordRow(
                            record = record,
                            onChange = { updated ->
                                val idx = revenueRecords.indexOfFirst { it.id == record.id }
                                if (idx >= 0) revenueRecords[idx] = updated
                            },
                            onRemove = { revenueRecords.remove(record) }
                        )
                    }
                }

                item {
                    OutlinedTextField(
                        value = marketPrice,
                        onValueChange = { marketPrice = it },
                        label = { Text("市场价") },
                        prefix = { Text("¥") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 6. 更多设置：折叠收纳（开关 / 备注 / 自定义字段 / 附加图片）
                item {
                    val activeCount = listOf(isPinned, excludeFromTotal, excludeFromDailyCost).count { it }
                    CollapsibleSection(
                        title = "更多设置",
                        expanded = moreExpanded,
                        onToggle = { moreExpanded = !moreExpanded },
                        badge = buildString {
                            if (activeCount > 0) append("$activeCount 项开启")
                            if (additionalImages.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append("${additionalImages.size} 图")
                            }
                            if (customFields.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append("${customFields.size} 字段")
                            }
                        }.ifEmpty { null }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // 开关组
                            Column {
                                SwitchRow("置顶", isPinned) { isPinned = it }
                                SwitchRow("不计入总资产", excludeFromTotal) { excludeFromTotal = it }
                                SwitchRow("不计入日均", excludeFromDailyCost) { excludeFromDailyCost = it }
                            }

                            HorizontalDivider(color = glassSeparator())

                            // 备注（字数限制 + 实时计数）
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { if (it.length <= NOTE_MAX_CHARS) notes = it },
                                label = { Text("备注") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                                colors = cangshuTextFieldColors(),
                                supportingText = {
                                    Text(
                                        text = "已输入 ${notes.length} 字",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.End,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )

                            HorizontalDivider(color = glassSeparator())

                            // 自定义附加项
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("自定义附加项", style = MaterialTheme.typography.titleSmall)
                                IconButton(onClick = { customFields.add(CustomField()) }) {
                                    Icon(
                                        Icons.Outlined.Add,
                                        contentDescription = "添加字段",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            customFields.forEachIndexed { index, field ->
                                CustomFieldRow(
                                    field = field,
                                    onChange = { updated -> customFields[index] = updated },
                                    onRemove = { customFields.removeAt(index) }
                                )
                            }

                            HorizontalDivider(color = glassSeparator())

                            // 附加图片（横向缩略图 + 单点删除）
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("附加图片（${additionalImages.size}/6）", style = MaterialTheme.typography.titleSmall)
                                GlassButton(
                                    onClick = {
                                        pickAdditionalImages.launch(
                                            PickVisualMediaRequest(
                                                ActivityResultContracts.PickVisualMedia.ImageOnly
                                            )
                                        )
                                    },
                                    enabled = additionalImages.size < 6,
                                    height = 34.dp
                                ) {
                                    Icon(
                                        Icons.Outlined.PhotoCamera,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = textL1()
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("添加", color = textL1())
                                }
                            }
                            if (additionalImages.isNotEmpty()) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(additionalImages) { index, path ->
                                        Box {
                                            AssetImageView(
                                                imagePath = path,
                                                contentDescription = "附加图 ${index + 1}",
                                                modifier = Modifier.size(72.dp),
                                                cornerRadius = 10.dp
                                            )
                                            IconButton(
                                                onClick = {
                                                    additionalImages.removeAt(index)
                                                    ImageStorage.deleteImage(path)
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(24.dp)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.Close,
                                                    contentDescription = "删除",
                                                    tint = Color.White,
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .background(
                                                            Color.Black.copy(alpha = 0.6f),
                                                            RoundedCornerShape(50)
                                                        )
                                                        .padding(2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 底部说明
                item {
                    Text(
                        text = "数据存储本地数据库，预留云端跨设备同步",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // 图片保存 loading 遮罩
            LoadingOverlay(visible = savingImage, text = "正在保存图片…")
        }
    }

    // 图片保存失败提示
    if (imageSaveError) {
        AlertDialog(
            onDismissRequest = { imageSaveError = false },
            title = { Text("图片保存失败") },
            text = { Text("无法处理所选图片，请换一张试试。") },
            confirmButton = {
                TextButton(onClick = { imageSaveError = false }) { Text("知道了") }
            }
        )
    }

    // 滚筒日期时间选择器
    if (showDatePicker) {
        DateTimeWheelSheet(
            initialMs = purchaseDate ?: System.currentTimeMillis(),
            onDismiss = { showDatePicker = false },
            onConfirm = { ms ->
                purchaseDate = ms
                showDatePicker = false
            },
            title = "选择购买日期"
        )
    }
}
