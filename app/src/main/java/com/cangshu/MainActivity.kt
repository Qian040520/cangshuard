package com.cangshu

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cangshu.data.config.AssetConfigStore
import com.cangshu.domain.Asset
import com.cangshu.domain.Bill
import com.cangshu.ui.assets.AddAssetScreen
import com.cangshu.ui.assets.AssetDetailSheet
import com.cangshu.ui.assets.AssetsScreen
import com.cangshu.ui.expense.AddExpenseScreen
import com.cangshu.ui.expense.BillDetailSheet
import com.cangshu.ui.expense.ExpenseScreen
import com.cangshu.ui.settings.AboutScreen
import com.cangshu.ui.settings.CategorySettingsScreen
import com.cangshu.ui.settings.SettingsScreen
import com.cangshu.ui.settings.StatusSettingsScreen
import com.cangshu.ui.splash.SplashScreen
import com.cangshu.ui.theme.CangshuTheme
import com.cangshu.ui.theme.GradientBackground
import com.cangshu.ui.theme.ThemeMode
import com.cangshu.ui.theme.ThemePrefs
import com.cangshu.ui.theme.ThemeState
import com.cangshu.ui.trends.TrendsScreen
import com.cangshu.util.ImageStorage
import com.cangshu.util.OcrHelper
import com.cangshu.viewmodel.AssetViewModel
import com.cangshu.viewmodel.AssetViewModelFactory
import com.cangshu.viewmodel.ExpenseViewModel
import com.cangshu.viewmodel.ExpenseViewModelFactory
import com.cangshu.viewmodel.OcrDraft
import com.cangshu.ui.components.GlassBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class MainActivity : ComponentActivity() {

    // ---- 快捷记账：全局状态 ----
    var navController: NavHostController? = null
    var expenseVm: ExpenseViewModel? = null
    private var lastTrigger = 0L

    // 系统选图器（免权限；选付款页面截图 → OCR 提取 → 预填表单）
    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            handleOcrPhoto(uri)
        } else {
            Toast.makeText(this, "已取消选择图片，快捷记账终止", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // 必须在 super.onCreate 之前注册：让 postSplashScreenTheme 正常切换
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 初始化全局外观模式（跟随系统/白天/黑夜）
        ThemeState.mode = ThemePrefs(this).mode
        // 快捷记账磁贴触发：首帧渲染后自动进入选图 OCR 流程
        if (intent.getBooleanExtra(QuickAccountTileService.EXTRA_QUICK_ACCOUNT, false)) {
            window.decorView.postDelayed({ startQuickAccount("快捷磁贴") }, 600)
        }
        setContent {
            // 读取全局外观模式（跟随系统/白天/黑夜），计算是否暗色
            val themeMode = ThemeState.mode
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            CangshuTheme(darkTheme = darkTheme) {
                AppRoot()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(QuickAccountTileService.EXTRA_QUICK_ACCOUNT, false)) {
            window.decorView.postDelayed({ startQuickAccount("快捷磁贴") }, 600)
        }
    }

    // ---- 快捷记账总入口（选图 OCR，无需屏幕录制授权，稳定不闪退）----
    private fun startQuickAccount(source: String) {
        if (System.currentTimeMillis() - lastTrigger < 2000) return
        lastTrigger = System.currentTimeMillis()
        Toast.makeText(
            this,
            "快捷记账（$source）：请在支付页截图后，从相册选择该截图",
            Toast.LENGTH_LONG
        ).show()
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // ---- 选图 → OCR 提取 → 预填充记账表单 ----
    private fun handleOcrPhoto(uri: Uri) {
        val vm = expenseVm ?: return
        lifecycleScope.launch {
            // 解码 + OCR + 保存图片（后台线程，避免大图阻塞）
            val ocr = withContext(Dispatchers.Default) {
                val bitmap = OcrHelper.decode(this@MainActivity, uri)
                bitmap?.let { b ->
                    val r = OcrHelper.recognize(b)
                    b.recycle()
                    r
                }
            }
            val path = ImageStorage.saveImage(this@MainActivity, uri, "snap")

            // 位置：OCR 未识别到时，尝试定位（有权限时，无需强制授权）
            var location = ocr?.location
            if (location.isNullOrBlank() && ContextCompat.checkSelfPermission(
                    this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                location = try {
                    val client = com.google.android.gms.location.LocationServices
                        .getFusedLocationProviderClient(this@MainActivity)
                    val loc = client.lastLocation.awaitOrNull()
                    loc?.let { l ->
                        val gc = android.location.Geocoder(this@MainActivity, java.util.Locale.CHINA)
                        gc.getFromLocation(l.latitude, l.longitude, 1)?.firstOrNull()?.let { addr ->
                            listOfNotNull(addr.adminArea, addr.locality, addr.subLocality, addr.thoroughfare)
                                .joinToString("")
                        } ?: "%.4f, %.4f".format(l.latitude, l.longitude)
                    }
                } catch (e: Exception) { null }
            }

            vm.ocrDraft.value = OcrDraft(
                amount = ocr?.amount,
                merchant = ocr?.merchant,
                location = location,
                paymentMethod = ocr?.paymentMethod,
                dateMs = ocr?.dateMs,
                snapshotPath = path
            )
            navController?.navigate("add_expense") {
                launchSingleTop = true
            }
        }
    }

    /** Task 转可挂起（避免额外引入 coroutines-play-services 依赖） */
    private suspend fun <T> com.google.android.gms.tasks.Task<T>.awaitOrNull(): T? =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            addOnSuccessListener { cont.resume(it) }
            addOnFailureListener { cont.resume(null) }
        }
}

/** 底部导航目的地（4 Tab：记账（首页）→ 藏书 → 趋势 → 设置） */
private data class TabDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val tabs = listOf(
    TabDestination("tab_expense", "记账", Icons.Outlined.ReceiptLong),
    TabDestination("tab_assets", "藏书", Icons.Outlined.Book),
    TabDestination("tab_trends", "趋势", Icons.Outlined.BarChart),
    TabDestination("tab_settings", "设置", Icons.Outlined.Settings)
)

@Composable
private fun AppRoot() {
    var showSplash by remember { mutableStateOf(true) }

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
    } else {
        MainScaffold()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold() {
    val context = LocalContext.current
    val app = context.applicationContext as CangshuApp
    val activity = context as? MainActivity

    // ViewModel（手动 DI）
    val assetViewModel: AssetViewModel = viewModel(
        factory = AssetViewModelFactory(
            app.assetRepository,
            AssetConfigStore(context)
        )
    )
    val expenseViewModel: ExpenseViewModel = viewModel(
        factory = ExpenseViewModelFactory(app.billRepository)
    )
    activity?.expenseVm = expenseViewModel

    val navController = rememberNavController()
    activity?.navController = navController

    // Sheet 状态（仅详情弹窗；新增/编辑走 Navigation 路由）
    var detailAsset by remember { mutableStateOf<Asset?>(null) }
    var detailBill by remember { mutableStateOf<Bill?>(null) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    GradientBackground {
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        bottomBar = {
            if (currentRoute?.startsWith("tab_") == true) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    GlassBar(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 28.dp
                    ) {
                        NavigationBar(
                            containerColor = androidx.compose.ui.graphics.Color.Transparent,
                            tonalElevation = 0.dp
                        ) {
                            tabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        if (tab.route == "tab_assets") {
                                            assetViewModel.isAsset.value = true
                                        }
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "tab_expense",
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            // iOS 式滑动切换
            enterTransition = {
                slideInHorizontally(initialOffsetX = { it / 4 }, animationSpec = tween(350)) + fadeIn(tween(350))
            },
            exitTransition = {
                slideOutHorizontally(targetOffsetX = { -it / 4 }, animationSpec = tween(350)) + fadeOut(tween(350))
            },
            popEnterTransition = {
                slideInHorizontally(initialOffsetX = { -it / 4 }, animationSpec = tween(350)) + fadeIn(tween(350))
            },
            popExitTransition = {
                slideOutHorizontally(targetOffsetX = { it / 4 }, animationSpec = tween(350)) + fadeOut(tween(350))
            }
        ) {
            // 记账（首页）
            composable("tab_expense") {
                ExpenseScreen(
                    viewModel = expenseViewModel,
                    onAddBill = { navController.navigate("add_expense") },
                    onOpenBill = { detailBill = it },
                    onSnapshotBill = { snapshotPath ->
                        navController.navigate("add_expense?snapshotPath=$snapshotPath")
                    }
                )
            }
            // 藏书
            composable("tab_assets") {
                AssetsScreen(
                    viewModel = assetViewModel,
                    onAddAsset = { navController.navigate("add_asset") },
                    onOpenAsset = { detailAsset = it }
                )
            }
            // 趋势（双视图：藏书 / 记账）
            composable("tab_trends") {
                TrendsScreen(
                    viewModel = assetViewModel,
                    expenseViewModel = expenseViewModel
                )
            }
            // 设置（底部 Tab 入口）
            composable("tab_settings") {
                val ctx = LocalContext.current
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenStatus = { navController.navigate("settings_status") },
                    onOpenCategory = { navController.navigate("settings_category") },
                    onOpenAbout = { navController.navigate("settings_about") },
                    themeMode = ThemeState.mode,
                    onThemeModeChange = { mode -> ThemePrefs(ctx).mode = mode }
                )
            }
            // 藏书专项配置：状态设置 / 分类设置
            composable("settings_status") {
                StatusSettingsScreen(
                    viewModel = assetViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable("settings_category") {
                CategorySettingsScreen(
                    viewModel = assetViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            // 关于软件（含打赏占位）
            composable("settings_about") {
                AboutScreen(onBack = { navController.popBackStack() })
            }

            // ---- 新增 / 编辑资产 ----
            composable(
                route = "add_asset?assetId={assetId}",
                arguments = listOf(
                    navArgument("assetId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val assetId = entry.arguments?.getString("assetId")
                AddAssetScreen(
                    viewModel = assetViewModel,
                    assetId = assetId,
                    onClose = { navController.popBackStack() }
                )
            }

            // ---- 新增 / 编辑账单（快捷记账 OCR 结果经 ocrDraft 预填充）----
            composable(
                route = "add_expense?billId={billId}&snapshotPath={snapshotPath}",
                arguments = listOf(
                    navArgument("billId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("snapshotPath") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val billId = entry.arguments?.getString("billId")
                val snapshotPath = entry.arguments?.getString("snapshotPath")
                AddExpenseScreen(
                    viewModel = expenseViewModel,
                    billId = billId,
                    snapshotPath = snapshotPath,
                    onClose = { navController.popBackStack() }
                )
            }
        }
    }

    // ---- 资产详情 Sheet ----
    detailAsset?.let { asset ->
        AssetDetailSheet(
            asset = asset,
            viewModel = assetViewModel,
            onDismiss = { detailAsset = null },
            onEdit = {
                detailAsset = null
                navController.navigate("add_asset?assetId=${it.id}")
            }
        )
    }

    // ---- 账单详情 Sheet ----
    detailBill?.let { bill ->
        BillDetailSheet(
            bill = bill,
            viewModel = expenseViewModel,
            onDismiss = { detailBill = null },
            onEdit = {
                detailBill = null
                navController.navigate("add_expense?billId=${it.id}")
            }
        )
    }
    } // GradientBackground
}
