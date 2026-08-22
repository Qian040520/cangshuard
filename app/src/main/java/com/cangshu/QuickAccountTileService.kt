package com.cangshu

import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * 快捷记账磁贴（Quick Settings Tile，类似 iOS 快捷指令）：
 * 下拉通知栏 → 点击「快捷记账」→ 打开 App 进入选图 OCR 快捷记账流程。
 * 首次使用需在通知栏编辑（铅笔图标）中把「快捷记账」拖入快捷设置区。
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
            putExtra(EXTRA_QUICK_ACCOUNT, true)
        }
        startActivityAndCollapse(intent)
    }

    companion object {
        const val EXTRA_QUICK_ACCOUNT = "quick_account_tile"
    }
}
