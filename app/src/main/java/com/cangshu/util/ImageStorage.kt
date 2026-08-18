package com.cangshu.util

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * 图片存储：拷贝到 App 私有目录，返回文件路径（避免 SQLite BLOB 膨胀）
 */
object ImageStorage {

    private const val DIR = "images"

    fun saveImage(context: Context, uri: Uri, prefix: String = "img"): String? {
        return try {
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val dest = File(dir, "$prefix-${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun saveImage(context: Context, bytes: ByteArray, prefix: String = "img"): String? {
        return try {
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val dest = File(dir, "$prefix-${System.currentTimeMillis()}.jpg")
            dest.writeBytes(bytes)
            dest.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun deleteImage(path: String?) {
        if (path == null) return
        try {
            File(path).delete()
        } catch (_: Exception) {
        }
    }
}
