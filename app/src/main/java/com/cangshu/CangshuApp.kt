package com.cangshu

import android.app.Application
import com.cangshu.data.local.CangshuDatabase
import com.cangshu.data.repository.AssetRepository
import com.cangshu.data.repository.BillRepository
import com.cangshu.data.sync.LocalOnlySyncRepository
import com.cangshu.data.sync.SyncRepository
import java.io.File

/**
 * Application：手动 DI 容器（替代 Hilt，减少构建复杂度）
 */
class CangshuApp : Application() {

    private val database by lazy { CangshuDatabase.getInstance(this) }

    val assetRepository: AssetRepository by lazy { AssetRepository(database.assetDao()) }
    val billRepository: BillRepository by lazy { BillRepository(database.billDao()) }
    val syncRepository: SyncRepository by lazy { LocalOnlySyncRepository() }

    /** 估算本地存储占用（数据库 + 图片目录） */
    fun storageUsage(): String {
        var bytes = 0L
        try {
            val db = getDatabasePath("cangshu.db")
            if (db.exists()) bytes += db.length()
            val dir = File(filesDir, "images")
            if (dir.exists()) dir.walkTopDown().forEach { if (it.isFile) bytes += it.length() }
        } catch (_: Exception) {
        }
        return when {
            bytes < 1024 -> "${bytes} B"
            bytes < 1024 * 1024 -> String.format(java.util.Locale.CHINA, "%.1f KB", bytes / 1024.0)
            else -> String.format(java.util.Locale.CHINA, "%.1f MB", bytes / 1024.0 / 1024.0)
        }
    }
}
