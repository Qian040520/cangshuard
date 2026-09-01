package com.cangshu.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * 资产 DAO（对齐项目书 AssetDao）
 */
@Dao
interface AssetDao {

    @Query("SELECT * FROM assets WHERE isAsset = :isAsset ORDER BY createdAt DESC")
    fun observeAssets(isAsset: Boolean): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets WHERE isAsset = :isAsset AND status = :status ORDER BY createdAt DESC")
    fun observeByStatus(isAsset: Boolean, status: String): Flow<List<AssetEntity>>

    @Query("SELECT * FROM assets WHERE isAsset = :isAsset")
    suspend fun getAllOnce(isAsset: Boolean): List<AssetEntity>

    @Query("SELECT * FROM assets WHERE id = :id")
    suspend fun getById(id: String): AssetEntity?

    /** 批量取实体（删除前先读出图片路径，用于同步清理文件） */
    @Query("SELECT * FROM assets WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<AssetEntity>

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
}
