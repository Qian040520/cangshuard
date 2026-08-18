package com.cangshu.data.repository

import com.cangshu.data.local.BillDao
import com.cangshu.data.local.toDomain
import com.cangshu.data.local.toEntity
import com.cangshu.domain.Bill
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 记账仓库
 */
class BillRepository(private val dao: BillDao) {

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

    suspend fun delete(bill: Bill) = dao.delete(bill.toEntity())

    suspend fun deleteMany(ids: List<String>) = dao.deleteMany(ids)
}
