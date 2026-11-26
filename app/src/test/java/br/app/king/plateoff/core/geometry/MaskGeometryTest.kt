package br.app.king.plateoff.core.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MaskGeometryTest {
    private val eps = 1e-3f

    // Imagem 4:3 não quadrada: é onde rotação em espaço normalizado distorceria a máscara.
    private val w = 400
    private val h = 300

    private fun mask(rot: Float = 0f) = PlateMask("a", cx = 0.5f, cy = 0.5f, w = 0.25f, h = 0.1f, rotationDegrees = rot)

    @Test
    fun cornersWithoutRotation() {
        val c = MaskGeometry.corners(mask(), w, h)
        assertEquals(150f, c[0].x, eps); assertEquals(135f, c[0].y, eps)
        assertEquals(250f, c[2].x, eps); assertEquals(165f, c[2].y, eps)
    }

    @Test
    fun rotationKeepsPixelSizeOnNonSquareImage() {
        val c = MaskGeometry.corners(mask(90f), w, h)
        // Largura de 100 px vira altura de 100 px; altura de 30 px vira largura de 30 px.
        val b = MaskGeometry.bounds(mask(90f), w, h)
        assertEquals(30f, b.width, eps)
        assertEquals(100f, b.height, eps)
        assertEquals(200f, (c[0].x + c[2].x) / 2f, eps)
    }

    @Test
    fun containsRespectsRotation() {
        val m = mask(90f)
        assertTrue(MaskGeometry.contains(m, w, h, PxPoint(200f, 195f)))  // dentro após girar
        assertFalse(MaskGeometry.contains(m, w, h, PxPoint(240f, 150f))) // dentro só se não girasse
        assertTrue(MaskGeometry.contains(mask(), w, h, PxPoint(240f, 150f)))
    }

    @Test
    fun resizeToHandleIsSymmetricAndRotationAware() {
        val m = mask(90f)
        // No sistema local girado 90°, o ponto (200, 260) fica a +110 px em x local e 0 em y local.
        val r = MaskGeometry.resizeToHandle(m, w, h, PxPoint(200f, 260f))
        assertEquals(220f / w, r.w, eps)
        assertEquals(MaskGeometry.MIN_SIZE_PX / h, r.h, eps)
        assertEquals(m.cx, r.cx, eps)
    }

    @Test
    fun moveClampsCenterInsideImage() {
        val r = MaskGeometry.moveBy(mask(), w, h, dxPx = 1000f, dyPx = -1000f)
        assertEquals(1f, r.cx, eps)
        assertEquals(0f, r.cy, eps)
    }

    @Test
    fun fromPixelBoxAndExpand() {
        val m = MaskGeometry.fromPixelBox("b", PxRect(100f, 60f, 200f, 90f), w, h, MaskStyle.SOLID, MaskSource.AUTO)
        assertEquals(0.375f, m.cx, eps); assertEquals(0.25f, m.cy, eps)
        assertEquals(0.25f, m.w, eps); assertEquals(0.1f, m.h, eps)
        val e = MaskGeometry.expand(m, 0.12f)
        assertEquals(0.28f, e.w, eps); assertEquals(0.112f, e.h, eps)
        assertEquals(m.cx, e.cx, eps)
    }

    @Test
    fun sameMaskScalesToAnyResolution() {
        val small = MaskGeometry.bounds(mask(30f), 400, 300)
        val big = MaskGeometry.bounds(mask(30f), 4000, 3000)
        assertEquals(small.left * 10f, big.left, 0.05f)
        assertEquals(small.bottom * 10f, big.bottom, 0.05f)
    }
}
