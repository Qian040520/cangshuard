package com.cangshu

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.cangshu.data.config.QuickAccountConfigStore

/**
 * 快捷记账磁贴（Quick Settings Tile）：
 * 在微信 / 支付宝等付款页，下拉通知栏点一下「快捷记账」。
 *
 * 改版后主路径为「选付款截图 OCR」：点磁贴拉起 App，弹出系统选图器，选一张支付截图，
 * 金额 / 商户 / 支付方式自动填入新账单。无障碍读支付页降级为可开关的实验选项，
 * 仅在设置里手动开启且服务已连接时走原路径（存在上架政策风险 + 部分 ROM 读不到窗口）。
 *
 * 首次使用需一次性设置：
 * ① 把磁贴拖入快捷设置区（通知栏铅笔编辑）
 * ② 授权定位（可选，用于自动填写位置）
 */
class QuickAccountTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.state = Tile.STATE_ACTIVE
        qsTile?.updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val config = QuickAccountConfigStore(this)
        val service = AutoAccountService.instance
        val capture = if (config.autoCaptureEnabled && service != null) {
            // 无障碍路径（实验选项）：必须在拉起自家界面前读取，此刻支付页仍是前台窗口
            try { service.capturePaymentScreen() } catch (e: Exception) { null }
        } else null
        if (capture != null) {
            AutoAccountHolder.pending = capture
            intent.putExtra(EXTRA_AUTO_ACCOUNT, true)
        } else {
            // 主路径 / 无障碍读不到内容时降级：截图 OCR —— 拉起 App 后弹系统选图器
            intent.putExtra(EXTRA_SNAPSHOT, true)
        }
        launchAndCollapse(intent)
    }

    private fun launchAndCollapse(intent: Intent) {
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    companion object {
        const val EXTRA_AUTO_ACCOUNT = "auto_account_capture"
        const val EXTRA_SNAPSHOT = "quick_account_snapshot"
    }
}
