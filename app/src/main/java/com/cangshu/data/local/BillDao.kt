package com.cangshu.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * 记账 DAO
 */
@Dao
interface BillDao {

    @Query("SELECT * FROM bills ORDER BY date DESC")
    fun observeAll(): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE year = :y AND month = :m ORDER BY date DESC")
    fun observeMonth(y: Int, m: Int): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE year = :y ORDER BY date DESC")
    fun observeYear(y: Int): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills WHERE year = :y AND month = :m AND day = :d ORDER BY date DESC")
    fun observeDay(y: Int, m: Int, d: Int): Flow<List<BillEntity>>

    /** 自定义时间段查询（date 毫秒区间） */
    @Query("SELECT * FROM bills WHERE date >= :startMs AND date < :endMs ORDER BY date DESC")
    fun observeRange(startMs: Long, endMs: Long): Flow<List<BillEntity>>

    @Query("SELECT * FROM bills")
    suspend fun getAllOnce(): List<BillEntity>

    @Query("SELECT * FROM bills WHERE id = :id")
    suspend fun getById(id: String): BillEntity?

    /** 批量取实体（删除前先读出图片路径，用于同步清理文件） */
    @Query("SELECT * FROM bills WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<BillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bill: BillEntity)

    @Delete
    suspend fun delete(bill: BillEntity)

    @Query("DELETE FROM bills WHERE id IN (:ids)")
    suspend fun deleteMany(ids: List<String>)
}
