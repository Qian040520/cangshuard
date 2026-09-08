package com.cangshu.ui.assets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cangshu.domain.*
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.CangshuSwitch
import com.cangshu.ui.components.formatCurrency
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.util.ImageStorage
import com.cangshu.viewmodel.AssetViewModel
import java.util.Calendar

/**
 * 新增 / 编辑资产（对齐 iOS AddAssetView，14+ 字段完整表单）
 */
@OptIn(ExperimentalMaterial3Api::class)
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
        androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {}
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAssetForm(
    viewModel: AssetViewModel,
    existing: Asset?,
    defaultIsAsset: Boolean,
    defaultParentWishId: String?,
    onClose: () -> Unit
) {
    val context = LocalContext.current

    // ---- 表单状态 ----
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var price by remember { mutableStateOf(existing?.price?.toString() ?: "") }
    var isAsset by remember { mutableStateOf(existing?.isAsset ?: defaultIsAsset) }
    // 心愿嵌套：大类标记 + 所属大类（从抽屉里进来时由 defaultParentWishId 预填）
    var isWishGroup by remember { mutableStateOf(existing?.isWishGroup ?: false) }
    var parentWishId by remember { mutableStateOf(existing?.parentWishId ?: defaultParentWishId) }
    var purchaseDate by remember { mutableStateOf(existing?.purchaseDate) }
    var category by remember { mutableStateOf(existing?.category) }
    // Snapshot 状态列表：原地增删也能触发重组（修复「添加后界面不刷新」）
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

    // Photo Picker（Android 13+ 免权限）
    val pickMainImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { mainImagePath = ImageStorage.saveImage(context, it, "main") }
    }

    // 多选附加图片
    val pickAdditionalImages = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6)
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            ImageStorage.saveImage(context, uri, "extra")?.let { additionalImages.add(it) }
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
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = "关闭")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            // 必填校验：名称 + 价格
                            val nameError = name.isBlank()
                            val priceError = price.isBlank() || (price.toDoubleOrNull() ?: -1.0) < 0
                            nameFieldError = nameError
                            priceFieldError = priceError
                            if (nameError || priceError) return@TextButton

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
                            onClose()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                    ) { Text("保存") }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. 主图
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
                    OutlinedButton(
                        onClick = {
                            pickMainImage.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("更换图片")
                    }
                }
            }

            // 2. 名称（必填）
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (nameFieldError && it.isNotBlank()) nameFieldError = false
                    },
                    label = { Text("名称 *") },
                    isError = nameFieldError,
                    supportingText = {
                        if (nameFieldError) Text("请填写物品名称")
                    },
                    colors = cangshuTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 3. 价格（必填，非负）
            item {
                OutlinedTextField(
                    value = price,
                    onValueChange = {
                        price = it
                        if (priceFieldError && it.toDoubleOrNull() != null && it.toDoubleOrNull()!! >= 0) {
                            priceFieldError = false
                        }
                    },
                    label = { Text("购入价格 *") },
                    prefix = { Text("¥") },
                    isError = priceFieldError,
                    supportingText = {
                        if (priceFieldError) Text("请输入有效的非负价格")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = cangshuTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 4. 类型（语境锁定：藏书入口固定为资产，不显示切换；
            // 心愿入口只在 心愿 / 心愿大类 之间选。跨界转换走心愿页「转为资产」，
            // 不在表单里混排，避免藏书和心愿互相串数据）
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

            // 4.4 所属大类（子心愿归属，仅普通心愿且在抽屉里新增时显示）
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

            // 4.5 状态（自定义状态，最多 4 项）
            item {
                Text("状态", style = MaterialTheme.typography.titleSmall)
                val customStatuses by viewModel.statuses.collectAsState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    customStatuses.forEach { s ->
                        FilterChip(
                            selected = statusId == s.id || viewModel.statusMatches(statusId, s.id),
                            onClick = { statusId = s.id },
                            label = { Text(s.name) },
                            colors = cangshuFilterChipColors()
                        )
                    }
                }
            }

            // 5. 购买日期
            item {
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (purchaseDate == null) "选择购买日期"
                        else "购买日期：${com.cangshu.ui.components.formatDate(purchaseDate!!)}"
                    )
                }
            }

            // 6. 类别（自定义分类，动态，无上限）
            item {
                Text("类别", style = MaterialTheme.typography.titleSmall)
                val customCategories by viewModel.categories.collectAsState()
                val categories = listOf<String?>(null) + customCategories
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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

            // 7. 标签管理
            item {
                Text("标签", style = MaterialTheme.typography.titleSmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        placeholder = { Text("输入标签") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    IconButton(onClick = {
                        if (tagInput.isNotBlank() && !tags.contains(tagInput.trim())) {
                            tags.add(tagInput.trim())
                            tagInput = ""
                        }
                    }) {
                        Icon(Icons.Outlined.Add, contentDescription = "添加标签")
                    }
                }
                if (tags.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tags.forEach { t ->
                            InputChip(
                                selected = true,
                                onClick = {},
                                label = { Text(t) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Outlined.Close,
                                        contentDescription = "删除",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.clickable { tags.remove(t) }
                            )
                        }
                    }
                }
            }

            // 8. 成本计算规则
            item {
                Text("成本计算规则", style = MaterialTheme.typography.titleSmall)
                CostCalcRule.entries.forEach { rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = costCalcRule == rule.raw,
                            onClick = { costCalcRule = rule.raw }
                        )
                        Text(rule.label)
                    }
                }
            }

            // 9. 目标日均
            item {
                Text("目标日均", style = MaterialTheme.typography.titleSmall)
                TargetDailyMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = targetDailyMode == mode.raw,
                            onClick = { targetDailyMode = mode.raw }
                        )
                        Text(mode.label)
                    }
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
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }
            }

            // 10. 收益记录
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("收益记录", style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { revenueRecords.add(RevenueRecord()) }) {
                        Icon(Icons.Outlined.Add, contentDescription = "添加收益")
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

            // 11. 市场价
            item {
                OutlinedTextField(
                    value = marketPrice,
                    onValueChange = { marketPrice = it },
                    label = { Text("市场价") },
                    prefix = { Text("¥") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 12. 自定义字段
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("自定义附加项", style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { customFields.add(CustomField()) }) {
                        Icon(Icons.Outlined.Add, contentDescription = "添加字段")
                    }
                }
            }
            customFields.forEachIndexed { index, field ->
                item(key = "cf-$index") {
                    CustomFieldRow(
                        field = field,
                        onChange = { updated -> customFields[index] = updated },
                        onRemove = { customFields.removeAt(index) }
                    )
                }
            }

            // 13. 开关组
            item {
                Column {
                    SwitchRow("置顶", isPinned) { isPinned = it }
                    SwitchRow("不计入总资产", excludeFromTotal) { excludeFromTotal = it }
                    SwitchRow("不计入日均", excludeFromDailyCost) { excludeFromDailyCost = it }
                }
            }

            // 14. 备注
            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("备注") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }

            // 15. 附加图片（多选添加 / 删除）
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("附加图片（${additionalImages.size}）", style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(onClick = {
                        pickAdditionalImages.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            )
                        )
                    }) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("添加")
                    }
                }
                if (additionalImages.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.padding(top = 8.dp),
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
                                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                            .padding(2.dp)
                                    )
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
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    if (showDatePicker) {
        val cal = Calendar.getInstance()
        purchaseDate?.let { cal.timeInMillis = it }
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            val state = rememberDatePickerState(
                initialSelectedDateMillis = purchaseDate
            )
            DatePicker(state = state)
            LaunchedEffect(state.selectedDateMillis) {
                state.selectedDateMillis?.let { purchaseDate = it }
            }
        }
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
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = field.value,
                    onValueChange = { onChange(field.copy(value = it)) },
                    label = { Text("数值") },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onRemove) {
                    Icon(Icons.Outlined.Close, contentDescription = "删除字段")
                }
            }
        }
    }
}
