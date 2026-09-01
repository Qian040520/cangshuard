package com.cangshu.data.repository

import com.cangshu.data.local.BillDao
import com.cangshu.data.local.toDomain
import com.cangshu.data.local.toEntity
import com.cangshu.domain.Bill
import com.cangshu.domain.imagePaths
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 记账仓库
 */
class BillRepository(
    private val dao: BillDao,
    private val cleaner: ImageFileCleaner = ImageFileCleaner.NOOP
) {

    fun observeAll(): Flow<List<Bill>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    fun observeMonth(y: Int, m: Int): Flow<List<Bill>> =
        dao.observeMonth(y, m).map { list -> list.map { it.toDomain() } }

    fun observeYear(y: Int): Flow<List<Bill>> =
        dao.observeYear(y).map { list -> list.map { it.toDomain() } }

    fun observeDay(y: Int, m: Int, d: Int): Flow<List<Bill>> =
        dao.observeDay(y, m, d).map { list -> list.map { it.toDomain() } }

    fun observeRange(startMs: Long, endMs: Long): Flow<List<Bill>> =
        dao.observeRange(startMs, endMs).map { list -> list.map { it.toDomain() } }

    suspend fun getAllOnce(): List<Bill> = dao.getAllOnce().map { it.toDomain() }

    suspend fun getById(id: String): Bill? = dao.getById(id)?.toDomain()

    suspend fun upsert(bill: Bill) = dao.upsert(bill.toEntity())

    /** 删除单条：先删库再清理引用的背景图文件 */
    suspend fun delete(bill: Bill) {
        dao.delete(bill.toEntity())
        cleaner.deleteAll(bill.imagePaths)
    }

    /** 批量删除：先读出实体取图片路径，再删库、清文件 */
    suspend fun deleteMany(ids: List<String>) {
        if (ids.isEmpty()) return
        val paths = dao.getByIds(ids).flatMap { it.toDomain().imagePaths }
        dao.deleteMany(ids)
        cleaner.deleteAll(paths)
    }
}
