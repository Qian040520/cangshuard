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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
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
import com.cangshu.ui.components.CssEase
import com.cangshu.ui.components.LocalLiquidGlassState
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
    TabDestination("tab_assets", "藏书", Icons.Filled.Home),
    TabDestination("tab_expense", "记账", Icons.Filled.CreditCard),
    TabDestination("tab_wishlist", "心愿", Icons.Filled.Favorite),
    TabDestination("tab_trends", "趋势", Icons.Filled.ShowChart),
    TabDestination("tab_settings", "设置", Icons.Filled.Settings)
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
                // 模版是页面里居中的一条实色胶囊（section { width: fit-content }），
                // 整组再和 AI 熔岩灯一起水平居中。
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        // 自定义 bottomBar 不带系统导航栏避让，需手动处理手势条区域
                        .navigationBarsPadding()
                        .padding(top = 8.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // ① 主导航胶囊：形状照模版（实色完整胶囊、无磨砂），底色改随主题
                    //    （浅色纯白 / 深色 #2C2C2E，与全 App 卡片同一层），配发丝描边避免糊进页面背景
                    Row(
                        modifier = Modifier
                            .height(TAB_BAR_HEIGHT)
                            .clip(CircleShape)
                            .background(tabSurface())
                            .border(1.dp, tabBorder(), CircleShape)
                    ) {
                        tabs.forEach { tab ->
                            BottomTabItem(
                                tab = tab,
                                selected = currentRoute == tab.route,
                                onClick = { onTabClick(tab) }
                            )
                        }
                    }
                    // ② AI 熔岩灯：完全独立于主导航胶囊之外（不属于本模版）
                    Spacer(Modifier.width(14.dp))
                    val aiInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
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
 * 底部 Tab 栏 —— 以 Uiverse「3bdel3ziz-T/lucky-bullfrog-15」（MIT）为原型的移植 + 两处按需求改造。
 *
 * 原版参照件：galaxy/loaders/3bdel3ziz-T_lucky-bullfrog-15.html（本地，不入库）
 * 浏览器基准：docs/底部Tab栏-2026-09-18-shots/css-bullfrog.png（本地，逐像素量过）
 *
 * 模版实测（基准图为 DPR 2 截图：2 图像像素 = 1dp）：
 *   section   85px = 42.5dp 高 · border-radius 30px 在这个高度的盒子上被 CSS 等比缩到 21.3
 *             = 半高，所以实际是**完整胶囊**；底色 #0C0F14 纯实色（模版没有磨砂）
 *   .label    padding 8 18 → 每项 100px = 50dp 宽（内容 14dp）；4 项 = 200dp，5 项 = 250dp
 *   svg       未选中 27px ≈ 14dp 宽、填充 #52555A；图标中心实测在栏中心上方 1.25dp
 *             （CSS 行内基线布局的副产物，不是居中）
 *   选中      填充变主色 + scale 1.2（32px = 16dp）+ margin-top -5px；实测图标中心在栏中心上方 3.75dp
 *   ::before  下划线 28×4px = 14×2dp、圆角 5dp、主色；未选中宽 0 且 left:50%（从中心长出），
 *             选中 width:100% left:0；实测下划线底边距栏底 10px = 5dp
 *   过渡      svg 300ms、下划线/label 200ms，都是 CSS 缺省 ease
 *
 * 相对模版的改动（都是明确要求的，不是走样）：
 * - 整体放大 1.4×：模版 42.5dp 高的胶囊在手机上太小。栏 60dp、槽位 56dp、图标 22dp、
 *   下划线 20×3dp、上下偏移与底边距同步放大。
 * - 配色改随主题：模版是固定深色胶囊（#0C0F14 底 + #52555A 灰），换成 App 卡片同一层
 *   （浅纯白 / 深 #2C2C2E）+ 发丝描边 + 各自的次要文字灰，见 tabSurface/tabBorder/tabIdle。
 *
 * 移植时必须换算的一处：FA 实心字形几乎填满 14dp 盒子，Material 字形只占 24dp 视口的
 * ~84.5%（size=14 装机实测可见宽仅 11.8dp），所以图标尺寸不能照抄盒子值，
 * 按 14dp 可见宽反推是 16.5dp，放大 1.4× 后取 22dp（可见约 18.5dp）。
 *
 * 其余差异：模版 4 项换成 App 的 5 项（图标取 Material Filled，实心才有模版那种一致的视觉重量）；
 * 模版没有文字标签，这里也不放（a11y 靠 contentDescription）；选中色模版是橙 #D17842，
 * 这里用 App 主蓝（改 tabAccent() 一处即可换回）；栏右侧仍留 AI 熔岩灯位，整组水平居中，
 * 对应模版 section 的 fit-content。
 */
@Composable
private fun BottomTabItem(
    tab: TabDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val hover by interactionSource.collectIsHoveredAsState()
    val accent = tabAccent()
    val idle = tabIdle()
    val iconColor by animateColorAsState(
        targetValue = when {
            selected -> accent
            hover -> accent.copy(alpha = 0.6f)     // 模版 :hover 态（仅鼠标/触控板）
            else -> idle
        },
        animationSpec = tween(ICON_TRANSITION_MS, easing = CssEase),
        label = "tabIconColor"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.2f else 1f,
        animationSpec = tween(ICON_TRANSITION_MS, easing = CssEase),
        label = "tabIconScale"
    )
    val iconLift by animateDpAsState(
        targetValue = if (selected) TAB_ICON_LIFT else TAB_ICON_REST,
        animationSpec = tween(ICON_TRANSITION_MS, easing = CssEase),
        label = "tabIconLift"
    )
    val underlineWidth by animateDpAsState(
        targetValue = if (selected) TAB_ICON_WIDTH else 0.dp,
        animationSpec = tween(LABEL_TRANSITION_MS, easing = CssEase),
        label = "tabUnderline"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (pressed) TAB_PRESSED_ALPHA else 1f,
        animationSpec = tween(if (pressed) 60 else 180),
        label = "tabPressAlpha"
    )

    Box(
        modifier = modifier
            .width(TAB_ITEM_WIDTH)
            .fillMaxHeight()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = tab.label,
                onClick = onClick
            )
            .alpha(contentAlpha)
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = iconColor,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = iconLift)
                .scale(iconScale)
                .size(TAB_ICON_SIZE)
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = TAB_UNDERLINE_BOTTOM)
                .width(underlineWidth)
                .height(TAB_UNDERLINE_HEIGHT)
                .clip(RoundedCornerShape(5.dp))
                .background(accent)
        )
    }
}

// ---- 底部 Tab 栏参数 ----
// 形状与动效取自 Uiverse 模版浏览器实测（见 BottomTabItem 的 KDoc），
// 尺寸整体放大 1.4 倍：模版 42.5dp 高的胶囊在手机上偏小，图标看不清。
private val TAB_BAR_HEIGHT = 60.dp            // 模版 42.5dp × 1.4
private val TAB_ITEM_WIDTH = 56.dp            // 模版 50dp 槽位 → 放大后 56dp（5 项 = 280dp）
private val TAB_ICON_WIDTH = 20.dp            // 下划线宽 = 模版 14dp × 1.4
private val TAB_ICON_SIZE = 22.dp             // 图标绘制尺寸（Material 字形占 24dp 视口 ~84.5%，可见约 18.5dp）
private val TAB_ICON_REST = (-1.75).dp        // 未选中图标中心：模版实测栏中心上方 1.25dp × 1.4
private val TAB_ICON_LIFT = (-5.25).dp        // 选中图标中心：模版实测栏中心上方 3.75dp × 1.4
private val TAB_UNDERLINE_HEIGHT = 3.dp       // 模版 2dp × 1.4
private val TAB_UNDERLINE_BOTTOM = 7.dp       // 模版实测下划线底边距栏底 5dp × 1.4

/**
 * 选中色。模版这里是橙 #D17842；按之前定的改用 App 主蓝（浅 #007AFF / 深 #0A84FF）。
 * 想回到模版原色，只把下面换成 `Color(0xFFD17842)` 即可。
 */
@Composable
private fun tabAccent(): Color = MaterialTheme.colorScheme.primary

/** 栏底色：模版本身是固定深色胶囊，这里改随主题，取全 App 卡片同一层（浅纯白 / 深 #2C2C2E） */
@Composable
private fun tabSurface(): Color =
    if (LocalIsDark.current) DarkSecondarySystemBackground else SystemBackground

/** 发丝描边：白胶囊压在 #F2F2F7 页面灰上对比太弱，沿用卡片那套极细边把它托出来 */
@Composable
private fun tabBorder(): Color =
    if (LocalIsDark.current) DarkBorderHairline else BorderHairline

/** 未选中图标色：模版是 #52555A（为深色底设计），改主题后取各自的次要文字灰 */
@Composable
private fun tabIdle(): Color =
    if (LocalIsDark.current) DarkLabelSecondary else LabelSecondary

private const val ICON_TRANSITION_MS = 300    // .label > svg { transition: 300ms }
private const val LABEL_TRANSITION_MS = 200   // .label / ::before { transition: all 200ms }
private const val TAB_PRESSED_ALPHA = 0.62f
