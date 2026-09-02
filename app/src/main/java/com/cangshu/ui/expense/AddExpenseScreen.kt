package com.cangshu.ui.expense

import android.Manifest
import android.content.pm.PackageManager
import android.location.Geocoder
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cangshu.domain.Bill
import com.cangshu.domain.PaymentMethod
import com.cangshu.ui.components.AssetImageView
import com.cangshu.ui.theme.cangshuFilterChipColors
import com.cangshu.ui.theme.cangshuTextFieldColors
import com.cangshu.util.ImageStorage
import com.cangshu.viewmodel.ExpenseViewModel
import com.google.android.gms.location.LocationServices
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 新增账单（对齐 iOS AddExpenseView）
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
        androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize()) {}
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
    var showDateTimePicker by remember { mutableStateOf(false) }
    var amountFieldError by remember { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let { backgroundPath = ImageStorage.saveImage(context, it, "bill") }
    }

    // 定位权限
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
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
                }
            }.addOnFailureListener { locating = false }
        }
    }

    fun requestLocation() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            locating = true
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.lastLocation.addOnSuccessListener { loc ->
                locating = false
                if (loc != null) {
                    val gc = Geocoder(context, Locale.CHINA)
                    val addresses = gc.getFromLocation(loc.latitude, loc.longitude, 1)
                    location = addresses?.firstOrNull()?.let {
                        listOfNotNull(it.adminArea, it.locality, it.subLocality, it.thoroughfare)
                            .joinToString("")
                    } ?: "%.4f, %.4f".format(loc.latitude, loc.longitude)
                }
            }.addOnFailureListener { locating = false }
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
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
        onClose()
    }

    Scaffold(
        // 不透明背景：覆盖底层 startDestination（tab_assets）残留，避免"藏书"标题透出
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "新增账单" else "编辑账单") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "关闭")
                    }
                },
                actions = {
                    TextButton(
                        onClick = ::save,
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
            // 背景图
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
                    OutlinedButton(
                        onClick = {
                            pickImage.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("添加背景图")
                    }
                }
            }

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
                    label = { Text("金额 *") },
                    prefix = { Text("¥") },
                    isError = amountFieldError,
                    supportingText = {
                        if (amountFieldError) Text("请输入有效的非负金额")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                    colors = cangshuTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 时间（自动填充当前时间，可点击修改日期和时间）
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDateTimePicker = true }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("时间", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = SimpleDateFormat("yyyy年MM月dd日 HH:mm", Locale.CHINA).format(Date(dateMs)),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { dateMs = System.currentTimeMillis() }) { Text("设为当前") }
                        Icon(
                            Icons.Outlined.Edit,
                            contentDescription = "修改时间",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // 定位
            item {
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("位置") },
                    trailingIcon = {
                        IconButton(onClick = ::requestLocation) {
                            Icon(Icons.Outlined.LocationOn, contentDescription = "获取定位")
                        }
                    },
                    supportingText = {
                        Text(if (locating) "定位中…" else "可自动获取或手动填写")
                    },
                    colors = cangshuTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 支付方式
            item {
                Text("支付方式", style = MaterialTheme.typography.titleSmall)
                PaymentMethod.entries.forEach { method ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { paymentMethod = method.label }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = paymentMethod == method.label,
                            // 整行可点击，圆点不单独响应，避免「点文字无效」的 UX 坑
                            onClick = null
                        )
                        Text(method.label)
                    }
                }
            }

            // 备注
            item {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注") },
                    colors = cangshuTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }
        }
    }

    // 日期 + 时间选择器
    if (showDateTimePicker) {
        DateTimePickerDialog(
            initialMs = dateMs,
            onDismiss = { showDateTimePicker = false },
            onConfirm = { ms -> dateMs = ms; showDateTimePicker = false }
        )
    }
}

/**
 * 日期 + 时间选择对话框
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateTimePickerDialog(
    initialMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val cal = Calendar.getInstance().apply { timeInMillis = initialMs }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMs
    )
    val timePickerState = rememberTimePickerState(
        initialHour = cal.get(Calendar.HOUR_OF_DAY),
        initialMinute = cal.get(Calendar.MINUTE),
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择日期与时间") },
        text = {
            Column {
                DatePicker(state = datePickerState)
                TimePicker(state = timePickerState)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val selected = datePickerState.selectedDateMillis ?: initialMs
                val resultCal = Calendar.getInstance().apply {
                    timeInMillis = selected
                    set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                    set(Calendar.MINUTE, timePickerState.minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onConfirm(resultCal.timeInMillis)
            }) { Text("确定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
