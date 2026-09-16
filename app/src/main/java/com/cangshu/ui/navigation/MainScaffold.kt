package com.cangshu.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.chrisbanes.haze.hazeSource
import com.cangshu.AutoAccountHolder
import com.cangshu.CangshuApp
import com.cangshu.QuickAccountCoordinator
import com.cangshu.data.config.AssetConfigStore
import com.cangshu.domain.Asset
import com.cangshu.domain.Bill
import com.cangshu.ui.assets.AddAssetScreen
import com.cangshu.ui.assets.AssetDetailSheet
import com.cangshu.ui.assets.AssetsScreen
import com.cangshu.ui.ai.AiAssistantScreen
import com.cangshu.ui.components.AiLavaBlob
import com.cangshu.ui.components.GlassBar
import com.cangshu.ui.components.LocalLiquidGlassState
import com.cangshu.ui.components.GlassTier
import com.cangshu.ui.components.liquidGlass
import com.cangshu.ui.expense.AddExpenseScreen
import com.cangshu.ui.expense.BillDetailSheet
import com.cangshu.ui.expense.ExpenseScreen
import com.cangshu.ui.mihui.MihuiOverlay
import com.cangshu.ui.settings.AboutScreen
import com.cangshu.ui.settings.CategorySettingsScreen
import com.cangshu.ui.settings.InterfaceThemeScreen
import com.cangshu.ui.settings.SettingsScreen
import com.cangshu.ui.settings.StatusSettingsScreen
import com.cangshu.ui.theme.GradientBackground
import com.cangshu.ui.theme.ThemePrefs
import com.cangshu.ui.theme.ThemeState
import com.cangshu.ui.theme.textL2
import com.cangshu.ui.trends.TrendsScreen
import com.cangshu.ui.wishlist.WishlistScreen
import com.cangshu.util.AutoBackup
import com.cangshu.util.LocationLookup
import com.cangshu.viewmodel.AiAssistantViewModel
import com.cangshu.viewmodel.AiAssistantViewModelFactory
import com.cangshu.viewmodel.AssetViewModel
import com.cangshu.viewmodel.AssetViewModelFactory
import com.cangshu.viewmodel.ExpenseViewModel
import com.cangshu.viewmodel.ExpenseViewModelFactory
import com.cangshu.viewmodel.OcrDraft
import kotlinx.coroutines.flow.combine

/** 底部导航目的地（6 Tab：记账（首页）→ 藏书 → 心愿 → AI 助手 → 趋势 → 设置） */
private data class TabDestination(
    val route: String,
    val label: String,
    val icon: ImageVector   // 统一线性图标，选中/未选中仅靠颜色区分（iOS Tab Bar 做法）
)

/** 起点与终点都是 Tab 页时走纯淡入过渡，避免 Tab 间横向滑动 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabToTab(): Boolean {
    val from = initialState.destination.route?.startsWith("tab_") == true
    val to = targetState.destination.route?.startsWith("tab_") == true
    return from && to
}

private val tabs = listOf(
    TabDestination("tab_expense", "记账", Icons.AutoMirrored.Outlined.ReceiptLong),
    TabDestination("tab_assets", "藏书", Icons.Outlined.Book),
    TabDestination("tab_wishlist", "心愿", Icons.Outlined.FavoriteBorder),
    TabDestination("tab_trends", "趋势", Icons.Outlined.BarChart),
    TabDestination("tab_settings", "设置", Icons.Outlined.Settings)
)

/** AI 独立出列：熔岩灯图标置于底栏最右，无文字标签（与主 Tab 视觉分离） */
private val aiTab = TabDestination("tab_ai", "AI", Icons.Outlined.AutoAwesome)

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
        factory = ExpenseViewModelFactory(app.billRepository, app.dailyBudgetConfigStore)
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

    // ---- 定时本地备份：到期则在启动时静默导出（每日/每周，见设置页开关）----
    LaunchedEffect(Unit) {
        if (AutoBackup.maybeRun(context, app)) {
            Toast.makeText(
                context,
                "已自动备份到 ${AutoBackup.describeLocation(context)}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // ---- 快捷记账（无障碍路径）：消费读取结果（冷启动直接取一次 + 后续磁贴触发经 Coordinator 订阅）----
    LaunchedEffect(Unit) {
        suspend fun consume() {
            val capture = AutoAccountHolder.take() ?: return
            val location = capture.location ?: LocationLookup.resolve(context)
            expenseViewModel.ocrDraft.value = OcrDraft(
                amount = capture.amount,
                merchant = capture.merchant,
                location = location,
                paymentMethod = capture.paymentMethod,
                dateMs = capture.dateMs ?: System.currentTimeMillis(),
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

    // ---- 快捷记账（主路径）：选付款截图 OCR。磁贴 / 记账页右上角按钮统一走这里 ----
    val pickSnapshot = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { expenseViewModel.processSnapshot(context, it) }
    }
    LaunchedEffect(Unit) {
        fun launchPicker() {
            // 消费后清除待处理标记，避免陈旧请求在 Activity 重建后误弹选图器
            QuickAccountCoordinator.takePendingSnapshotRequest()
            pickSnapshot.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        // 冷启动补偿：磁贴在 Compose 收集器就绪前发出的请求先落标记，这里取一次
        if (QuickAccountCoordinator.takePendingSnapshotRequest()) launchPicker()
        QuickAccountCoordinator.snapshotTrigger.collect { launchPicker() }
    }
    // 识别完成 → 跳转记账表单（从 ExpenseScreen 上移，磁贴与按钮共用同一出口）
    LaunchedEffect(Unit) {
        expenseViewModel.snapshotProcessed.collect { path ->
            navController.navigate("add_expense?snapshotPath=${Uri.encode(path)}")
        }
    }

    // Sheet 状态（仅详情弹窗；新增/编辑走 Navigation 路由）
    var detailAsset by remember { mutableStateOf<Asset?>(null) }
    var detailBill by remember { mutableStateOf<Bill?>(null) }
    // 觅回：长按藏书卡片进入的全屏 3D 藏书预览
    var showMihui by remember { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 底部 Tab 点击：切换藏书 / 心愿数据源视角后导航
    val onTabClick: (TabDestination) -> Unit = { tab ->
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
    }

    GradientBackground {
    val liquidGlassState = LocalLiquidGlassState.current
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentRoute?.startsWith("tab_") == true) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        // 自定义 bottomBar 不带系统导航栏避让，需手动处理手势条区域
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    GlassBar(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 28.dp
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                        ) {
                            // 主 Tab 5 个均分；AI 熔岩灯完全隔离（不参与指示器与玻璃选中效果）
                            val sepW = 10.dp
                            val aiSlotW = 52.dp
                            val mainW = maxWidth - sepW - aiSlotW
                            val tabWidth = mainW / tabs.size
                            val isAiSelected = currentRoute == aiTab.route
                            val selectedIndex =
                                tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
                            // iOS 风格透明圆形指示器：只在 5 个主 Tab 间弹性滑动；
                            // AI 选中时整圆淡出（熔岩灯自身即选中标识，不参与玻璃效果）
                            val indicatorX by animateDpAsState(
                                targetValue = tabWidth * selectedIndex + (tabWidth - 40.dp) / 2f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                ),
                                label = "tabIndicatorX"
                            )
                            val indicatorAlpha by animateFloatAsState(
                                targetValue = if (isAiSelected) 0f else 1f,
                                animationSpec = tween(150),
                                label = "tabIndicatorAlpha"
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = indicatorX, y = 6.dp)
                                    .size(40.dp)
                                    .alpha(indicatorAlpha)
                                    .liquidGlass(CircleShape, GlassTier.Compact)
                            )
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                tabs.forEach { tab ->
                                    BottomTabItem(
                                        tab = tab,
                                        selected = currentRoute == tab.route,
                                        onClick = { onTabClick(tab) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                // 分离：竖向发丝线
                                Box(
                                    modifier = Modifier
                                        .width(sepW)
                                        .fillMaxHeight()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.Center)
                                            .width(1.dp)
                                            .height(26.dp)
                                            .background(
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                                                RoundedCornerShape(1.dp)
                                            )
                                    )
                                }
                                // AI 熔岩灯（无文字标签、无玻璃选中效果，只保留原生动画，1.2×）
                                val aiInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .width(aiSlotW)
                                        .fillMaxHeight()
                                        .clickable(
                                            interactionSource = aiInteraction,
                                            indication = null,
                                            onClickLabel = aiTab.label,
                                            onClick = { onTabClick(aiTab) }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AiLavaBlob(size = 48.dp)
                                }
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
                // NavHost 是更高 zIndex 的内容 source：底栏在其外部，
                // 可同时折射页面背景与滚动内容；页面内 Glass 按 Behind 策略
                // 只取低 zIndex 的背景 source，避免绘制自身所在 source。
                .then(
                    if (liquidGlassState != null) {
                        Modifier.hazeSource(liquidGlassState, zIndex = 1f)
                    } else {
                        Modifier
                    }
                )
                // 不画底色：底色由底层 GradientBackground 提供（默认灰 / 自定义纯色图片）。
                // 此处若再画不透明 colorScheme.background 会盖住自定义背景，
                // 默认模式下两者色值相同所以从未暴露。
                .padding(innerPadding)
                // 官方要求：Scaffold 内容用 padding 后必须 consume，否则子页面的
                // Scaffold/TopAppBar/imePadding 会重复叠加系统栏 inset
                // （AI 聊天页输入栏因此被抬高 ~125dp、与键盘之间出现大空隙）
                .consumeWindowInsets(innerPadding),
            // Tab 间切换：iOS 18 式淡入 + 微缩放（0.96→1）；进出详情页：iOS 式滑动 + 淡入
            enterTransition = {
                if (isTabToTab()) {
                    fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(220, easing = EaseOut),
                        transformOrigin = TransformOrigin.Center
                    )
                } else slideInHorizontally(initialOffsetX = { it / 4 }, animationSpec = tween(350)) + fadeIn(tween(350))
            },
            exitTransition = {
                if (isTabToTab()) fadeOut(tween(200))
                else slideOutHorizontally(targetOffsetX = { -it / 4 }, animationSpec = tween(350)) + fadeOut(tween(350))
            },
            popEnterTransition = {
                if (isTabToTab()) {
                    fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.96f,
                        animationSpec = tween(220, easing = EaseOut),
                        transformOrigin = TransformOrigin.Center
                    )
                } else slideInHorizontally(initialOffsetX = { -it / 4 }, animationSpec = tween(350)) + fadeIn(tween(350))
            },
            popExitTransition = {
                if (isTabToTab()) fadeOut(tween(200))
                else slideOutHorizontally(targetOffsetX = { it / 4 }, animationSpec = tween(350)) + fadeOut(tween(350))
            }
        ) {
            // 记账（首页）
            composable("tab_expense") {
                ExpenseScreen(
                    viewModel = expenseViewModel,
                    onAddBill = { navController.navigate("add_expense") },
                    onOpenBill = { detailBill = it },
                    onQuickSnapshot = { QuickAccountCoordinator.requestSnapshot() }
                )
            }
            // 藏书
            composable("tab_assets") {
                AssetsScreen(
                    viewModel = assetViewModel,
                    onAddAsset = { navController.navigate("add_asset") },
                    onOpenAsset = { detailAsset = it },
                    onEnterMihui = { showMihui = true }
                )
            }
            // 心愿（与藏书共用 ViewModel 与数据表，靠 isAsset=false 区分数据源）
            composable("tab_wishlist") {
                WishlistScreen(
                    viewModel = assetViewModel,
                    onAddWish = { navController.navigate("add_asset?wish=true") },
                    onOpenWish = { detailAsset = it },
                    onAddWishToGroup = { group ->
                        navController.navigate("add_asset?wish=true&parentId=${group.id}")
                    },
                    onEditWish = { wish ->
                        navController.navigate("add_asset?assetId=${wish.id}")
                    },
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
            // AI 助手
            composable("tab_ai") {
                val aiViewModel: AiAssistantViewModel = viewModel(
                    factory = AiAssistantViewModelFactory(
                        app.assetRepository,
                        app.billRepository,
                        app.aiConfigStore,
                        app.adaptiveBrain
                    )
                )
                AiAssistantScreen(viewModel = aiViewModel)
            }
            // 设置（底部 Tab 入口）
            composable("tab_settings") {
                val ctx = LocalContext.current
                SettingsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenStatus = { navController.navigate("settings_status") },
                    onOpenCategory = { navController.navigate("settings_category") },
                    onOpenAbout = { navController.navigate("settings_about") },
                    onOpenInterfaceTheme = { navController.navigate("settings_interface_theme") },
                    themeMode = ThemeState.mode,
                    onThemeModeChange = { mode -> ThemePrefs(ctx).mode = mode }
                )
            }
            // 界面与主题（浅色深色切换 + 主题背景 / 颜色调节）
            composable("settings_interface_theme") {
                val ctx = LocalContext.current
                InterfaceThemeScreen(
                    onBack = { navController.popBackStack() },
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

            // ---- 新增 / 编辑资产（wish=true 从心愿 Tab 进入；parentId 从大类抽屉内进入）----
            composable(
                route = "add_asset?assetId={assetId}&wish={wish}&parentId={parentId}",
                arguments = listOf(
                    navArgument("assetId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("wish") {
                        type = NavType.BoolType
                        defaultValue = false
                    },
                    navArgument("parentId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val assetId = entry.arguments?.getString("assetId")
                val isWish = entry.arguments?.getBoolean("wish") ?: false
                val parentId = entry.arguments?.getString("parentId")
                AddAssetScreen(
                    viewModel = assetViewModel,
                    assetId = assetId,
                    defaultIsAsset = !isWish,
                    defaultParentWishId = parentId,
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
    detailAsset?.let { snapshot ->
        // 按 id 取实时流：Sheet 内切换状态后头部胶囊/日均需立即刷新，快照会停在旧值
        val live by assetViewModel.allAssets.collectAsState()
        AssetDetailSheet(
            asset = live.firstOrNull { it.id == snapshot.id } ?: snapshot,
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

    // ---- 觅回：全屏 3D 藏书预览（长按藏书卡片进入）----
    if (showMihui) {
        MihuiOverlay(
            assetsFlow = assetViewModel.allAssets,
            onExit = { showMihui = false }
        )
    }
    } // GradientBackground
}

/** 底部 Tab 单项（线性图标 24dp + 文字 11sp；选中 = 主蓝 + 轻微放大弹性动画，未选中 = L2 灰） */
@Composable
private fun BottomTabItem(
    tab: TabDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else textL2()
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tabIconScale"
    )
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxHeight()
            // Apple 无 ripple：默认按压态是直角矩形色块，切在圆角玻璃条上会露出白/灰直角边；
            // 选中反馈已由滑动圆形指示器 + 图标弹性缩放承担
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(14.dp))
        Icon(
            tab.icon,
            contentDescription = tab.label,
            tint = tint,
            modifier = Modifier
                .size(24.dp)
                .scale(iconScale)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            tab.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold
                else androidx.compose.ui.text.font.FontWeight.Normal
            ),
            color = tint
        )
    }
}
