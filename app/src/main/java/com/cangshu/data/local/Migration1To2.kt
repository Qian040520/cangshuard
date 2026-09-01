package com.cangshu.data.local

import android.content.Context
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.cangshu.domain.CustomField
import com.cangshu.domain.RevenueRecord
import com.cangshu.util.ImageStorage
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * v1 → v2 迁移：
 * 1. BLOB 图片（imageData / backgroundImageData）非空且无文件路径时，写盘并回填路径；
 * 2. tags / revenueRecords / customFields 三个 JSON 列拆成独立表（asset_tags /
 *    revenue_records / custom_fields，外键级联删除）；
 * 3. 表重建去掉 BLOB 与 JSON 旧列。
 *
 * 注意：迁移期间 SQLite 外键约束默认关闭（Room 在 onOpen 才开启），
 * 故 DROP 旧表不会被子表外键阻止；子表外键按表名关联，重建后名称不变。
 */
class Migration1To2(private val context: Context) : Migration(1, 2) {

    private val gson = Gson()

    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. BLOB 图片 → 文件（先做，后续表重建会读取 imagePath）
        migrateAssetBlobs(db)
        migrateBillBlobs(db)

        // 2. 建子表 + JSON → 行
        createChildTables(db)
        migrateTags(db)
        migrateRevenue(db)
        migrateCustom(db)

        // 3. 表重建去掉旧列
        rebuildAssets(db)
        rebuildBills(db)
    }

    // ---- 1. BLOB → 文件 ----

    private fun migrateAssetBlobs(db: SupportSQLiteDatabase) {
        val cursor = db.query("SELECT `id`, `imageData`, `imagePath` FROM assets")
        try {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val blob = if (cursor.isNull(1)) null else cursor.getBlob(1)
                val path = if (cursor.isNull(2)) null else cursor.getString(2)
                if (blob != null && path.isNullOrBlank()) {
                    ImageStorage.saveImage(context, blob, "asset-$id")?.let { file ->
                        db.execSQL(
                            "UPDATE assets SET imagePath = ? WHERE id = ?",
                            arrayOf(file, id)
                        )
                    }
                }
            }
        } finally {
            cursor.close()
        }
    }

    private fun migrateBillBlobs(db: SupportSQLiteDatabase) {
        val cursor = db.query("SELECT `id`, `backgroundImageData`, `backgroundImagePath` FROM bills")
        try {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val blob = if (cursor.isNull(1)) null else cursor.getBlob(1)
                val path = if (cursor.isNull(2)) null else cursor.getString(2)
                if (blob != null && path.isNullOrBlank()) {
                    ImageStorage.saveImage(context, blob, "bill-$id")?.let { file ->
                        db.execSQL(
                            "UPDATE bills SET backgroundImagePath = ? WHERE id = ?",
                            arrayOf(file, id)
                        )
                    }
                }
            }
        } finally {
            cursor.close()
        }
    }

    // ---- 2. 子表 + JSON 迁移 ----

    private fun createChildTables(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `asset_tags` (" +
                "`assetId` TEXT NOT NULL, `tag` TEXT NOT NULL, " +
                "PRIMARY KEY(`assetId`, `tag`), " +
                "FOREIGN KEY(`assetId`) REFERENCES `assets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_asset_tags_assetId` ON `asset_tags` (`assetId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_asset_tags_tag` ON `asset_tags` (`tag`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `revenue_records` (" +
                "`id` TEXT NOT NULL, `assetId` TEXT NOT NULL, `amount` REAL NOT NULL, " +
                "`date` INTEGER, `note` TEXT, PRIMARY KEY(`id`), " +
                "FOREIGN KEY(`assetId`) REFERENCES `assets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_revenue_records_assetId` ON `revenue_records` (`assetId`)")

        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `custom_fields` (" +
                "`rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`assetId` TEXT NOT NULL, `key` TEXT NOT NULL, `value` TEXT NOT NULL, " +
                "FOREIGN KEY(`assetId`) REFERENCES `assets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_fields_assetId` ON `custom_fields` (`assetId`)")
    }

    private fun migrateTags(db: SupportSQLiteDatabase) {
        val type = object : TypeToken<List<String>>() {}.type
        val cursor = db.query("SELECT `id`, `tags` FROM assets")
        try {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val json = if (cursor.isNull(1)) "[]" else cursor.getString(1)
                val tags: List<String> = runCatching {
                    gson.fromJson<List<String>>(json, type)
                }.getOrNull() ?: emptyList()
                tags.filter { it.isNotBlank() }.forEach { tag ->
                    db.execSQL(
                        "INSERT OR IGNORE INTO asset_tags (assetId, tag) VALUES (?, ?)",
                        arrayOf(id, tag)
                    )
                }
            }
        } finally {
            cursor.close()
        }
    }

    private fun migrateRevenue(db: SupportSQLiteDatabase) {
        val type = object : TypeToken<List<RevenueRecord>>() {}.type
        val cursor = db.query("SELECT `id`, `revenueRecords` FROM assets")
        try {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val json = if (cursor.isNull(1)) "[]" else cursor.getString(1)
                val list: List<RevenueRecord> = runCatching {
                    gson.fromJson<List<RevenueRecord>>(json, type)
                }.getOrNull() ?: emptyList()
                list.forEach { r ->
                    db.execSQL(
                        "INSERT INTO revenue_records (id, assetId, amount, date, note) " +
                            "VALUES (?, ?, ?, ?, ?)",
                        arrayOf<Any?>(r.id, id, r.amount, r.date, r.note)
                    )
                }
            }
        } finally {
            cursor.close()
        }
    }

    private fun migrateCustom(db: SupportSQLiteDatabase) {
        val type = object : TypeToken<List<CustomField>>() {}.type
        val cursor = db.query("SELECT `id`, `customFields` FROM assets")
        try {
            while (cursor.moveToNext()) {
                val id = cursor.getString(0)
                val json = if (cursor.isNull(1)) "[]" else cursor.getString(1)
                val list: List<CustomField> = runCatching {
                    gson.fromJson<List<CustomField>>(json, type)
                }.getOrNull() ?: emptyList()
                list.forEach { f ->
                    db.execSQL(
                        "INSERT INTO custom_fields (assetId, key, value) VALUES (?, ?, ?)",
                        arrayOf(id, f.key, f.value)
                    )
                }
            }
        } finally {
            cursor.close()
        }
    }

    // ---- 3. 表重建 ----

    private fun rebuildAssets(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `assets_new` (" +
                "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT, " +
                "`price` REAL NOT NULL, `purchaseDate` INTEGER, `status` TEXT NOT NULL, " +
                "`costCalcRule` TEXT NOT NULL, `targetDailyMode` TEXT NOT NULL, " +
                "`targetDailyValue` REAL NOT NULL, `marketPrice` REAL NOT NULL, " +
                "`isAsset` INTEGER NOT NULL, `isPinned` INTEGER NOT NULL, `isSold` INTEGER NOT NULL, " +
                "`excludeFromTotal` INTEGER NOT NULL, `excludeFromDailyCost` INTEGER NOT NULL, " +
                "`imagePath` TEXT, `notes` TEXT, `additionalImages` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "INSERT INTO assets_new (`id`,`name`,`category`,`price`,`purchaseDate`,`status`," +
                "`costCalcRule`,`targetDailyMode`,`targetDailyValue`,`marketPrice`,`isAsset`," +
                "`isPinned`,`isSold`,`excludeFromTotal`,`excludeFromDailyCost`,`imagePath`," +
                "`notes`,`additionalImages`,`createdAt`,`updatedAt`) " +
                "SELECT `id`,`name`,`category`,`price`,`purchaseDate`,`status`," +
                "`costCalcRule`,`targetDailyMode`,`targetDailyValue`,`marketPrice`,`isAsset`," +
                "`isPinned`,`isSold`,`excludeFromTotal`,`excludeFromDailyCost`,`imagePath`," +
                "`notes`,`additionalImages`,`createdAt`,`updatedAt` FROM assets"
        )
        db.execSQL("DROP TABLE assets")
        db.execSQL("ALTER TABLE assets_new RENAME TO assets")
    }

    private fun rebuildBills(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `bills_new` (" +
                "`id` TEXT NOT NULL, `amount` REAL NOT NULL, `isExpense` INTEGER NOT NULL, " +
                "`date` INTEGER NOT NULL, `year` INTEGER NOT NULL, `month` INTEGER NOT NULL, " +
                "`day` INTEGER NOT NULL, `merchant` TEXT, `location` TEXT, " +
                "`paymentMethod` TEXT NOT NULL, `note` TEXT, `backgroundImagePath` TEXT, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "INSERT INTO bills_new (`id`,`amount`,`isExpense`,`date`,`year`,`month`,`day`," +
                "`merchant`,`location`,`paymentMethod`,`note`,`backgroundImagePath`," +
                "`createdAt`,`updatedAt`) " +
                "SELECT `id`,`amount`,`isExpense`,`date`,`year`,`month`,`day`," +
                "`merchant`,`location`,`paymentMethod`,`note`,`backgroundImagePath`," +
                "`createdAt`,`updatedAt` FROM bills"
        )
        db.execSQL("DROP TABLE bills")
        db.execSQL("ALTER TABLE bills_new RENAME TO bills")
    }
}
