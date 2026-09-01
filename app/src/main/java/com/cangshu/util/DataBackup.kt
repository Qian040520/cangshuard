package com.cangshu.util

import android.content.Context
import android.net.Uri
import com.cangshu.data.repository.AssetRepository
import com.cangshu.data.repository.BillRepository
import com.cangshu.domain.Asset
import com.cangshu.domain.Bill
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 数据备份：assets + bills 两张表连同引用的图片打包成 zip，
 * 经系统文件选择器（SAF）导出 / 导入。
 *
 * zip 结构：
 *   data.json      —— 全量记录（Gson 序列化，含版本号与导出时间）
 *   images/<name>  —— 数据库引用的全部图片文件
 *
 * 导入策略：合并 —— 按 id upsert，同 id 覆盖，不删除现有数据。
 */
object DataBackup {

    private const val DATA_FILE = "data.json"
    private const val IMAGE_PREFIX = "images/"
    internal const val BACKUP_VERSION = 1

    /** 导出全量数据与图片，返回导出条数（藏书 + 心愿 + 账单） */
    suspend fun export(
        context: Context,
        assetRepository: AssetRepository,
        billRepository: BillRepository,
        dest: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            // 藏书与心愿共用 assets 表，两边都要导出
            val assets = assetRepository.getAllOnce(true) + assetRepository.getAllOnce(false)
            val bills = billRepository.getAllOnce()
            val json = Gson().toJson(
                BackupPayload(BACKUP_VERSION, System.currentTimeMillis(), assets, bills)
            )

            // 收集数据库引用的图片文件（去重）
            val imagePaths = LinkedHashSet<String>()
            assets.forEach { a ->
                a.imagePath?.let(imagePaths::add)
                imagePaths.addAll(a.additionalImages)
            }
            bills.forEach { b -> b.backgroundImagePath?.let(imagePaths::add) }

            context.contentResolver.openOutputStream(dest, "wt")?.use { raw ->
                ZipOutputStream(raw.buffered()).use { zip ->
                    zip.putNextEntry(ZipEntry(DATA_FILE))
                    zip.write(json.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                    imagePaths.forEach { path ->
                        val f = File(path)
                        if (f.isFile) {
                            zip.putNextEntry(ZipEntry(IMAGE_PREFIX + f.name))
                            f.inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            } ?: error("无法写入目标位置")

            assets.size + bills.size
        }
    }

    /** 导入备份：图片落盘回私有目录，记录合并进库（同 id 覆盖），返回导入条数 */
    suspend fun import(
        context: Context,
        assetRepository: AssetRepository,
        billRepository: BillRepository,
        src: Uri
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var json: String? = null
            val imageDir = File(context.filesDir, "images").apply { mkdirs() }

            context.contentResolver.openInputStream(src)?.use { raw ->
                ZipInputStream(raw.buffered()).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        when {
                            entry.name == DATA_FILE ->
                                json = zip.readBytes().toString(Charsets.UTF_8)
                            entry.name.startsWith(IMAGE_PREFIX) && !entry.isDirectory -> {
                                val name = entry.name.substringAfterLast('/')
                                if (name.isNotBlank()) {
                                    File(imageDir, name).outputStream().use { zip.copyTo(it) }
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: error("无法读取所选文件")

            val text = json ?: error("文件中没有 data.json，不是有效的藏书备份")
            val payload = Gson().fromJson(text, BackupPayload::class.java)
                ?: error("备份文件格式无法解析")
            require(payload.version <= BACKUP_VERSION) {
                "备份版本（${payload.version}）高于当前 App，请先升级"
            }

            payload.assets.forEach { assetRepository.upsert(it) }
            payload.bills.forEach { billRepository.upsert(it) }
            payload.assets.size + payload.bills.size
        }
    }
}

/** 备份数据载荷（顶层 internal，便于 R8 混淆时保留字段名） */
internal data class BackupPayload(
    val version: Int = DataBackup.BACKUP_VERSION,
    val exportedAt: Long = 0L,
    val assets: List<Asset> = emptyList(),
    val bills: List<Bill> = emptyList()
)
