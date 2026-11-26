package br.app.king.plateoff.core.detection

import br.app.king.plateoff.core.geometry.Letterbox
import br.app.king.plateoff.core.geometry.PxRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionPostprocessTest {
    private val identity = Letterbox.compute(640, 640, 640)

    private fun row(cx: Float, cy: Float, w: Float, h: Float, s: Float) = floatArrayOf(cx, cy, w, h, s)

    @Test
    fun filtersByScore() {
        val out = row(100f, 100f, 40f, 20f, 0.9f) + row(300f, 300f, 40f, 20f, 0.2f)
        val r = DetectionPostprocess.decode(out, identity, confThreshold = 0.35f, nmsIou = 0.45f)
        assertEquals(1, r.size)
        assertEquals(PxRect(80f, 90f, 120f, 110f), r[0].box)
        assertEquals(0.9f, r[0].confidence, 1e-6f)
    }

    @Test
    fun nmsKeepsHighestOfOverlappingAndSeparatePlates() {
        val out = row(100f, 100f, 40f, 20f, 0.8f) +
            row(102f, 101f, 40f, 20f, 0.95f) +   // sobrepõe a primeira
            row(400f, 300f, 60f, 30f, 0.5f)      // outra placa
        val r = DetectionPostprocess.decode(out, identity, 0.35f, 0.45f)
        assertEquals(2, r.size)
        assertEquals(0.95f, r[0].confidence, 1e-6f)
        assertEquals(0.5f, r[1].confidence, 1e-6f)
    }

    @Test
    fun undoesLetterboxIntoSourcePixels() {
        val lb = Letterbox.compute(4000, 3000, 640) // escala 0,16, padY 80
        val out = row(240f, 200f, 160f, 80f, 0.9f)  // tensor: (160,160)-(320,240)
        val r = DetectionPostprocess.decode(out, lb, 0.35f, 0.45f).single().box
        assertEquals(1000f, r.left, 0.05f)
        assertEquals(500f, r.top, 0.05f)
        assertEquals(2000f, r.right, 0.05f)
        assertEquals(1000f, r.bottom, 0.05f)
    }

    @Test
    fun dropsBoxesEntirelyInPadding() {
        val lb = Letterbox.compute(4000, 3000, 640)
        val out = row(320f, 20f, 40f, 20f, 0.9f) // y 10..30, dentro da faixa de pad (0..80)
        assertTrue(DetectionPostprocess.decode(out, lb, 0.35f, 0.45f).isEmpty())
    }

    @Test
    fun ignoresNonFiniteScores() {
        val out = row(100f, 100f, 40f, 20f, Float.NaN)
        assertTrue(DetectionPostprocess.decode(out, identity, 0.1f, 0.45f).isEmpty())
    }

    @Test
    fun iouBasics() {
        val a = PxRect(0f, 0f, 10f, 10f)
        assertEquals(1f, DetectionPostprocess.iou(a, a), 1e-6f)
        assertEquals(0f, DetectionPostprocess.iou(a, PxRect(20f, 20f, 30f, 30f)), 1e-6f)
        assertEquals(25f / 175f, DetectionPostprocess.iou(a, PxRect(5f, 5f, 15f, 15f)), 1e-6f)
    }

    @Test
    fun configParsesExportJson() {
        val c = DetectorConfig.parse("""{"sha256":"abc","recommended":{"conf":0.3,"nms_iou":0.5,"mask_expansion":0.12}}""")
        assertEquals(0.3f, c.confThreshold, 1e-6f)
        assertEquals(0.5f, c.nmsIou, 1e-6f)
        assertEquals("abc", c.sha256)
        assertEquals(DetectorConfig(), DetectorConfig.parse(null))
        assertEquals(DetectorConfig(), DetectorConfig.parse("{quebrado"))
    }
}
