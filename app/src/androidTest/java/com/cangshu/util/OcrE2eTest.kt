package com.cangshu.util

import android.graphics.BitmapFactory
import android.graphics.Rect
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.coroutines.resume

/**
 * OCR 端到端诊断：用仿真支付截图跑完整识别链路，
 * logcat 打印 ML Kit 原始行文本 + OcrHelper 解析结果（tag: OcrE2e）
 */
@RunWith(AndroidJUnit4::class)
class OcrE2eTest {

    private suspend fun <T> Task<T>.awaitTest(): T? = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener { cont.resume(null) }
    }

    @Test
    fun recognizeRealScreenshots() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = ctx.getExternalFilesDir(null)!!
        listOf("wechat_pay.png", "alipay_pay.png").forEach { name ->
            val bmp = BitmapFactory.decodeFile("${dir.absolutePath}/$name")
            checkNotNull(bmp) { "decode failed: $name" }

            val recognizer = TextRecognition.getClient(
                ChineseTextRecognizerOptions.Builder().build()
            )
            val vision: Text? = try {
                recognizer.process(InputImage.fromBitmap(bmp, 0)).awaitTest()
            } finally {
                recognizer.close()
            }
            Log.d("OcrE2e", "===== $name raw lines =====")
            vision?.textBlocks.orEmpty().flatMap { it.lines }.forEach {
                val b = it.boundingBox
                Log.d(
                    "OcrE2e",
                    "LINE: [${it.text}] box=${b?.let { "L${it.left} T${it.top} R${it.right} B${it.bottom} h${it.height()}" } ?: "null"}"
                )
            }

            val r = OcrHelper.recognize(bmp)
            Log.d(
                "OcrE2e",
                "RESULT $name: amount=${r.amount} merchant=${r.merchant} " +
                    "pay=${r.paymentMethod} date=${r.dateMs} loc=${r.location}"
            )
        }
    }

    @Test
    fun pairedRightAlipayLayout() {
        // logcat 实测坐标：支付宝左右两列布局，标签 block 在前值 block 在后
        val lines = listOf(
            OcrHelper.OcrLine("14:30", Rect(66, 55, 173, 86)),
            OcrHelper.OcrLine("账单详惰", Rect(102, 383, 321, 435)),
            OcrHelper.OcrLine("|付款时间", Rect(102, 759, 254, 801)),
            OcrHelper.OcrLine("付款方式", Rect(102, 932, 258, 970)),
            OcrHelper.OcrLine("商品说明", Rect(102, 1098, 254, 1141)),
            OcrHelper.OcrLine("|商家订单号", Rect(102, 1267, 296, 1311)),
            OcrHelper.OcrLine("收歉方", Rect(104, 1442, 216, 1480)),
            OcrHelper.OcrLine("-25.00", Rect(388, 522, 690, 598)),
            OcrHelper.OcrLine("2026-09-08 14:30", Rect(615, 765, 978, 796)),
            OcrHelper.OcrLine("余額额宝", Rect(862, 927, 975, 969)),
            OcrHelper.OcrLine("全家使利店消费", Rect(702, 1101, 977, 1140)),
            OcrHelper.OcrLine("2026090822001423456789", Rect(403, 1275, 976, 1306)),
            OcrHelper.OcrLine("华润万家超市(科兴店)", Rect(542, 1532, 953, 1570)),
        )
        val r = OcrHelper.parseLines(lines)
        Log.d("OcrE2e", "SIM RESULT: amount=${r.amount} merchant=${r.merchant}")
        assertEquals("华润万家超市(科兴店)", r.merchant)
    }
}
