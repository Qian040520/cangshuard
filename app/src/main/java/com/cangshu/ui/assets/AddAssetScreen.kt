package com.cangshu.ui.assets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cangshu.domain.*
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.CangshuRadioOption
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.components.CollapsibleSection
import com.cangshu.ui.components.DateTimeWheelSheet
import com.cangshu.ui.components.FadeScrollRow
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.GlassTextButton
import com.cangshu.ui.components.LoadingOverlay
import com.cangshu.ui.components.RequiredLabel
import com.cangshu.ui.components.SectionTitle
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.components.rememberCangshuToast
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.hairline
import com.cangshu.ui.theme.textL1
import com.cangshu.ui.theme.textL2
import com.cangshu.util.ImageStorage
import com.cangshu.viewmodel.AssetViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val NOTE_MAX_CHARS = 200

/**
 * 新增 / 编辑资产（心愿共用，14+ 字段完整表单）
 * UI 3.0：分组分层 + sticky 分类栏 + 折叠收纳次要设置 + 滚筒日期选择
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddAssetScreen(
    viewModel: AssetViewModel,
    assetId: String?,
    defaultIsAsset: Boolean = true,
    defaultParentWishId: String? = null,
    onClose: () -> Unit
) {
    // 编辑模式：按 id 异步加载；新增模式 assetId = null
    var existing by remember { mutableStateOf<Asset?>(null) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(assetId) {
        existing = assetId?.let { viewModel.getById(it) }
        ready = true
    }

    if (!ready) {
        // 加载中：显示空白占位（避免表单闪烁/初始化错误）
        Surface(modifier = Modifier.fillMaxSize()) {}
        return
    }

    // key(existing?.id)：编辑数据加载完成后整体重建表单状态，避免 remember 初始化错误
    key(existing?.id ?: "new") {
        AddAssetForm(
            viewModel = viewModel,
            existing = existing,
            defaultIsAsset = defaultIsAsset,
            defaultParentWishId = defaultParentWishId,
            onClose = onClose
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun AddAssetForm(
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
            TopAppBar(
                title = {
                    Text(
                        when {
                            existing != null -> if (existing.isWishGroup) "编辑心愿大类" else if (existing.isAsset) "编辑资产" else "编辑心愿"
                            defaultIsAsset -> "新增资产"
                            isWishGroup -> "新增心愿大类"
                            defaultParentWishId != null -> "新增小心愿"
                            else -> "新增心愿"
                        }
                    )
                },
                navigationIcon = {
                    GlassIconButton(
                        icon = Icons.Outlined.Close,
                        description = "关闭",
                        onClick = onClose,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                },
                actions = {
                    GlassTextButton(
                        text = "保存",
                        onClick = {
                            // 必填校验：名称 + 价格
                            val nameError = name.isBlank()
                            val priceError = price.isBlank() || (price.toDoubleOrNull() ?: -1.0) < 0
                            nameFieldError = nameError
                            priceFieldError = priceError
                            if (nameError || priceError) return@GlassTextButton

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
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    )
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
                // 1. 主图（相机图标 + 更换图片；loading / 失败弹窗）
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AssetImageView(
                            imagePath = mainImagePath,
                            contentDescription = "主图",
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp),
                            cornerRadius = 16.dp
                        )
                        GlassButton(
                            onClick = {
                                pickMainImage.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                            tinted = true
                        ) {
                            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp), tint = androidx.compose.ui.graphics.Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text("更换图片", color = androidx.compose.ui.graphics.Color.White)
                        }
                    }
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            // 与输入框同一可见容器色：surfaceVariant 在浅色下与页面灰底同值会"隐形"
                            .background(cardBg())
                            .clickable { showDatePicker = true }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(
                                "购买日期",
                                style = MaterialTheme.typography.bodySmall,
                                color = textL2()
                            )
                            Text(
                                text = purchaseDate?.let {
                                    com.cangshu.ui.components.formatDate(it)
                                } ?: "点击选择",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (purchaseDate != null) MaterialTheme.colorScheme.primary else textL2()
                            )
                        }
                        TextButton(onClick = { purchaseDate = System.currentTimeMillis() }) {
                            Text("设为当前")
                        }
                    }
                }

                // 2.4 类型（心愿 / 心愿大类，仅心愿模式显示）
                if (!isAsset) {
                    item {
                        Text("类型", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isWishGroup,
                                onClick = { isWishGroup = false },
                                label = { Text("心愿") },
                                colors = cangshuFilterChipColors()
                            )
                            FilterChip(
                                selected = isWishGroup,
                                onClick = { isWishGroup = true },
                                label = { Text("心愿大类") },
                                colors = cangshuFilterChipColors()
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
                            // 悬浮条同样遵循全局圆角规范，避免直角块（缺陷5/8）
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardBg())
                            .padding(vertical = 6.dp)
                    ) {
                        val customStatuses by viewModel.statuses.collectAsState()
                        FadeScrollRow {
                            customStatuses.forEach { s ->
                                FilterChip(
                                    selected = statusId == s.id || viewModel.statusMatches(statusId, s.id),
                                    onClick = { statusId = s.id },
                                    label = { Text(s.name) },
                                    colors = cangshuFilterChipColors()
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        val customCategories by viewModel.categories.collectAsState()
                        val categories = listOf<String?>(null) + customCategories
                        FadeScrollRow {
                            categories.forEach { c ->
                                FilterChip(
                                    selected = category == c,
                                    onClick = { category = c },
                                    label = { Text(c ?: "未分类") },
                                    colors = cangshuFilterChipColors()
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
                                InputChip(
                                    selected = true,
                                    onClick = { tags.remove(t) },
                                    label = { Text(t) },
                                    trailingIcon = {
                                        Icon(
                                            Icons.Outlined.Close,
                                            contentDescription = "删除标签 $t",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // 5. 成本与估值
                item { SectionTitle("成本与估值") }

                item {
                    Text("成本计算规则", style = MaterialTheme.typography.titleSmall)
                    CostCalcRule.entries.forEach { rule ->
                        CangshuRadioOption(
                            label = rule.label,
                            selected = costCalcRule == rule.raw,
                            onClick = { costCalcRule = rule.raw }
                        )
                    }
                }

                item {
                    Text("目标日均", style = MaterialTheme.typography.titleSmall)
                    TargetDailyMode.entries.forEach { mode ->
                        CangshuRadioOption(
                            label = mode.label,
                            selected = targetDailyMode == mode.raw,
                            onClick = { targetDailyMode = mode.raw }
                        )
                    }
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

                            HorizontalDivider(color = hairline())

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

                            HorizontalDivider(color = hairline())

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

                            HorizontalDivider(color = hairline())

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

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        CangshuSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun RevenueRecordRow(
    record: RevenueRecord,
    onChange: (RevenueRecord) -> Unit,
    onRemove: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = record.amount.toString().takeIf { it != "0.0" } ?: "",
                onValueChange = { onChange(record.copy(amount = it.toDoubleOrNull() ?: 0.0)) },
                label = { Text("金额") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = cangshuTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.Close, contentDescription = "删除收益")
            }
        }
    }
}

@Composable
private fun CustomFieldRow(
    field: CustomField,
    onChange: (CustomField) -> Unit,
    onRemove: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = field.key,
                    onValueChange = { onChange(field.copy(key = it)) },
                    label = { Text("名称") },
                    singleLine = true,
                    colors = cangshuTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = field.value,
                    onValueChange = { onChange(field.copy(value = it)) },
                    label = { Text("数值") },
                    singleLine = true,
                    colors = cangshuTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Outlined.Close, contentDescription = "删除字段")
                }
            }
        }
    }
}
