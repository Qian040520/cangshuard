package com.cangshu

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.animation.core.tween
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
import com.cangshu.domain.Asset
import com.cangshu.domain.Bill
import com.cangshu.ui.assets.AddAssetScreen
import com.cangshu.ui.assets.AssetDetailSheet
import com.cangshu.ui.assets.AssetsScreen
import com.cangshu.ui.expense.AddExpenseScreen
import com.cangshu.ui.expense.BillDetailSheet
import com.cangshu.ui.expense.ExpenseScreen
import com.cangshu.ui.settings.SettingsScreen
import com.cangshu.ui.splash.SplashScreen
import com.cangshu.ui.theme.CangshuTheme
import com.cangshu.ui.theme.GradientBackground
import com.cangshu.ui.trends.TrendsScreen
import com.cangshu.ui.wishlist.WishlistScreen
import com.cangshu.viewmodel.AssetViewModel
import com.cangshu.viewmodel.AssetViewModelFactory
import com.cangshu.viewmodel.ExpenseViewModel
import com.cangshu.viewmodel.ExpenseViewModelFactory
import com.cangshu.ui.components.GlassBar

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CangshuTheme {
                AppRoot()
            }
        }
    }
}

/** 底部导航目的地 */
private data class TabDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val tabs = listOf(
    TabDestination("tab_assets", "藏书", Icons.Outlined.Book),
    TabDestination("tab_expense", "记账", Icons.Outlined.ReceiptLong),
    TabDestination("tab_wishlist", "心愿", Icons.Outlined.FavoriteBorder),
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
    val navController = rememberNavController()
    val context = LocalContext.current
    val app = context.applicationContext as CangshuApp

    // ViewModel（手动 DI）
    val assetViewModel: AssetViewModel = viewModel(
        factory = AssetViewModelFactory(app.assetRepository)
    )
    val expenseViewModel: ExpenseViewModel = viewModel(
        factory = ExpenseViewModelFactory(app.billRepository)
    )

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
                // 液态玻璃底部导航栏
                GlassBar(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NavigationBar(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        tonalElevation = 0.dp
                    ) {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = {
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
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "tab_assets",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            // iOS 式滑动切换：新页面从右滑入，返回时向右滑出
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
            // 5 个主 Tab
            composable("tab_assets") {
                AssetsScreen(
                    viewModel = assetViewModel,
                    onAddAsset = { navController.navigate("add_asset") },
                    onOpenAsset = { detailAsset = it }
                )
            }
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
            composable("tab_wishlist") {
                WishlistScreen(
                    viewModel = assetViewModel,
                    onAddWish = { navController.navigate("add_asset") },
                    onOpenWish = { detailAsset = it },
                    onConverted = {
                        // 转为资产成功后：切回藏书 Tab 并恢复资产视角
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
            composable("tab_trends") {
                TrendsScreen(viewModel = assetViewModel)
            }
            composable("tab_settings") {
                SettingsScreen()
            }

            // ---- 新增 / 编辑资产（路由方式：返回键自动生效）----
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

            // ---- 新增 / 编辑账单（路由方式）----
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
