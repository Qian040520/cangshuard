package com.cangshu.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 资产标签（拆自 assets.tags JSON 列，支持标签筛选与索引）
 */
@Entity(
    tableName = "asset_tags",
    primaryKeys = ["assetId", "tag"],
    foreignKeys = [
        ForeignKey(
            entity = AssetEntity::class,
            parentColumns = ["id"],
            childColumns = ["assetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("assetId"), Index("tag")]
)
data class AssetTagEntity(
    val assetId: String,
    val tag: String
)
