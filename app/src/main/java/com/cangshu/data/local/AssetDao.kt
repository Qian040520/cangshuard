package com.cangshu.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * 资产 DAO（对齐项目书 AssetDao）
 *
 * v2：读返回 AssetWithRelations（含 tags / revenueRecords / customFields），
 * 写走 upsertWithRelations（同事务维护子表）。
 */
@Dao
interface AssetDao {

    // ---- 读：关系聚合 ----

    @Transaction
    @Query("SELECT * FROM assets WHERE isAsset = :isAsset ORDER BY createdAt DESC")
    fun observeAssets(isAsset: Boolean): Flow<List<AssetWithRelations>>

    @Transaction
    @Query("SELECT * FROM assets WHERE isAsset = :isAsset")
    suspend fun getAllOnce(isAsset: Boolean): List<AssetWithRelations>

    @Transaction
    @Query("SELECT * FROM assets WHERE id = :id")
    suspend fun getById(id: String): AssetWithRelations?

    /** 批量取（删除前先读出图片路径，用于同步清理文件） */
    @Transaction
    @Query("SELECT * FROM assets WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<AssetWithRelations>

    // ---- 写：整体 upsert（先删子表再插，保证一致） ----

    @Transaction
    suspend fun upsertWithRelations(
        asset: AssetEntity,
        tags: List<AssetTagEntity>,
        revenue: List<RevenueRecordEntity>,
        custom: List<CustomFieldEntity>
    ) {
        upsert(asset)
        deleteTagsFor(asset.id)
        deleteRevenueFor(asset.id)
        deleteCustomFor(asset.id)
        insertTags(tags)
        insertRevenue(revenue)
        insertCustom(custom)
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(asset: AssetEntity)

    @Delete
    suspend fun delete(asset: AssetEntity)

    @Query("DELETE FROM assets WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<String>)

    @Query("UPDATE assets SET isAsset = :isAsset WHERE id IN (:ids)")
    suspend fun updateIsAsset(ids: List<String>, isAsset: Boolean)

    /** 批量修改分类 */
    @Query("UPDATE assets SET category = :category WHERE id IN (:ids)")
    suspend fun updateCategory(ids: List<String>, category: String?)

    /** 批量修改状态（sold 同时置 isSold） */
    @Query("UPDATE assets SET status = :status, isSold = :isSold WHERE id IN (:ids)")
    suspend fun updateStatus(ids: List<String>, status: String, isSold: Boolean)

    // ---- 子表：asset_tags ----

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(tags: List<AssetTagEntity>)

    @Query("DELETE FROM asset_tags WHERE assetId = :assetId")
    suspend fun deleteTagsFor(assetId: String)

    // ---- 子表：revenue_records ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRevenue(records: List<RevenueRecordEntity>)

    @Query("DELETE FROM revenue_records WHERE assetId = :assetId")
    suspend fun deleteRevenueFor(assetId: String)

    // ---- 子表：custom_fields ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustom(fields: List<CustomFieldEntity>)

    @Query("DELETE FROM custom_fields WHERE assetId = :assetId")
    suspend fun deleteCustomFor(assetId: String)
}
