package com.cangshu.ui.navigation

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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
import com.cangshu.ui.components.CssEase
import com.cangshu.ui.components.GlassTier
import com.cangshu.ui.components.LocalLiquidGlassState
import com.cangshu.ui.components.PercentShape50
import com.cangshu.ui.components.liquidGlass
import com.cangshu.ui.components.pressEffect
import com.cangshu.ui.components.rippleClickable
import com.cangshu.ui.expense.AddExpenseScreen
import com.cangshu.ui.expense.BillDetailSheet
import com.cangshu.ui.expense.ExpenseScreen
import com.cangshu.ui.mihui.MihuiOverlay
import com.cangshu.ui.settings.AboutScreen
import com.cangshu.ui.settings.CategorySettingsScreen
import com.cangshu.ui.settings.InterfaceThemeScreen
import com.cangshu.ui.settings.SettingsScreen
import com.cangshu.ui.settings.StatusSettingsScreen
import com.cangshu.ui.theme.LocalIsDark
import com.cangshu.ui.theme.CangshuTokens
import com.cangshu.ui.theme.CardShadowColor
import com.cangshu.ui.theme.PRESS_ALPHA
import com.cangshu.ui.theme.SystemOrange
import com.cangshu.ui.theme.barGlassFill
import com.cangshu.ui.theme.tabPillSpring
import com.cangshu.ui.theme.tabSelectedFill
import com.cangshu.ui.theme.BorderHairline
import com.cangshu.ui.theme.DarkBorderHairline
import com.cangshu.ui.theme.DarkLabelSecondary
import com.cangshu.ui.theme.DarkSecondarySystemBackground
import com.cangshu.ui.theme.LabelSecondary
import com.cangshu.ui.theme.SystemBackground
import com.cangshu.ui.theme.GradientBackground
import com.cangshu.ui.theme.ThemePrefs
import com.cangshu.ui.theme.ThemeState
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
    val icon: ImageVector   // 模版为实心图标 + 无文字，选中态靠 主色/放大/上移/下划线 表达
)

/** 起点与终点都是 Tab 页时走纯淡入过渡，避免 Tab 间横向滑动 */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTabToTab(): Boolean {
    val from = initialState.destination.route?.startsWith("tab_") == true
    val to = targetState.destination.route?.startsWith("tab_") == true
    return from && to
}

private val tabs = listOf(
    TabDestination("tab_assets", "藏书", Icons.Outlined.Home),
    TabDestination("tab_expense", "记账", Icons.Outlined.CreditCard),
    TabDestination("tab_wishlist", "心愿", Icons.Outlined.FavoriteBorder),
    TabDestination("tab_trends", "趋势", Icons.Outlined.ShowChart),
    TabDestination("tab_settings", "设置", Icons.Outlined.Settings)
)

/** AI 独立出列：熔岩灯图标置于底栏最右，无文字标签（与主 Tab 视觉分离） */
private val aiTab = TabDestination("tab_ai", "AI", Icons.Filled.AutoAwesome)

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
                IosTabBar(
                    tabs = tabs,
                    currentRoute = currentRoute,
                    onTabClick = onTabClick,
                    onAiClick = { onTabClick(aiTab) },
                    aiLabel = aiTab.label
                )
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

/**
 * 底部 Tab 栏 —— iOS 通栏磨砂导航（2026-09-18 全 App iOS 化重做）。
 *
 * 被推翻的是 v1.0.8 那条 Uiverse「3bdel3ziz-T/lucky-bullfrog-15」移植：居中实色胶囊 +
 * 图标下划线指示。逐像素基准留在 docs/底部Tab栏-2026-09-18-shots/（本地不入库）。
 *
 * 形态（按用户三轮反馈收敛）：
 * - 栏底：liquidGlass(Prominent) = 真实背景折射 + 30dp 模糊，填充 barGlassFill
 *   （深白 8% / 浅白 68%）。规范明写「不要纯黑实心背景」。
 * - 5 项等分，**只有图标、无文字标签**（装机反馈：小字去掉、图标太小 → 26dp）。
 * - 选中：与栏同一圆角档位的**扁圆胶囊**（上下内收 6dp），白色磨砂 + 极淡阴影。
 *   浅色档胶囊是纯白、栏底是 68% 白，不加阴影会糊成一片。
 * - 位移与宽度都走 tabPillSpring（dampingRatio 0.8 / stiffness 400），欠阻尼所以到位带过冲；
 *   选中槽位的图标同弹簧轻微放大回弹。
 * - 未选中 #8E8E93；图标取 Icons.Outlined.*（Material 线性族，最接近 SF Symbols 线性；
 *   笔画宽度由字形设计固定，改不到规范写的 1.5）。
 * - AI 入口：独立橙色磨砂圆盘浮在栏右端，不与主栏同容器；熔岩灯动画保留。
 *
 * 为什么槽位用确定性几何而不是实测回报：初版靠每项内容块 onGloballyPositioned 回报
 * 「相对栏根左边缘 + 宽度」来定位胶囊，结果是首帧没有测量值 → 胶囊 alpha=0 不可见，
 * 之后每帧还要重测，横滑动效在机上基本看不出来。槽位等宽后位置就是 `槽宽 × 序号`，
 * 第一帧即有确定目标值，弹簧动画必然可见。
 */
@Composable
private fun IosTabBar(
    tabs: List<TabDestination>,
    currentRoute: String?,
    onTabClick: (TabDestination) -> Unit,
    onAiClick: () -> Unit,
    aiLabel: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 自定义 bottomBar 不带系统导航栏避让，需手动处理手势条区域
            .navigationBarsPadding()
            .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // ---- ① 通栏磨砂导航 ----
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(TAB_BAR_HEIGHT)
        ) {
            val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
            val barShape = RoundedCornerShape(CangshuTokens.Radius.lg)
            // 槽位等宽：胶囊位置 = 槽宽 × 选中序号，确定性计算，不参与测量回环
            val slotWidth = maxWidth / tabs.size.coerceAtLeast(1)
            // 扁圆胶囊：与栏同一圆角档位，上下各内收 6dp
            val pillShape = RoundedCornerShape(CangshuTokens.Radius.lg)

            val pillX by animateDpAsState(
                targetValue = slotWidth * selectedIndex + TAB_PILL_INSET,
                animationSpec = tabPillSpring(),
                label = "tabPillX"
            )
            val pillW by animateDpAsState(
                targetValue = slotWidth - TAB_PILL_INSET * 2f,
                animationSpec = tabPillSpring(),
                label = "tabPillW"
            )

            // 栏底玻璃单独一层，内容行叠在上面
            Box(
                Modifier
                    .fillMaxSize()
                    .liquidGlass(
                        barShape,
                        GlassTier.Prominent,
                        refractContent = true,
                        fill = barGlassFill()
                    )
            )
            // 选中胶囊：与栏同形状的扁圆，弹簧横移（欠阻尼 → 到位带轻微回弹）。
            // 极淡阴影必需：浅色档胶囊是纯白、栏底是 68% 白，无阴影时两者糊成一片。
            Box(
                modifier = Modifier
                    .offset(x = pillX, y = TAB_PILL_INSET)
                    .width(pillW)
                    .height(TAB_BAR_HEIGHT - TAB_PILL_INSET * 2)
                    .shadow(
                        2.dp, pillShape, clip = false,
                        ambientColor = CardShadowColor, spotColor = CardShadowColor
                    )
                    .liquidGlass(pillShape, GlassTier.Compact, fill = tabSelectedFill())
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEach { tab ->
                    IosTabItem(
                        tab = tab,
                        selected = currentRoute == tab.route,
                        // weight 只能在 Row 作用域里取，所以由这里传进槽位
                        modifier = Modifier.weight(1f),
                        onClick = { onTabClick(tab) }
                    )
                }
            }
        }

        // ---- ② AI 独立磨砂圆盘：与主栏分离，浮在右侧 ----
        Spacer(Modifier.width(8.dp))
        AiFloatingPlate(onClick = onAiClick, label = aiLabel)
    }
}

/**
 * 单个 Tab 项：只有图标（文字标签按需求去掉，图标放大到 26dp），
 * 整槽可点，无水波纹；选中图标带一点回弹。
 */
@Composable
private fun IosTabItem(
    tab: TabDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val contentColor by animateColorAsState(
        targetValue = if (selected) tabAccent() else tabIdle(),
        animationSpec = tween(220),
        label = "tabContentColor"
    )
    // 回弹：选中槽位图标轻微放大，走同一个欠阻尼弹簧所以会过冲一点
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = tabPillSpring(),
        label = "tabIconBounce"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (pressed) PRESS_ALPHA else 1f,
        animationSpec = tween(if (pressed) 60 else 180),
        label = "tabPressAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .rippleClickable(interactionSource, onClickLabel = tab.label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = contentColor,
            modifier = Modifier
                .scale(iconScale)
                .size(TAB_ICON_SIZE)
        )
    }
}

/**
 * AI 悬浮磨砂圆盘：熔岩灯动画原样保留（那是单独一轮 1:1 还原的成果），
 * 只在下面垫一块橙色磨砂玻璃，让入口读起来是个规范按钮。
 *
 * 关键：玻璃盘必须是 matchParentSize 的兄弟层。把 liquidGlass 挂在承载内容的父 Box 上，
 * 它会连带裁掉熔岩灯溢出到盘外的光晕 —— 同类坑在新增 FAB 上踩过一次。
 */
@Composable
private fun AiFloatingPlate(
    onClick: () -> Unit,
    label: String
) {
    val isDark = LocalIsDark.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .size(TAB_AI_PLATE)
            .pressEffect(pressed)
            .rippleClickable(interactionSource, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .matchParentSize()
                .liquidGlass(
                    PercentShape50,
                    GlassTier.Prominent,
                    refractContent = true,
                    fill = SystemOrange.copy(alpha = if (isDark) 0.26f else 0.34f)
                )
        )
        AiLavaBlob(size = 46.dp)
    }
}

// ---- 底部 Tab 栏参数（iOS 通栏导航：只有图标，无文字标签）----
private val TAB_BAR_HEIGHT = 56.dp       // 去掉文字标签后按图标居中收一档
private val TAB_ICON_SIZE = 26.dp        // 图标放大（原先 21dp + 文字，太小）
private val TAB_PILL_INSET = 6.dp        // 选中胶囊上下/左右内收，与栏同圆角 → 扁圆
private val TAB_AI_PLATE = 56.dp         // AI 磨砂圆盘直径（与页面新增 FAB 同档）

/** 选中色：主蓝（浅 #007AFF / 深 #0A84FF），取自全局 colorScheme，不另立常量 */
@Composable
private fun tabAccent(): Color = MaterialTheme.colorScheme.primary

/** 未选中图标与文字色：规范 #8E8E93（LabelSecondary 已统一该值，深浅同值） */
@Composable
private fun tabIdle(): Color = LabelSecondary
