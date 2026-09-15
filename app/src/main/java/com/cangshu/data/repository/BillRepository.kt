package com.cangshu.data.repository

import androidx.paging.PagingSource
import androidx.sqlite.db.SimpleSQLiteQuery
import com.cangshu.data.local.BillDao
import com.cangshu.data.local.BillEntity
import com.cangshu.data.local.BillSums
import com.cangshu.data.local.toDomain
import com.cangshu.data.local.toEntity
import com.cangshu.domain.Bill
import com.cangshu.domain.BillSortRule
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

    // ---- SQL 聚合（统计面板 / 每日耗尽条，不再拉全量进内存求和） ----

    fun observeMonthSums(y: Int, m: Int): Flow<BillSums> = dao.observeMonthSums(y, m)
    fun observeYearSums(y: Int): Flow<BillSums> = dao.observeYearSums(y)
    fun observeDaySums(y: Int, m: Int, d: Int): Flow<BillSums> = dao.observeDaySums(y, m, d)
    fun observeRangeSums(startMs: Long, endMs: Long): Flow<BillSums> = dao.observeRangeSums(startMs, endMs)

    /**
     * 分页数据源：WHERE/ORDER BY 在这里拼，占位符传参防注入。
     * [range] 非空时优先于年/月/日条件。
     */
    fun billPagingSource(
        year: Int, month: Int, day: Int,
        range: Pair<Long, Long>?,
        sortRule: BillSortRule
    ): PagingSource<Int, BillEntity> {
        val where = StringBuilder()
        val args = ArrayList<Any>()
        if (range != null) {
            where.append("date >= ? AND date < ?")
            args.add(range.first); args.add(range.second)
        } else {
            where.append("year = ?"); args.add(year)
            if (month > 0) { where.append(" AND month = ?"); args.add(month) }
            if (month > 0 && day > 0) { where.append(" AND day = ?"); args.add(day) }
        }
        val orderBy = when (sortRule) {
            BillSortRule.DATE_DESC -> "date DESC"
            BillSortRule.DATE_ASC -> "date ASC"
            BillSortRule.AMOUNT_DESC -> "amount DESC"
            BillSortRule.AMOUNT_ASC -> "amount ASC"
        }
        return dao.pagingBills(
            SimpleSQLiteQuery("SELECT * FROM bills WHERE $where ORDER BY $orderBy", args.toArray())
        )
    }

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
