package com.cangshu.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager

/**
 * MediaProjection 一次性截屏：申请授权后抓取当前屏幕一帧并释放资源。
 * 注意：截图属敏感权限，仅在用户触发快捷记账并主动授权后调用。
 */
object ScreenCapture {

    /** 获取屏幕尺寸（px）与密度 */
    fun screenMetrics(context: Context): Triple<Int, Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        return Triple(metrics.widthPixels, metrics.heightPixels, metrics.densityDpi)
    }

    /** 抓取一帧屏幕，失败返回 null */
    fun capture(projection: MediaProjection, width: Int, height: Int, densityDpi: Int): Bitmap? {
        val handler = Handler(Looper.getMainLooper())
        val imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        var virtualDisplay: VirtualDisplay? = null
        return try {
            virtualDisplay = projection.createVirtualDisplay(
                "CangshuCapture",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.surface,
                null,
                handler
            )

            // 等待并抓取最新一帧
            var image: Image? = null
            var attempts = 0
            while (image == null && attempts < 20) {
                image = imageReader.acquireLatestImage()
                if (image == null) {
                    Thread.sleep(100)
                    attempts++
                }
            }
            image?.let { img ->
                val plane = img.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowPadding = plane.rowStride - pixelStride * width
                val bitmap = Bitmap.createBitmap(
                    width + rowPadding / pixelStride,
                    height,
                    Bitmap.Config.ARGB_8888
                )
                bitmap.copyPixelsFromBuffer(buffer)
                img.close()
                val cropped = Bitmap.createBitmap(bitmap, 0, 0, width, height)
                bitmap.recycle()
                cropped
            }
        } catch (e: Exception) {
            null
        } finally {
            virtualDisplay?.release()
            imageReader.close()
        }
    }
}
