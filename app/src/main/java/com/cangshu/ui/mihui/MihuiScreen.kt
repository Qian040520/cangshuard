package com.cangshu.ui.mihui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.HapticFeedbackConstants
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.webkit.WebViewAssetLoader
import com.cangshu.domain.Asset
import com.cangshu.domain.serviceDays
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val GSON = Gson()

/** 无实拍封面时的镭射卡底色（按 id 稳定取色，同一本书每次进入颜色一致） */
private val BOOK_COLORS = listOf(
    "#5a1a2a", "#1a3a6a", "#2a4a3a", "#4a2a5a", "#1a1a2a",
    "#5a2a3a", "#6a5a1a", "#0f2a5a", "#2a2a4a", "#1a4a5a"
)

/** 一次渲染的卡片上限（说明书性能建议：≤30 张） */
private const val MAX_CARDS = 30

private data class MihuiBook(
    val id: String,
    val name: String,
    val author: String,
    val price: Double,
    val date: String,
    val days: Int,
    val note: String,
    val color: String,
    val hasCover: Boolean
)

private fun Asset.toMihuiBook(dateFmt: SimpleDateFormat): MihuiBook = MihuiBook(
    id = id,
    name = name.ifBlank { "未命名" },
    author = listOfNotNull(
        category?.takeIf { it.isNotBlank() },
        tags.firstOrNull()
    ).firstOrNull().orEmpty(),
    price = price,
    date = purchaseDate?.let { dateFmt.format(Date(it)) } ?: "—",
    days = serviceDays,
    note = notes?.trim().orEmpty(),
    color = BOOK_COLORS[Math.floorMod(id.hashCode(), BOOK_COLORS.size)],
    hasCover = !imagePath.isNullOrBlank()
)

/**
 * 「觅回」全屏 3D 藏书预览：
 * WebView 加载本地 assets/mihui（纯 CSS 3D 卡片轮播），藏书数据经 JS 桥注入。
 * 展示全部藏书（最多 30 张）；封面按可视窗口按需加载、串行解码；退出时销毁 WebView 释放渲染内存。
 */
@Composable
fun MihuiOverlay(assetsFlow: StateFlow<List<Asset>>, onExit: () -> Unit) {
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    // StateFlow(WhileSubscribed) 冷启动时 value 是空表占位：drop(1) 跳过重放的占位值，
    // 等本次订阅 Room 的第一次真实发射（空或非空都算决议完成）；
    // 超时仅兜底"库确实为空且无新发射"，避免慢冷启动被误判为空表并把空 JSON 冻进 JS 桥
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(assetsFlow) {
        if (assetsFlow.value.isNotEmpty()) {
            loaded = true
        } else {
            try {
                withTimeout(1500) { assetsFlow.drop(1).first() }
            } catch (_: TimeoutCancellationException) {
            }
            loaded = true
        }
    }

    val booksJson = remember(assetsFlow, loaded) {
        val fmt = SimpleDateFormat("yyyy.MM.dd", Locale.CHINA)
        val books = assetsFlow.value
            .sortedBy { it.purchaseDate ?: it.createdAt }
            .takeLast(MAX_CARDS)
            .map { it.toMihuiBook(fmt) }
        GSON.toJson(books)
    }
    val statusBarTop = WindowInsets.statusBars.getTop(density)
    val navBarBottom = WindowInsets.navigationBars.getBottom(density)
    val insetsJson = remember(statusBarTop, navBarBottom) {
        GSON.toJson(mapOf("top" to statusBarTop, "bottom" to navBarBottom))
    }

    val exitHandler = remember { Handler(Looper.getMainLooper()) }
    // 封面串行解码：JS 侧按可视窗口按需请求，此处再串行化避免大藏书量并行解码挤爆内存
    val coverMutex = remember { Mutex() }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var exited by remember { mutableStateOf(false) }
    fun performExit() {
        if (exited) return
        exited = true
        exitHandler.removeCallbacksAndMessages(null)
        onExit()
    }

    // 系统返回：先走 JS 散场动画（卡片散回宇宙深处再关），1.2s 未回调则兜底退出
    BackHandler(enabled = webView != null) {
        webView?.evaluateJavascript("window.__requestExit && window.__requestExit()", null)
        exitHandler.postDelayed({ performExit() }, 1200)
    }

    // 深空场景下系统栏图标转浅色，退出恢复
    DisposableEffect(Unit) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = controller?.isAppearanceLightStatusBars
        val prevNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (prevStatus != null) controller?.isAppearanceLightStatusBars = prevStatus
            if (prevNav != null) controller?.isAppearanceLightNavigationBars = prevNav
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF01020A))
    ) {
        if (loaded) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        // 星云背景视频需要免手势自动播放（muted + playsinline）
                        settings.mediaPlaybackRequiresUserGesture = false
                        setBackgroundColor(android.graphics.Color.BLACK)
                        overScrollMode = View.OVER_SCROLL_NEVER
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false
                        addJavascriptInterface(
                            MihuiBridge(
                                booksJson = booksJson,
                                insetsJson = insetsJson,
                                loadCover = { id, cb ->
                                    val path = assetsFlow.value.firstOrNull { it.id == id }?.imagePath
                                    scope.launch {
                                        val dataUrl = withContext(Dispatchers.IO) {
                                            coverMutex.withLock { encodeCover(path) }
                                        }
                                        cb(dataUrl)
                                    }
                                },
                                postJs = { js -> post { evaluateJavascript(js, null) } },
                                hapticAction = { post { performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) } },
                                closeAction = { post { performExit() } }
                            ),
                            "MihuiNative"
                        )
                        // 本地资源 https 化：file:// 协议下视频纹理会被 WebGL 判为跨源污染（黑屏），
                        // 经 WebViewAssetLoader 走 https 域名即可正常上传 GPU
                        val assetLoader = WebViewAssetLoader.Builder()
                            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                            .build()
                        webViewClient = object : WebViewClient() {
                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest
                            ): WebResourceResponse? {
                                return assetLoader.shouldInterceptRequest(request.url)
                            }

                            override fun onPageFinished(v: WebView, url: String) {
                                v.evaluateJavascript("window.__start && window.__start()", null)
                            }

                            override fun onRenderProcessGone(
                                v: WebView,
                                detail: RenderProcessGoneDetail
                            ): Boolean {
                                post { performExit() }
                                return true
                            }
                        }
                        loadUrl("https://appassets.androidplatform.net/assets/mihui/index.html")
                        webView = this
                    }
                }
            )
        }
    }

    // 销毁 WebView：释放 WebGL context 与纹理内存（说明书要求）
    DisposableEffect(Unit) {
        onDispose {
            exitHandler.removeCallbacksAndMessages(null)
            webView?.destroy()
            webView = null
        }
    }
}

/** JS 桥：页面与 App 的唯一通道（方法运行在 WebView 的 JS 线程，回调均已 post 回主线程） */
private class MihuiBridge(
    private val booksJson: String,
    private val insetsJson: String,
    private val loadCover: (id: String, cb: (String?) -> Unit) -> Unit,
    private val postJs: (String) -> Unit,
    private val hapticAction: () -> Unit,
    private val closeAction: () -> Unit
) {
    @JavascriptInterface
    fun getBooksJson(): String = booksJson

    @JavascriptInterface
    fun getInsets(): String = insetsJson

    @JavascriptInterface
    fun requestCover(id: String) {
        loadCover(id) { dataUrl ->
            if (dataUrl != null) {
                postJs(
                    "window.__applyCover && window.__applyCover(${GSON.toJson(id)}, ${GSON.toJson(dataUrl)})"
                )
            }
        }
    }

    @JavascriptInterface
    fun haptic() = hapticAction()

    @JavascriptInterface
    fun close() = closeAction()
}

/** 封面图 → base64 data URL（降采样到长边 640，避免大图拖慢注入） */
private fun encodeCover(path: String?): String? {
    if (path.isNullOrBlank()) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 640 || bounds.outHeight / sample > 640) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeFile(path, opts) ?: return null
        val longest = maxOf(bmp.width, bmp.height)
        val scaled = if (longest > 640) {
            val s = 640f / longest
            Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * s).toInt().coerceAtLeast(1),
                (bmp.height * s).toInt().coerceAtLeast(1),
                true
            )
        } else bmp
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
        "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }
}
