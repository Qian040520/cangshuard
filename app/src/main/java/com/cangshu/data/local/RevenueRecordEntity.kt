package com.cangshu.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.cangshu.domain.RevenueRecord

/**
 * 收益记录（拆自 assets.revenueRecords JSON 列，支持单独更新）
 */
@Entity(
    tableName = "revenue_records",
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["assetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("assetId")]
)
data class RevenueRecordEntity(
    @PrimaryKey val id: String,
    val assetId: String,
    val amount: Double,
    val date: Long?,
    val note: String?
)

fun RevenueRecordEntity.toDomain(): RevenueRecord =
    RevenueRecord(id = id, amount = amount, date = date, note = note)

fun RevenueRecord.toEntity(assetId: String): RevenueRecordEntity =
    RevenueRecordEntity(id = id, assetId = assetId, amount = amount, date = date, note = note)
