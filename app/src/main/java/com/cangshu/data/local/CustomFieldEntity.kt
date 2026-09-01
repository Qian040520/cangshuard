package com.cangshu.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.cangshu.domain.CustomField

/**
 * 自定义附加项（拆自 assets.customFields JSON 列）
 */
@Entity(
    tableName = "custom_fields",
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
data class CustomFieldEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val assetId: String,
    val key: String,
    val value: String
)

fun CustomFieldEntity.toDomain(): CustomField = CustomField(key = key, value = value)

fun CustomField.toEntity(assetId: String): CustomFieldEntity =
    CustomFieldEntity(assetId = assetId, key = key, value = value)
