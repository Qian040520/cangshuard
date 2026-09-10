package com.cangshu.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.cangshu.CangshuApp
import com.cangshu.data.config.AutoBackupConfigStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 定时本地备份：到期后在冷启动时静默导出全量 zip（含图片）。
 *
 * - API 29+：经 MediaStore 写入公共 Download/藏书备份，用户可在文件管理器直接取用
 * - API 26-28：写入应用外部私有目录 backups/（无权限要求）
 * - 自动备份最多保留最近 5 份，避免日积月累占满存储
 */
object AutoBackup {

    const val DIR_PUBLIC = "藏书备份"
    private const val FILE_PREFIX = "cangshu-auto-backup-"
    private const val KEEP_COUNT = 5

    /** 到期则执行一次备份，返回 true 表示本次实际导出了文件 */
    suspend fun maybeRun(context: Context, app: CangshuApp): Boolean = withContext(Dispatchers.IO) {
        val store = app.autoBackupConfigStore
        if (!store.isDue()) return@withContext false

        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.CHINA).format(Date())
        val name = "$FILE_PREFIX$stamp.zip"

        val dest: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            createPendingUri(context, name)
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                context.getExternalFilesDir(null)?.apply { mkdirs() } ?: context.filesDir,
                "backups"
            ).apply { mkdirs() }
            Uri.fromFile(File(dir, name))
        }
        if (dest == null) return@withContext false

        val result = DataBackup.export(context, app.assetRepository, app.billRepository, dest)
        result.fold(
            onSuccess = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    markPendingDone(context, dest)
                }
                pruneOld(context)
                store.markBackupDone()
                true
            },
            onFailure = { false }
        )
    }

    /** 用户可见的备份位置说明（设置页展示用） */
    fun describeLocation(context: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            "Download/$DIR_PUBLIC"
        } else {
            File(context.getExternalFilesDir(null) ?: context.filesDir, "backups").absolutePath
        }

    private fun createPendingUri(context: Context, name: String): Uri? = runCatching {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + DIR_PUBLIC)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
    }.getOrNull()

    private fun markPendingDone(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null
            )
        }
    }

    /** 只清理本机制创建的自动备份，保留最近 KEEP_COUNT 份 */
    private fun pruneOld(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val projection = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED)
                val ours = mutableListOf<Pair<Uri, Long>>()
                context.contentResolver.query(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    projection,
                    "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?",
                    arrayOf("$FILE_PREFIX%"),
                    "${MediaStore.MediaColumns.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val uri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                        ours.add(uri to cursor.getLong(dateCol))
                    }
                }
                ours.drop(KEEP_COUNT).forEach { (uri, _) ->
                    context.contentResolver.delete(uri, null, null)
                }
            } else {
                val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "backups")
                dir.listFiles()
                    ?.filter { it.name.startsWith(FILE_PREFIX) }
                    ?.sortedByDescending { it.lastModified() }
                    ?.drop(KEEP_COUNT)
                    ?.forEach { it.delete() }
            }
        }
    }

    /** 设置页展示：上次自动备份时间（从未备份返回 null） */
    fun lastBackupText(store: AutoBackupConfigStore): String? {
        val ms = store.lastBackupMs.value
        if (ms <= 0L) return null
        return SimpleDateFormat("yyyy年M月d日 HH:mm", Locale.CHINA).format(Date(ms))
    }
}
