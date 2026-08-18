package com.cangshu.data.repository

import com.cangshu.data.local.AssetDao
import com.cangshu.data.local.toDomain
import com.cangshu.data.local.toEntity
import com.cangshu.domain.Asset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 资产仓库：封装 DAO + Flow，UI 层只面向 domain 模型
 */
class AssetRepository(private val dao: AssetDao) {

    /** 观察资产（isAsset=true）或心愿（isAsset=false） */
    fun observeAssets(isAsset: Boolean): Flow<List<Asset>> =
        dao.observeAssets(isAsset).map { list -> list.map { it.toDomain() } }

    fun observeByStatus(isAsset: Boolean, status: String): Flow<List<Asset>> =
        dao.observeByStatus(isAsset, status).map { list -> list.map { it.toDomain() } }

    suspend fun getAllOnce(isAsset: Boolean): List<Asset> =
        dao.getAllOnce(isAsset).map { it.toDomain() }

    suspend fun getById(id: String): Asset? = dao.getById(id)?.toDomain()

    suspend fun upsert(asset: Asset) = dao.upsert(asset.toEntity())

    suspend fun delete(asset: Asset) = dao.delete(asset.toEntity())

    suspend fun deleteMany(ids: List<String>) = dao.deleteMany(ids)

    /** 批量转为资产 / 心愿（心愿→藏书 Tab） */
    suspend fun updateIsAsset(ids: List<String>, isAsset: Boolean) =
        dao.updateIsAsset(ids, isAsset)

    /** 批量修改分类 */
    suspend fun updateCategory(ids: List<String>, category: String?) =
        dao.updateCategory(ids, category)

    /** 批量修改状态 */
    suspend fun updateStatus(ids: List<String>, status: String, isSold: Boolean) =
        dao.updateStatus(ids, status, isSold)

    /** 批量添加标签（读-改-写，去重） */
    suspend fun addTags(ids: List<String>, newTag: String) {
        if (newTag.isBlank()) return
        ids.forEach { id ->
            val entity = dao.getById(id) ?: return@forEach
            if (!entity.tags.contains(newTag)) {
                dao.upsert(entity.copy(tags = entity.tags + newTag))
            }
        }
    }
}
