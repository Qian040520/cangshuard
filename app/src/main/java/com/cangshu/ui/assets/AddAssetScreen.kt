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

internal const val NOTE_MAX_CHARS = 200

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
