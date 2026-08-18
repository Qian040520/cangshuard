package com.cangshu.data.sync

/**
 * 云端同步预留接口
 *
 * 对应 iOS 版 CoreDataManager.enableCloudSync()。
 * 本版本仅本地存储（Room），不接云端。
 * 未来接入 Firebase Firestore / Room + Sync 时，只需实现本接口并替换注入点。
 */
interface SyncRepository {

    /** 是否已启用云端同步 */
    val isCloudSyncEnabled: Boolean

    /** 启用云端同步（未来实现） */
    suspend fun enableCloudSync()

    /** 执行一次全量同步（未来实现） */
    suspend fun syncNow()

    /** 关闭云端同步（未来实现） */
    suspend fun disableCloudSync()
}

/**
 * 空实现：本地存储，未开启云端同步
 */
class LocalOnlySyncRepository : SyncRepository {
    override val isCloudSyncEnabled: Boolean = false

    override suspend fun enableCloudSync() {
        // 预留：待接入云端后实现
    }

    override suspend fun syncNow() {
        // 预留：待接入云端后实现
    }

    override suspend fun disableCloudSync() {
        // 预留：待接入云端后实现
    }
}
