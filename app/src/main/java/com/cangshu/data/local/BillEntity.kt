package com.cangshu.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.cangshu.domain.Bill

/**
 * 记账表（对齐 CoreData BillEntity）
 *
 * v2 变更：去掉 backgroundImageData（BLOB），图片统一走 backgroundImagePath 文件。
 */
@Entity(tableName = "bills")
@TypeConverters(Converters::class)
data class BillEntity(
    @PrimaryKey val id: String,
    val amount: Double,
    val isExpense: Boolean,
    val date: Long,
    val year: Int,
    val month: Int,
    val day: Int,
    val merchant: String?,
    val location: String?,
    val paymentMethod: String,
    val note: String?,
    val backgroundImagePath: String?,
    val createdAt: Long,
    val updatedAt: Long
)

fun BillEntity.toDomain(): Bill = Bill(
    id = id,
    amount = amount,
    isExpense = isExpense,
    date = date,
    year = year,
    month = month,
    day = day,
    merchant = merchant,
    location = location,
    paymentMethod = paymentMethod,
    note = note,
    backgroundImagePath = backgroundImagePath,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun Bill.toEntity(): BillEntity = BillEntity(
    id = id,
    amount = amount,
    isExpense = isExpense,
    date = date,
    year = year,
    month = month,
    day = day,
    merchant = merchant,
    location = location,
    paymentMethod = paymentMethod,
    note = note,
    backgroundImagePath = backgroundImagePath,
    createdAt = createdAt,
    updatedAt = updatedAt
)
