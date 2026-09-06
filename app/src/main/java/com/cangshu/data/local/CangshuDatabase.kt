package com.cangshu.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * 本地数据库（对齐 CoreData 主上下文）
 */
@Database(
    entities = [
        AssetEntity::class,
        BillEntity::class,
        AssetTagEntity::class,
        RevenueRecordEntity::class,
        CustomFieldEntity::class
    ],
    version = 3,
    // 导出 schema 到 app/schemas/（KSP room.schemaLocation 配置），
    // 作为后续 Room Migration 的基线快照，必须提交进 Git
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class CangshuDatabase : RoomDatabase() {

    abstract fun assetDao(): AssetDao
    abstract fun billDao(): BillDao

    companion object {
        @Volatile
        private var INSTANCE: CangshuDatabase? = null

        fun getInstance(context: Context): CangshuDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CangshuDatabase::class.java,
                    "cangshu.db"
                )
                    .addMigrations(Migration1To2(context.applicationContext), Migration2To3())
                    .build().also { INSTANCE = it }
            }
    }
}
