package com.cangshu.ui.expense

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cangshu.domain.Bill
import com.cangshu.domain.PaymentMethod
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.components.CangshuRadioOption
import com.cangshu.ui.components.DateTimeWheelSheet
import com.cangshu.ui.components.GlassButton
import com.cangshu.ui.components.GlassIconButton
import com.cangshu.ui.components.GlassTextButton
import com.cangshu.ui.components.LoadingOverlay
import com.cangshu.ui.components.RequiredLabel
import com.cangshu.ui.components.SectionTitle
import com.cangshu.ui.components.rememberCangshuToast
import com.cangshu.ui.theme.cardBg
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.ui.theme.textL2
import com.cangshu.util.ImageStorage
import com.cangshu.viewmodel.ExpenseViewModel
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val NOTE_MAX_CHARS = 200

/**
 * 新增账单（对齐 iOS AddExpenseView）
 * UI 3.0：分组分层 + 现代支付单选 + 定位 loading/失败反馈 + 保存 Toast
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseScreen(
    viewModel: ExpenseViewModel,
    billId: String?,
    snapshotPath: String? = null,
    onClose: () -> Unit
) {
    // 编辑模式：按 id 异步加载；新增模式 billId = null
    var existing by remember { mutableStateOf<Bill?>(null) }
    var ready by remember { mutableStateOf(false) }

    LaunchedEffect(billId) {
        existing = billId?.let { viewModel.getById(it) }
        ready = true
    }

    if (!ready) {
        Surface(modifier = Modifier.fillMaxSize()) {}
        return
    }

    key(existing?.id ?: "new") {
        AddExpenseForm(
            viewModel = viewModel,
            existing = existing,
            snapshotPath = snapshotPath,
            onClose = onClose
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddExpenseForm(
    viewModel: ExpenseViewModel,
    existing: Bill?,
    snapshotPath: String?,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = rememberCangshuToast()

    // OCR 快捷记账草稿：预填充表单字段，消费后清空
    val draft = remember { viewModel.ocrDraft.value }
    LaunchedEffect(Unit) { viewModel.ocrDraft.value = null }

    var isExpense by remember { mutableStateOf(existing?.isExpense ?: true) }
    var amount by remember { mutableStateOf(existing?.amount?.toString() ?: draft?.amount?.toString() ?: "") }
    var merchant by remember { mutableStateOf(existing?.merchant ?: draft?.merchant ?: "") }
    var location by remember { mutableStateOf(existing?.location ?: draft?.location ?: "") }
    var paymentMethod by remember { mutableStateOf(existing?.paymentMethod ?: draft?.paymentMethod ?: PaymentMethod.WECHAT.label) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var dateMs by remember { mutableStateOf(existing?.date ?: draft?.dateMs ?: System.currentTimeMillis()) }
    var backgroundPath by remember { mutableStateOf(existing?.backgroundImagePath ?: snapshotPath ?: draft?.snapshotPath) }
    var locating by remember { mutableStateOf(false) }
    var locateFailed by remember { mutableStateOf(false) }
    var showDateTimePicker by remember { mutableStateOf(false) }
    var amountFieldError by remember { mutableStateOf(false) }
    // 图片保存状态
    var savingImage by remember { mutableStateOf(false) }
    var imageSaveError by remember { mutableStateOf(false) }

    fun saveImage(uri: Uri) {
        savingImage = true
        scope.launch {
            val path = withContext(Dispatchers.IO) { ImageStorage.saveImage(context, uri, "bill") }
            savingImage = false
            if (path != null) backgroundPath = path else imageSaveError = true
        }
    }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let(::saveImage)
    }

    // 定位：成功回填 / 失败弹窗，全程 loading 动画
    fun fetchLocation() {
        locating = true
        val client = LocationServices.getFusedLocationProviderClient(context)
        client.lastLocation.addOnSuccessListener { loc ->
            locating = false
            if (loc != null) {
                val gc = Geocoder(context, Locale.CHINA)
                val addresses = gc.getFromLocation(loc.latitude, loc.longitude, 1)
                location = addresses?.firstOrNull()?.let {
                    listOfNotNull(
                        it.adminArea,
                        it.locality,
                        it.subLocality,
                        it.thoroughfare
                    ).joinToString("")
                } ?: "%.4f, %.4f".format(loc.latitude, loc.longitude)
            } else {
                locateFailed = true
            }
        }.addOnFailureListener {
            locating = false
            locateFailed = true
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchLocation() else locateFailed = true
    }

    fun requestLocation() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) fetchLocation() else locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun save() {
        // 必填校验：金额
        val validAmount = amount.toDoubleOrNull() ?: run {
            amountFieldError = true
            return
        }
        amountFieldError = validAmount < 0
        if (amountFieldError) return

        val cal = Calendar.getInstance().apply { timeInMillis = dateMs }
        val bill = Bill(
            id = existing?.id ?: java.util.UUID.randomUUID().toString(),
            amount = validAmount,
            isExpense = isExpense,
            date = dateMs,
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH),
            merchant = merchant.ifBlank { null },
            location = location.ifBlank { null },
            paymentMethod = paymentMethod,
            note = note.ifBlank { null },
            backgroundImagePath = backgroundPath,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        ).copy(updatedAt = System.currentTimeMillis())
        viewModel.upsert(bill)
        toast("已保存")
        onClose()
    }

    Scaffold(
        // 不透明背景：覆盖底层 startDestination（tab_assets）残留
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "新增账单" else "编辑账单") },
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
                        onClick = ::save,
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
                // 背景图（相机图标 + loading / 失败弹窗）
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AssetImageView(
                            imagePath = backgroundPath,
                            contentDescription = "背景图",
                            modifier = Modifier.fillMaxSize(),
                            cornerRadius = 16.dp
                        )
                        GlassButton(
                            onClick = {
                                pickImage.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                            tinted = true
                        ) {
                            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp), tint = androidx.compose.ui.graphics.Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(if (backgroundPath == null) "添加背景图" else "更换图片", color = androidx.compose.ui.graphics.Color.White)
                        }
                    }
                }

                // 基础信息分组
                item { SectionTitle("基础信息") }

                // 收支切换
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = isExpense, onClick = { isExpense = true }, label = { Text("支出") }, colors = cangshuFilterChipColors())
                        FilterChip(selected = !isExpense, onClick = { isExpense = false }, label = { Text("收入") }, colors = cangshuFilterChipColors())
                    }
                }

                // 金额（必填）
                item {
                    OutlinedTextField(
                        value = amount,
                        onValueChange = {
                            amount = it
                            if (amountFieldError && it.toDoubleOrNull() != null && it.toDoubleOrNull()!! >= 0) {
                                amountFieldError = false
                            }
                        },
                        label = { RequiredLabel("金额") },
                        prefix = { Text("¥") },
                        isError = amountFieldError,
                        supportingText = {
                            if (amountFieldError) Text("请输入有效的非负金额")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 商户
                item {
                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        label = { Text("商户") },
                        singleLine = true,
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 时间（滚筒选择器 + 「设为当前」联动）
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            // 与输入框同一可见容器色：surfaceVariant 在浅色下与页面灰底同值会"隐形"
                            .background(cardBg())
                            .clickable { showDateTimePicker = true }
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
                                "时间",
                                style = MaterialTheme.typography.bodySmall,
                                color = textL2()
                            )
                            Text(
                                text = SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA).format(Date(dateMs)),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(onClick = { dateMs = System.currentTimeMillis() }) {
                            Text("设为当前")
                        }
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "修改时间",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // 位置与支付分组
                item { SectionTitle("位置与支付") }

                // 定位（loading 圈动画 + 失败弹窗）
                item {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("位置") },
                        trailingIcon = {
                            if (locating) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                IconButton(onClick = ::requestLocation) {
                                    Icon(
                                        Icons.Outlined.LocationOn,
                                        contentDescription = "获取定位",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        },
                        supportingText = {
                            Text(if (locating) "正在获取定位…" else "点定位图标自动获取，或手动填写")
                        },
                        singleLine = true,
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 支付方式：现代圆角单选，选中主蓝填充
                item {
                    Column {
                        Text("支付方式", style = MaterialTheme.typography.titleSmall)
                        PaymentMethod.entries.forEach { method ->
                            CangshuRadioOption(
                                label = method.label,
                                selected = paymentMethod == method.label,
                                onClick = { paymentMethod = method.label }
                            )
                        }
                    }
                }

                // 备注（字数限制 + 实时计数）
                item {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= NOTE_MAX_CHARS) note = it },
                        label = { Text("备注") },
                        colors = cangshuTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        supportingText = {
                            Text(
                                text = "已输入 ${note.length} 字",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }

            // 图片保存 loading 遮罩
            LoadingOverlay(visible = savingImage, text = "正在保存图片…")
        }
    }

    // 定位失败弹窗
    if (locateFailed) {
        AlertDialog(
            onDismissRequest = { locateFailed = false },
            title = { Text("定位失败") },
            text = { Text("未能获取当前位置，请检查定位服务是否开启，或手动填写位置。") },
            confirmButton = {
                TextButton(onClick = { locateFailed = false }) { Text("知道了") }
            }
        )
    }

    // 图片保存失败弹窗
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

    // 日期 + 时间选择器（iOS 闹钟式滚轮弹窗）
    if (showDateTimePicker) {
        DateTimeWheelSheet(
            initialMs = dateMs,
            onDismiss = { showDateTimePicker = false },
            onConfirm = { ms -> dateMs = ms; showDateTimePicker = false }
        )
    }
}
