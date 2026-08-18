package com.cangshu.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.cangshu.domain.Asset
import com.cangshu.domain.CustomField
import com.cangshu.domain.RevenueRecord

/**
 * 资产 / 心愿共用表（对齐 CoreData AssetEntity）
 */
@Entity(tableName = "assets")
@TypeConverters(Converters::class)
data class AssetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String?,
    val price: Double,
    val purchaseDate: Long?,
    val status: String,
    val costCalcRule: String,
    val targetDailyMode: String,
    val targetDailyValue: Double,
    val marketPrice: Double,
    val isAsset: Boolean,
    val isPinned: Boolean,
    val isSold: Boolean,
    val excludeFromTotal: Boolean,
    val excludeFromDailyCost: Boolean,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB) val imageData: ByteArray?,
    val imagePath: String?,
    val notes: String?,
    val tags: List<String>,
    val revenueRecords: List<RevenueRecord>,
    val customFields: List<CustomField>,
    val additionalImages: List<String>,
    val createdAt: Long,
    val updatedAt: Long
)

fun AssetEntity.toDomain(): Asset = Asset(
    id = id,
    name = name,
    category = category,
    price = price,
    purchaseDate = purchaseDate,
    status = status,
    costCalcRule = costCalcRule,
    targetDailyMode = targetDailyMode,
    targetDailyValue = targetDailyValue,
    marketPrice = marketPrice,
    isAsset = isAsset,
    isPinned = isPinned,
    isSold = isSold,
    excludeFromTotal = excludeFromTotal,
    excludeFromDailyCost = excludeFromDailyCost,
    imageData = imageData,
    imagePath = imagePath,
    notes = notes,
    tags = tags,
    revenueRecords = revenueRecords,
    customFields = customFields,
    additionalImages = additionalImages,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun Asset.toEntity(): AssetEntity = AssetEntity(
    id = id,
    name = name,
    category = category,
    price = price,
    purchaseDate = purchaseDate,
    status = status,
    costCalcRule = costCalcRule,
    targetDailyMode = targetDailyMode,
    targetDailyValue = targetDailyValue,
    marketPrice = marketPrice,
    isAsset = isAsset,
    isPinned = isPinned,
    isSold = isSold,
    excludeFromTotal = excludeFromTotal,
    excludeFromDailyCost = excludeFromDailyCost,
    imageData = imageData,
    imagePath = imagePath,
    notes = notes,
    tags = tags,
    revenueRecords = revenueRecords,
    customFields = customFields,
    additionalImages = additionalImages,
    createdAt = createdAt,
    updatedAt = updatedAt
)
