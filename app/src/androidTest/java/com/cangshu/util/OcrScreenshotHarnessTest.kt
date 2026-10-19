package com.cangshu.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 真实付款截图识别跑批（设备端 ML Kit 全链路）。
 *
 * 用法：把截图放进 App 外部私有目录的 `ocr_in/`，同目录放一份 `ocr_expect.txt` 清单：
 *   文件名|金额|商户|支付方式|时间|位置
 * 字段留空表示「应为 null」，写 `*` 表示「不校验」，时间写 `yyyy-MM-dd HH:mm`。
 * 清单缺省时只跑识别打日志，用于新截图摸底。
 *
 * logcat tag: OcrHarness —— 每张图先打 ML Kit 原始行 + 坐标框，再打提取结果，
 * 便于区分「识别没读到字」和「读到了但提取规则没命中」。
 */
@RunWith(AndroidJUnit4::class)
class OcrScreenshotHarnessTest {

    private val ctx: Context = ApplicationProvider.getApplicationContext()

    /**
     * 待跑图片目录：优先外部私有目录（adb push 方便），其次内部 files/ocr_in
     * （Android 11+ 上 shell 建的 Android/data 子目录 App 侧可能读不到，故留内部这条路）。
     */
    private fun inputDir(): File? = listOf(
        File(ctx.getExternalFilesDir(null), "ocr_in"),
        File(ctx.filesDir, "ocr_in")
    ).firstOrNull { dir -> dir.isDirectory && dir.listFiles()?.any { it.isFile } == true }

    @Test
    fun runAllScreenshotsInFolder() = runBlocking {
        val root = inputDir()
        assertTrue("两个 ocr_in 目录都不存在或为空（内部 files/ocr_in 可用 run-as 推图）", root != null)
        val dir = root!!
        val images = dir.listFiles()?.filter {
            it.isFile && it.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp")
        }?.sortedBy { it.name }.orEmpty()
        assertTrue("目录里没有图片：$dir", images.isNotEmpty())

        val expectations = loadExpectations(dir)
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
        val mismatches = mutableListOf<String>()

        images.forEach { img ->
            val bmp: Bitmap = checkNotNull(OcrHelper.decode(ctx, Uri.fromFile(img))) {
                "解码失败：${img.name}"
            }
            dumpRawLines(img.name, bmp)

            val t0 = System.currentTimeMillis()
            // 与生产同一条路径：快档 + 认不出金额时的全分辨率补跑
            val r = OcrHelper.recognizeFromUri(ctx, Uri.fromFile(img))
            val cost = System.currentTimeMillis() - t0
            val date = r.dateMs?.let { df.format(Date(it)) }

            Log.d(
                "OcrHarness",
                "RESULT ${img.name} 耗时${cost}ms amount=${r.amount} merchant=${r.merchant} " +
                    "pay=${r.paymentMethod} date=$date loc=${r.location}"
            )

            // 单独把「全分辨率那一档」也打一遍：两档策略只在快档失败时才补跑，
            // 但排查识别差异要看的是每一档各自读到什么
            runCatching {
                val full = OcrHelper.decode(ctx, Uri.fromFile(img), 3200)
                if (full != null) {
                    val rf = OcrHelper.recognize(full)
                    Log.d(
                        "OcrHarness",
                        "RESULT-FULL ${img.name} ${full.width}x${full.height} amount=${rf.amount} " +
                            "merchant=${rf.merchant} pay=${rf.paymentMethod}"
                    )
                }
            }

            val exp = expectations[img.name] ?: return@forEach
            expectField(mismatches, img.name, "金额", exp.amount, r.amount?.toString())
            expectField(mismatches, img.name, "商户", exp.merchant, r.merchant)
            expectField(mismatches, img.name, "支付方式", exp.payment, r.paymentMethod)
            expectField(mismatches, img.name, "时间", exp.date, date)
            expectField(mismatches, img.name, "位置", exp.location, r.location)
        }

        if (mismatches.isNotEmpty()) {
            fail("真实截图识别不符预期（${mismatches.size} 项）：\n" + mismatches.joinToString("\n"))
        }
    }

    /** 只读原始识别行，用来判断是「OCR 没读到」还是「提取规则没命中」 */
    private suspend fun dumpRawLines(name: String, bmp: Bitmap) {
        val client = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        try {
            val vision = Tasks.await(client.process(InputImage.fromBitmap(bmp, 0)))
            Log.d("OcrHarness", "===== $name ${bmp.width}x${bmp.height} raw lines =====")
            vision.textBlocks.flatMap { it.lines }.forEach { line ->
                val b = line.boundingBox
                val box = if (b == null) "noBox" else "L${b.left} T${b.top} R${b.right} B${b.bottom}"
                Log.d("OcrHarness", "LINE [${line.text}] $box")
            }
        } catch (e: Throwable) {
            Log.w("OcrHarness", "raw dump 失败 $name: ${e.message}")
        } finally {
            client.close()
        }
    }

    /** 清单里空值 = 期望 null，`*` = 不校验 */
    private fun expectField(
        sink: MutableList<String>,
        file: String,
        field: String,
        expected: String,
        actual: String?,
    ) {
        if (expected == "*") return
        val want = expected.ifBlank { "null" }
        val got = actual ?: "null"
        if (want != got) sink += "[$file] $field 期望 $want，实际 $got"
    }

    private fun loadExpectations(dir: File): Map<String, Expectation> {
        val manifest = File(dir, "ocr_expect.txt")
        if (!manifest.isFile) return emptyMap()
        return manifest.readLines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { line ->
                val c = line.split("|") + List(5) { "" }
                Expectation(c[0], c[1], c[2], c[3], c[4], c[5])
            }
            .associateBy { it.file }
    }

    private data class Expectation(
        val file: String,
        val amount: String,
        val merchant: String,
        val payment: String,
        val date: String,
        val location: String,
    )
}
