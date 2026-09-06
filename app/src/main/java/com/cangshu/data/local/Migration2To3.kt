package com.cangshu.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v2 → v3 迁移：心愿嵌套分组
 * - assets 新增 isWishGroup（大类标记，默认 0）
 * - assets 新增 parentWishId（子心愿挂到所属大类下，默认 NULL）
 * 老数据全部是普通资产/心愿，默认值即正确语义。
 */
class Migration2To3 : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE assets ADD COLUMN isWishGroup INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE assets ADD COLUMN parentWishId TEXT DEFAULT NULL")
    }
}
