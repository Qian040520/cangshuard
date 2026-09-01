package com.cangshu.data.local

import androidx.room.Embedded
import androidx.room.Relation
import com.cangshu.domain.Asset

/**
 * 资产 + 三个子表的关系聚合（@Relation 自动关联查询）
 */
data class AssetWithRelations(
    @Embedded val asset: AssetEntity,
    @Relation(parentColumn = "id", entityColumn = "assetId")
    val tags: List<AssetTagEntity>,
    @Relation(parentColumn = "id", entityColumn = "assetId")
    val revenueRecords: List<RevenueRecordEntity>,
    @Relation(parentColumn = "id", entityColumn = "assetId")
    val customFields: List<CustomFieldEntity>
)

fun AssetWithRelations.toDomain(): Asset = asset.toDomain().copy(
    tags = tags.map { it.tag },
    revenueRecords = revenueRecords.map { it.toDomain() },
    customFields = customFields.map { it.toDomain() }
)
