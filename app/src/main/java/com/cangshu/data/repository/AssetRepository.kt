package com.cangshu.data.repository

import com.cangshu.data.local.AssetDao
import com.cangshu.data.local.AssetTagEntity
import com.cangshu.data.local.toDomain
import com.cangshu.data.local.toEntity
import com.cangshu.domain.Asset
import com.cangshu.domain.imagePaths
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 图片文件清理钩子：删除记录后同步清理磁盘文件，避免孤儿图片只增不减。
 * 由 App 层注入真实实现（ImageStorage），单测时可用 NOOP。
 */
fun interface ImageFileCleaner {
    fun deleteAll(paths: List<String>)

    companion object {
        val NOOP: ImageFileCleaner = ImageFileCleaner { }
    }
}

/**
 * 资产仓库：封装 DAO + Flow，UI 层只面向 domain 模型
 */
class AssetRepository(
    private val dao: AssetDao,
    private val cleaner: ImageFileCleaner = ImageFileCleaner.NOOP
) {

    /** 观察资产（isAsset=true）或心愿（isAsset=false） */
    fun observeAssets(isAsset: Boolean): Flow<List<Asset>> =
        dao.observeAssets(isAsset).map { list -> list.map { it.toDomain() } }

    suspend fun getAllOnce(isAsset: Boolean): List<Asset> =
        dao.getAllOnce(isAsset).map { it.toDomain() }

    suspend fun getById(id: String): Asset? = dao.getById(id)?.toDomain()

    /** 写：标量字段 + 三个子表（同事务，见 AssetDao.upsertWithRelations） */
    suspend fun upsert(asset: Asset) {
        dao.upsertWithRelations(
            asset = asset.toEntity(),
            tags = asset.tags.map { AssetTagEntity(asset.id, it) },
            revenue = asset.revenueRecords.map { it.toEntity(asset.id) },
            custom = asset.customFields.map { it.toEntity(asset.id) }
        )
    }

    /** 删除单条：先删库（子表级联）再清理引用的图片文件 */
    suspend fun delete(asset: Asset) {
        dao.delete(asset.toEntity())
        cleaner.deleteAll(asset.imagePaths)
    }

    /** 批量删除：先读出实体取图片路径，再删库（子表级联）、清文件 */
    suspend fun deleteMany(ids: List<String>) {
        if (ids.isEmpty()) return
        val paths = dao.getByIds(ids).flatMap { it.toDomain().imagePaths }
        dao.deleteMany(ids)
        cleaner.deleteAll(paths)
    }

    /** 批量转为资产 / 心愿（心愿→藏书 Tab） */
    suspend fun updateIsAsset(ids: List<String>, isAsset: Boolean) =
        dao.updateIsAsset(ids, isAsset)

    /** 批量修改分类 */
    suspend fun updateCategory(ids: List<String>, category: String?) =
        dao.updateCategory(ids, category)

    /** 批量修改状态 */
    suspend fun updateStatus(ids: List<String>, status: String, isSold: Boolean) =
        dao.updateStatus(ids, status, isSold)

    /** 批量添加标签（asset_tags 主键去重，IGNORE 跳过已存在） */
    suspend fun addTags(ids: List<String>, newTag: String) {
        val tag = newTag.trim()
        if (tag.isEmpty()) return
        dao.insertTags(ids.map { AssetTagEntity(it, tag) })
    }
}
