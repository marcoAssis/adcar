package br.app.king.plateoff.core.detection

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import br.app.king.plateoff.core.geometry.PxRect
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.max

/**
 * Detector falso que "enxerga" retângulos vermelhos só quando eles têm pelo menos [MIN_PX] na entrada do modelo
 * — imita o limite real de placas pequenas. Prova que os blocos acham o que a passada inteira perde e que as
 * coordenadas voltam certas para a foto.
 */
@RunWith(AndroidJUnit4::class)
class TiledPlateDetectorTest {

    private class RedBoxDetector(override val inputSize: Int = 640) : PlateDetector {
        var calls = 0
        override suspend fun detect(image: Bitmap): DetectionResult {
            calls++
            val w = image.width; val h = image.height
            val px = IntArray(w * h).also { image.getPixels(it, 0, w, 0, 0, w, h) }
            var l = w; var t = h; var r = -1; var b = -1
            for (y in 0 until h) for (x in 0 until w) if (px[y * w + x] == Color.RED) {
                if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
            }
            if (r < 0) return DetectionResult.Success(emptyList())
            val scale = inputSize.toFloat() / max(w, h)
            val box = PxRect(l.toFloat(), t.toFloat(), r + 1f, b + 1f)
            return if (box.width * scale >= MIN_PX) DetectionResult.Success(listOf(PlateDetection(box, 0.9f)))
            else DetectionResult.Success(emptyList())
        }
    }

    private fun photoWithPlate(plate: PxRect): Bitmap = Bitmap.createBitmap(2048, 1536, Bitmap.Config.ARGB_8888).apply {
        eraseColor(Color.GRAY)
        Canvas(this).drawRect(plate.left, plate.top, plate.right, plate.bottom, Paint().apply { color = Color.RED })
    }

    @Test fun smallPlateFoundOnlyWithTiles() = runBlocking {
        // 30 px de largura numa foto de 2048: ~9 px na passada inteira (perde), ~16 px num bloco (acha).
        val plate = PxRect(1500f, 1200f, 1530f, 1210f)
        val image = photoWithPlate(plate)
        val plain = RedBoxDetector().detect(image) as DetectionResult.Success
        assertTrue("passada inteira não devia achar", plain.plates.isEmpty())

        val inner = RedBoxDetector()
        val tiled = TiledPlateDetector(inner, 0.45f).detect(image) as DetectionResult.Success
        assertEquals(5, inner.calls) // inteira + 2×2
        assertEquals(1, tiled.plates.size)
        val box = tiled.plates[0].box
        assertTrue("caixa fora do lugar: $box", abs(box.left - plate.left) < 1 && abs(box.top - plate.top) < 1 && abs(box.right - plate.right) < 1)
    }

    @Test fun plateInOverlapIsNotDuplicated() = runBlocking {
        // Placa grande no centro: aparece na passada inteira e em vários blocos; deve virar uma só.
        val plate = PxRect(980f, 740f, 1080f, 770f)
        val tiled = TiledPlateDetector(RedBoxDetector(), 0.45f).detect(photoWithPlate(plate)) as DetectionResult.Success
        assertEquals(1, tiled.plates.size)
    }

    /** Custo real com o modelo de teste: foto de 2048 px, passada inteira × com blocos (log AdCarPerf). */
    @Test fun realModelTimings() = runBlocking {
        val ctx = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().context
        val model = LiteRtPlateDetector(LiteRtPlateDetector.mapAsset(ctx, "golden/model.tflite"), DetectorConfig())
        val name = ctx.assets.list("golden")!!.first { it.endsWith(".jpg") }
        val src = ctx.assets.open("golden/$name").use { android.graphics.BitmapFactory.decodeStream(it) }
        val image = Bitmap.createScaledBitmap(src, 2048, 2048 * src.height / src.width, true)
        val tiled = TiledPlateDetector(model, 0.45f)
        model.detect(image); tiled.detect(image) // aquece
        var t = android.os.SystemClock.elapsedRealtime()
        model.detect(image)
        val plainMs = android.os.SystemClock.elapsedRealtime() - t
        t = android.os.SystemClock.elapsedRealtime()
        val r = tiled.detect(image)
        val tiledMs = android.os.SystemClock.elapsedRealtime() - t
        android.util.Log.i("AdCarPerf", "detecção 2048px: inteira=${plainMs}ms blocos=${tiledMs}ms")
        assertTrue(r is DetectionResult.Success)
        model.close()
    }

    companion object { const val MIN_PX = 12f }
}
