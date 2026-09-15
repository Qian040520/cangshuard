package com.cangshu.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/**
 * 图片存储：按需采样压缩后写入 App 私有目录，返回文件路径（避免 SQLite BLOB 膨胀）
 *
 * 说明：旧实现直接把原图字节流写成 .jpg，PNG 截图体积原地不动，
 * 4K 照片单张可达 10MB+，既撑爆存储也拖慢列表加载。
 * 现在统一降采样到长边 1600px 并以 JPEG q82 落盘。
 */
object ImageStorage {

    private const val DIR = "images"
    private const val MAX_EDGE = 1600
    private const val QUALITY = 82

    // 全局背景：独立目录避开 images/ 的孤儿清理；壁纸长边放宽到 2160 保证全屏清晰
    private const val WALLPAPER_DIR = "background"
    private const val WALLPAPER_MAX_EDGE = 2160
    private const val WALLPAPER_QUALITY = 85

    fun saveImage(context: Context, uri: Uri, prefix: String = "img"): String? {
        return try {
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val dest = File(dir, "$prefix-${System.currentTimeMillis()}.jpg")
            val bitmap = decodeSampled(context, uri) ?: return null
            if (!writeJpeg(bitmap, dest)) return null
            dest.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun saveImage(context: Context, bytes: ByteArray, prefix: String = "img"): String? {
        return try {
            val dir = File(context.filesDir, DIR).apply { mkdirs() }
            val dest = File(dir, "$prefix-${System.currentTimeMillis()}.jpg")
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val scaled = scaleDown(decoded)
            if (!writeJpeg(scaled, dest)) return null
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

    /**
     * 仅删除未被数据库引用的孤儿图片，返回删除数量。
     * 注意：调用方必须先收集 AssetEntity.imagePath / additionalImages /
     * BillEntity.backgroundImagePath 的全部引用路径传入，避免误删用户图片。
     */
    fun deleteOrphans(context: Context, referencedPaths: Set<String>): Int {
        return try {
            val dir = File(context.filesDir, DIR)
            if (!dir.exists()) return 0
            var removed = 0
            dir.listFiles()?.forEach { f ->
                if (f.isFile && f.absolutePath !in referencedPaths && f.delete()) removed++
            }
            removed
        } catch (e: Exception) {
            0
        }
    }

    // ---- 全局背景 ----

    /**
     * 保存全局背景：固定文件名覆盖写（换背景不留旧文件，无孤儿问题）。
     * 采样解码防止 4K 原图直接进内存。
     */
    fun saveWallpaper(context: Context, uri: Uri): String? {
        return try {
            val dir = File(context.filesDir, WALLPAPER_DIR).apply { mkdirs() }
            val dest = File(dir, "wallpaper.jpg")
            val bitmap = decodeSampled(context, uri, WALLPAPER_MAX_EDGE) ?: return null
            if (!writeJpeg(bitmap, dest, WALLPAPER_QUALITY)) return null
            dest.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun deleteWallpaper(context: Context) {
        try {
            File(context.filesDir, "$WALLPAPER_DIR/wallpaper.jpg").delete()
        } catch (_: Exception) {
        }
    }

    // ---- 内部：采样解码 + 缩放 + 落盘 ----

    /** 先读边界算 inSampleSize，再解码，避免大图直接进内存导致 OOM */
    private fun decodeSampled(context: Context, uri: Uri, maxEdge: Int = MAX_EDGE): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // inJustDecodeBounds 模式下 decodeStream 返回 null（只填充 outWidth/outHeight），
        // 不能用 `?: return null` 判空，否则 bounds 阶段就提前返回、图片永远保存失败。
        val boundsStream = context.contentResolver.openInputStream(uri) ?: return null
        boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null

        var sample = 1
        while (w / sample > maxEdge || h / sample > maxEdge) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        return scaleDown(decoded, maxEdge)
    }

    /** 采样后若仍超过长边上限，再做一次精确缩放 */
    private fun scaleDown(src: Bitmap, maxEdge: Int = MAX_EDGE): Bitmap {
        val longest = maxOf(src.width, src.height)
        if (longest <= maxEdge) return src
        val scale = maxEdge.toFloat() / longest
        val scaled = Bitmap.createScaledBitmap(
            src,
            (src.width * scale).coerceAtLeast(1f).toInt(),
            (src.height * scale).coerceAtLeast(1f).toInt(),
            true
        )
        if (scaled !== src) src.recycle()
        return scaled
    }

    private fun writeJpeg(bitmap: Bitmap, dest: File, quality: Int = QUALITY): Boolean {
        val ok = dest.outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        bitmap.recycle()
        return ok && dest.length() > 0
    }
}
