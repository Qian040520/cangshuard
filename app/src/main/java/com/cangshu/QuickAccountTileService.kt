package com.cangshu

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * 快捷记账磁贴（Quick Settings Tile）：
 * 在微信 / 支付宝等付款页，下拉通知栏点一下「快捷记账」，
 * 无障碍服务当场读取当前页面文本 → 金额 / 商户 / 支付方式自动填入新账单，
 * 时间取当下、位置静默定位，商品图片可选。
 *
 * 首次使用需一次性设置：
 * ① 把磁贴拖入快捷设置区（通知栏铅笔编辑）
 * ② 开启「快捷记账」无障碍服务（系统设置 → 无障碍）
 * ③ 授权定位（可选，用于自动填写位置）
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
        val service = AutoAccountService.instance
        if (service != null) {
            // 必须在拉起自家界面前读取：此刻支付页仍是前台窗口
            AutoAccountHolder.pending = try { service.capturePaymentScreen() } catch (e: Exception) { null }
            intent.putExtra(EXTRA_AUTO_ACCOUNT, true)
        } else {
            intent.putExtra(EXTRA_SETUP_GUIDE, true)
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
        const val EXTRA_SETUP_GUIDE = "auto_account_setup_guide"
    }
}
