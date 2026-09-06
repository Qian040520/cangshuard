package com.cangshu.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverters
import com.cangshu.domain.Asset

/**
 * 资产 / 心愿共用表（对齐 CoreData AssetEntity）
 *
 * v2 变更：去掉 imageData（BLOB）与 tags / revenueRecords / customFields（JSON 列），
 * 分别迁移为文件路径与三张子表（asset_tags / revenue_records / custom_fields）。
 *
 * v3 变更：新增 isWishGroup / parentWishId，支持心愿大类（抽屉）嵌套小心愿。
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
    val isWishGroup: Boolean,
    val parentWishId: String?,
    val imagePath: String?,
    val notes: String?,
    val additionalImages: List<String>,
    val createdAt: Long,
    val updatedAt: Long
)

/** 标量字段 → domain；tags / revenueRecords / customFields 由关系查询（AssetWithRelations）填充 */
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
    isWishGroup = isWishGroup,
    parentWishId = parentWishId,
    imagePath = imagePath,
    notes = notes,
    tags = emptyList(),
    revenueRecords = emptyList(),
    customFields = emptyList(),
    additionalImages = additionalImages,
    createdAt = createdAt,
    updatedAt = updatedAt
)

/** 标量字段 → entity；tags / revenueRecords / customFields 需拆成子表（见 AssetRepository） */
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
    isWishGroup = isWishGroup,
    parentWishId = parentWishId,
    imagePath = imagePath,
    notes = notes,
    additionalImages = additionalImages,
    createdAt = createdAt,
    updatedAt = updatedAt
)
