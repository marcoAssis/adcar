package br.app.king.plateoff.core.detection

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.king.plateoff.core.geometry.PxRect
import br.app.king.plateoff.core.image.ImageLoader
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Confere o detector Kotlin contra caixas geradas em Python (ml/scripts/make_android_golden.py) com o mesmo .tflite.
 * Falha aqui = letterbox, ordem de canais, faixa de valores ou NMS divergindo do treino.
 * Usa um modelo de TESTE (overfit em 16 imagens), empacotado só no APK de teste.
 */
@RunWith(AndroidJUnit4::class)
class GoldenDetectorTest {

    private val testContext = InstrumentationRegistry.getInstrumentation().context
    private val appContext = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var golden: JSONObject
    private lateinit var detector: LiteRtPlateDetector

    @Before
    fun setUp() {
        golden = JSONObject(testContext.assets.open("golden/expected.json").bufferedReader().use { it.readText() })
        val config = DetectorConfig(
            confThreshold = golden.getDouble("conf").toFloat(),
            nmsIou = golden.getDouble("nms").toFloat(),
        )
        detector = LiteRtPlateDetector(LiteRtPlateDetector.mapAsset(testContext, "golden/model.tflite"), config)
        assertEquals(golden.getInt("input_size"), detector.inputSize)
    }

    @After
    fun tearDown() = detector.close()

    @Test
    fun matchesPythonReference() = runBlocking {
        val cases = golden.getJSONArray("cases")
        val report = StringBuilder()
        var failures = 0
        for (c in 0 until cases.length()) {
            val case = cases.getJSONObject(c)
            val name = case.getString("image")
            val file = File(appContext.cacheDir, "golden-$name")
            testContext.assets.open("golden/$name").use { input -> file.outputStream().use { input.copyTo(it) } }
            val image = ImageLoader.load(file, maxSide = 4096).bitmap
            assertEquals("$name largura", case.getInt("width"), image.width)
            assertEquals("$name altura", case.getInt("height"), image.height)

            val result = detector.detect(image)
            if (result !is DetectionResult.Success) fail("$name: $result")
            val got = (result as DetectionResult.Success).plates

            val expected = case.getJSONArray("detections").let { arr ->
                (0 until arr.length()).map { i ->
                    val d = arr.getJSONObject(i)
                    val b = d.getJSONArray("box")
                    PxRect(b.getDouble(0).toFloat(), b.getDouble(1).toFloat(), b.getDouble(2).toFloat(), b.getDouble(3).toFloat()) to
                        d.getDouble("score").toFloat()
                }
            }
            val ok = got.size == expected.size && expected.all { (box, score) ->
                got.any { DetectionPostprocess.iou(it.box, box) >= MIN_IOU && kotlin.math.abs(it.confidence - score) <= MAX_SCORE_DIFF }
            }
            val bestIous = expected.map { (box, _) -> got.maxOfOrNull { DetectionPostprocess.iou(it.box, box) } ?: 0f }
            report.append("$name: esperado ${expected.size}, obtido ${got.size}, melhor IoU ${bestIous.map { "%.3f".format(it) }}\n")
            got.forEach { d ->
                report.append("    obtido ${"%.3f".format(d.confidence)} [%.1f, %.1f, %.1f, %.1f]\n".format(d.box.left, d.box.top, d.box.right, d.box.bottom))
            }
            if (!ok) failures++
            file.delete()
            image.recycle()
        }
        println(report)
        assertTrue("divergências:\n$report", failures == 0)
    }

    private companion object {
        // Folga para diferenças de decodificação JPEG e de interpolação bilinear entre OpenCV e Android.
        const val MIN_IOU = 0.85f
        const val MAX_SCORE_DIFF = 0.08f
    }
}
