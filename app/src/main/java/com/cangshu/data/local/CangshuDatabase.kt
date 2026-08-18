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
    entities = [AssetEntity::class, BillEntity::class],
    version = 1,
    exportSchema = false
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
                ).build().also { INSTANCE = it }
            }
    }
}
