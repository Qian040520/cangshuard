package com.cangshu

import android.app.Application
import com.cangshu.ai.AdaptiveBrain
import com.cangshu.data.config.AiConfigStore
import com.cangshu.data.config.AutoBackupConfigStore
import com.cangshu.data.config.DailyBudgetConfigStore
import com.cangshu.data.config.QuickAccountConfigStore
import com.cangshu.data.local.CangshuDatabase
import com.cangshu.data.repository.AssetRepository
import com.cangshu.data.repository.BillRepository
import com.cangshu.data.repository.ImageFileCleaner
import com.cangshu.util.ImageStorage
import java.io.File

/**
 * Application：手动 DI 容器（替代 Hilt，减少构建复杂度）
 */
class CangshuApp : Application() {

    private val database by lazy { CangshuDatabase.getInstance(this) }

    // 删除记录时同步清理磁盘图片，避免孤儿文件只增不减
    private val imageCleaner = ImageFileCleaner { paths ->
        paths.forEach(ImageStorage::deleteImage)
    }

    val assetRepository: AssetRepository by lazy {
        AssetRepository(database.assetDao(), imageCleaner)
    }
    val billRepository: BillRepository by lazy {
        BillRepository(database.billDao(), imageCleaner)
    }

    /** AI 助手配置（名字 / 人设 / TTS / 云端 API），SharedPreferences 持久化 */
    val aiConfigStore: AiConfigStore by lazy { AiConfigStore(this) }

    /** AI 助手大脑：填了 Key 走云端大模型，否则回退本地规则引擎 */
    val adaptiveBrain: AdaptiveBrain by lazy { AdaptiveBrain(aiConfigStore) }

    /** 快捷记账配置（无障碍读支付页开关），SharedPreferences 持久化 */
    val quickAccountConfigStore: QuickAccountConfigStore by lazy { QuickAccountConfigStore(this) }

    /** 每日耗尽预算（0 = 未设置），SharedPreferences 持久化 + StateFlow 响应式 */
    val dailyBudgetConfigStore: DailyBudgetConfigStore by lazy { DailyBudgetConfigStore(this) }

    /** 定时本地备份（关闭 / 每日 / 每周），SharedPreferences 持久化 + StateFlow 响应式 */
    val autoBackupConfigStore: AutoBackupConfigStore by lazy { AutoBackupConfigStore(this) }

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

    /**
     * 收集数据库仍在引用的全部图片路径（藏书主图 / 附加图 / 账单背景图）。
     * 清除缓存时以此为白名单，只删未引用的孤儿文件，避免误删用户图片。
     */
    suspend fun referencedImagePaths(): Set<String> {
        val paths = HashSet<String>()
        // 藏书（isAsset=true）与心愿（isAsset=false）共用 assets 表，两边都要收集
        (assetRepository.getAllOnce(true) + assetRepository.getAllOnce(false)).forEach { a ->
            a.imagePath?.let(paths::add)
            paths.addAll(a.additionalImages)
        }
        billRepository.getAllOnce().forEach { b ->
            b.backgroundImagePath?.let(paths::add)
        }
        return paths
    }
}
