package com.cangshu.data.config

import android.content.Context
import android.content.SharedPreferences

/**
 * 快捷记账配置（SharedPreferences 本地持久化）。
 *
 * 改版后快捷记账主路径为「选付款截图 OCR」，无障碍读支付页降级为可开关的实验选项，
 * 默认关闭（上架政策风险 + 部分 ROM 读不到支付页窗口）。磁贴点击时按此开关分流：
 * - 关闭（默认）→ 拉起 App 选截图 OCR
 * - 开启且无障碍服务已连接 → 读支付页文本预填
 */
class QuickAccountConfigStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("quick_account_config", Context.MODE_PRIVATE)

    /** 无障碍读支付页开关（默认关，走截图 OCR 主路径） */
    var autoCaptureEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CAPTURE, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CAPTURE, value).apply()

    companion object {
        private const val KEY_AUTO_CAPTURE = "auto_capture_enabled"
    }
}
