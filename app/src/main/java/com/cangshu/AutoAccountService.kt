package com.cangshu

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.cangshu.util.OcrHelper

/** 磁贴触发时从支付页读取到的记账字段 */
data class AutoAccountCapture(
    val amount: Double? = null,
    val merchant: String? = null,
    val paymentMethod: String? = null,
    val dateMs: Long? = null,
    val location: String? = null,
    val sourcePackage: String? = null
)

/** 磁贴服务 → 主界面的一次性数据交接（同进程传递，消费即清空） */
object AutoAccountHolder {
    @Volatile
    var pending: AutoAccountCapture? = null

    fun take(): AutoAccountCapture? {
        val value = pending
        pending = null
        return value
    }
}

/**
 * 快捷记账触发信号：磁贴点击后由 MainActivity 广播，主界面 Compose 订阅，
 * 在有 ViewModel / NavController 就绪的组合里消费无障碍读取结果，
 * 取代此前「Activity 公开字段 + 600ms 延时」的脆弱时序。
 */
object QuickAccountCoordinator {
    private val _trigger = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(
        extraBufferCapacity = 1
    )
    val trigger: kotlinx.coroutines.flow.SharedFlow<Unit> = _trigger

    /** 截图记账触发信号（磁贴主路径 / 记账页右上角按钮，拉起系统选图器） */
    private val _snapshotTrigger = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(
        extraBufferCapacity = 1
    )
    val snapshotTrigger: kotlinx.coroutines.flow.SharedFlow<Unit> = _snapshotTrigger

    private var lastRequest = 0L
    private var lastSnapshotRequest = 0L

    /** 磁贴在 Compose 收集器就绪前（冷启动）发出的截图请求先落在此标记上，主界面组合后取一次 */
    @Volatile
    private var pendingSnapshotRequest = false

    /** 请求消费一次无障碍读取结果（自带 2s 去抖，避免 onNewIntent 与首帧重复触发） */
    fun requestAutoAccount() {
        val now = System.currentTimeMillis()
        if (now - lastRequest < 2000) return
        lastRequest = now
        _trigger.tryEmit(Unit)
    }

    /** 请求拉起系统选图器做截图 OCR 记账（自带 2s 去抖） */
    fun requestSnapshot() {
        val now = System.currentTimeMillis()
        if (now - lastSnapshotRequest < 2000) return
        lastSnapshotRequest = now
        pendingSnapshotRequest = true
        _snapshotTrigger.tryEmit(Unit)
    }

    /** 取走待处理的截图请求（取后即清，避免陈旧请求在下次重组时误触发选图器） */
    fun takePendingSnapshotRequest(): Boolean {
        val value = pendingSnapshotRequest
        pendingSnapshotRequest = false
        return value
    }
}

/**
 * 快捷记账无障碍服务：
 * 刻意不做任何持续监听（onAccessibilityEvent 为空实现），
 * 仅在用户点击通知栏「快捷记账」磁贴的瞬间读取一次当前前台支付页的文本，
 * 解析出金额 / 商户 / 支付方式后交给主界面预填账单表单。
 */
class AutoAccountService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 留空：本服务不监听事件流，只在磁贴触发时按需读取一次窗口内容
    }

    override fun onInterrupt() {}

    /** 读取当前支付页文本并解析记账字段（仅磁贴点击时调用一次） */
    fun capturePaymentScreen(): AutoAccountCapture? {
        val root = findPaymentRoot() ?: return null
        val packageName = try { root.packageName?.toString() } catch (e: Exception) { null }
        val lines = ArrayList<String>()
        collectTexts(root, lines)
        if (lines.isEmpty()) return null
        val parsed = OcrHelper.parseScreenLines(lines)
        return AutoAccountCapture(
            amount = parsed.amount,
            merchant = parsed.merchant,
            paymentMethod = paymentMethodFromPackage(packageName) ?: parsed.paymentMethod,
            dateMs = parsed.dateMs,
            location = parsed.location,
            sourcePackage = packageName
        )
    }

    /** 优先微信 / 支付宝窗口；否则取非系统界面的活跃窗口；最后回退 rootInActiveWindow */
    private fun findPaymentRoot(): AccessibilityNodeInfo? {
        val wins = try { windows.toList() } catch (e: Exception) { emptyList() }
        for (w in wins) {
            val root = w.root ?: continue
            val pkg = try { root.packageName?.toString() } catch (e: Exception) { null } ?: continue
            if (pkg in PAYMENT_PACKAGES) return root
        }
        for (w in wins) {
            val root = w.root ?: continue
            val pkg = try { root.packageName?.toString() } catch (e: Exception) { null }
            if (w.isActive && pkg != SYSTEM_UI_PACKAGE && pkg != packageName) return root
        }
        return try { rootInActiveWindow } catch (e: Exception) { null }
    }

    /** 深度优先收集窗口内全部可见文本（text + contentDescription） */
    private fun collectTexts(node: AccessibilityNodeInfo, out: ArrayList<String>) {
        try {
            node.text?.let { if (it.isNotBlank()) out.add(it.toString()) }
            node.contentDescription?.let { if (it.isNotBlank()) out.add(it.toString()) }
        } catch (_: Exception) {
        }
        val childCount = try { node.childCount } catch (e: Exception) { 0 }
        for (i in 0 until childCount) {
            try {
                node.getChild(i)?.let { collectTexts(it, out) }
            } catch (_: Exception) {
            }
        }
    }

    /** 由前台包名推断支付方式（比页面文字更可靠） */
    private fun paymentMethodFromPackage(packageName: String?): String? = when (packageName) {
        WECHAT_PACKAGE -> "微信"
        ALIPAY_PACKAGE -> "支付宝"
        else -> null
    }

    companion object {
        @Volatile
        var instance: AutoAccountService? = null
            private set

        fun isRunning(): Boolean = instance != null

        private const val WECHAT_PACKAGE = "com.tencent.mm"
        private const val ALIPAY_PACKAGE = "com.eg.android.AlipayGphone"
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        private val PAYMENT_PACKAGES = setOf(WECHAT_PACKAGE, ALIPAY_PACKAGE)
    }
}
