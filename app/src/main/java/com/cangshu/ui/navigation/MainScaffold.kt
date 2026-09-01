package com.cangshu.ui.navigation

import android.widget.Toast
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cangshu.AutoAccountHolder
import com.cangshu.CangshuApp
import com.cangshu.QuickAccountCoordinator
import com.cangshu.data.config.AssetConfigStore
import com.cangshu.domain.Asset
import com.cangshu.domain.Bill
import com.cangshu.ui.assets.AddAssetScreen
import com.cangshu.ui.assets.AssetDetailSheet
import com.cangshu.ui.assets.AssetsScreen
import com.cangshu.ui.components.GlassBar
import com.cangshu.ui.expense.AddExpenseScreen
import com.cangshu.ui.expense.BillDetailSheet
import com.cangshu.ui.expense.ExpenseScreen
import com.cangshu.ui.settings.AboutScreen
import com.cangshu.ui.settings.CategorySettingsScreen
import com.cangshu.ui.settings.SettingsScreen
import com.cangshu.ui.settings.StatusSettingsScreen
import com.cangshu.ui.theme.GradientBackground
import com.cangshu.ui.theme.ThemePrefs
import com.cangshu.ui.theme.ThemeState
import com.cangshu.ui.trends.TrendsScreen
import com.cangshu.ui.wishlist.WishlistScreen
import com.cangshu.util.LocationLookup
import com.cangshu.viewmodel.AssetViewModel
import com.cangshu.viewmodel.AssetViewModelFactory
import com.cangshu.viewmodel.ExpenseViewModel
import com.cangshu.viewmodel.ExpenseViewModelFactory
import com.cangshu.viewmodel.OcrDraft
import kotlinx.coroutines.flow.combine

/** 底部导航目的地（5 Tab：记账（首页）→ 藏书 → 心愿 → 趋势 → 设置） */
private data class TabDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val tabs = listOf(
    TabDestination("tab_expense", "记账", Icons.Outlined.ReceiptLong),
    TabDestination("tab_assets", "藏书", Icons.Outlined.Book),
    TabDestination("tab_wishlist", "心愿", Icons.Outlined.FavoriteBorder),
    TabDestination("tab_trends", "趋势", Icons.Outlined.BarChart),
    TabDestination("tab_settings", "设置", Icons.Outlined.Settings)
)

/**
 * 主界面脚手架：ViewModel + 导航 + 底部 Tab + 详情 Sheet。
 * 从 MainActivity 拆出，Activity 只保留启动、主题、磁贴信号分发与设置引导弹窗。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScaffold() {
    val context = LocalContext.current
    val app = context.applicationContext as CangshuApp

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

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    // ---- 写操作错误提示：统一 Snackbar（两个 ViewModel 的 writeError 合并监听）----
    LaunchedEffect(assetViewModel, expenseViewModel) {
        combine(assetViewModel.writeError, expenseViewModel.writeError) { a, b -> a ?: b }
            .collect { msg ->
                if (msg != null) {
                    snackbarHostState.showSnackbar(msg)
                    assetViewModel.consumeWriteError()
                    expenseViewModel.consumeWriteError()
                }
            }
    }

    // ---- 快捷记账：消费无障碍读取结果（冷启动直接取一次 + 后续磁贴触发经 Coordinator 订阅）----
    LaunchedEffect(Unit) {
        suspend fun consume() {
            val capture = AutoAccountHolder.take() ?: return
            val location = capture.location ?: LocationLookup.resolve(context)
            expenseViewModel.ocrDraft.value = OcrDraft(
                amount = capture.amount,
                merchant = capture.merchant,
                location = location,
                paymentMethod = capture.paymentMethod,
                dateMs = System.currentTimeMillis(),
                snapshotPath = null
            )
            navController.navigate("add_expense") { launchSingleTop = true }
            if (capture.amount == null) {
                Toast.makeText(context, "未能识别当前页面金额，请手动补全", Toast.LENGTH_SHORT).show()
            }
        }
        consume()
        QuickAccountCoordinator.trigger.collect { consume() }
    }

    // Sheet 状态（仅详情弹窗；新增/编辑走 Navigation 路由）
    var detailAsset by remember { mutableStateOf<Asset?>(null) }
    var detailBill by remember { mutableStateOf<Bill?>(null) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    GradientBackground {
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                                        // 藏书 / 心愿共用 assets 表，靠 isAsset 视角区分数据源
                                        when (tab.route) {
                                            "tab_assets" -> assetViewModel.isAsset.value = true
                                            "tab_wishlist" -> assetViewModel.isAsset.value = false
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
            // 心愿（与藏书共用 ViewModel 与数据表，靠 isAsset=false 区分数据源）
            composable("tab_wishlist") {
                WishlistScreen(
                    viewModel = assetViewModel,
                    onAddWish = { navController.navigate("add_asset?wish=true") },
                    onOpenWish = { detailAsset = it },
                    onConverted = {
                        // 心愿转为资产后跳到藏书 Tab 查看
                        assetViewModel.isAsset.value = true
                        navController.navigate("tab_assets") {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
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

            // ---- 新增 / 编辑资产（wish=true 时从心愿 Tab 进入，类型默认心愿）----
            composable(
                route = "add_asset?assetId={assetId}&wish={wish}",
                arguments = listOf(
                    navArgument("assetId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("wish") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { entry ->
                val assetId = entry.arguments?.getString("assetId")
                val isWish = entry.arguments?.getBoolean("wish") ?: false
                AddAssetScreen(
                    viewModel = assetViewModel,
                    assetId = assetId,
                    defaultIsAsset = !isWish,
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
