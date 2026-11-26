package br.app.king.plateoff.core.geometry

import org.junit.Assert.assertEquals
import org.junit.Test

class LetterboxTest {
    @Test
    fun landscapeImagePadsVertically() {
        val lb = Letterbox.compute(4000, 3000, 640)
        assertEquals(0.16f, lb.scale, 1e-4f)
        assertEquals(640, lb.scaledWidth)
        assertEquals(480, lb.scaledHeight)
        assertEquals(0, lb.padX)
        assertEquals(80, lb.padY)
    }

    @Test
    fun oddPaddingFloorsLikeTraining() {
        // 1024×683 em 320: escala 0,3125 → 320×213,4 → 213; pad (320−213)/2 = 53,5 → 53 (int() no Python).
        val lb = Letterbox.compute(1024, 683, 320)
        assertEquals(213, lb.scaledHeight)
        assertEquals(53, lb.padY)
    }

    @Test
    fun halfRoundsUpLikeTraining() {
        // 5 × 0,5 = 2,5 → 3 (int(x + 0,5) no Python; round() bancário daria 2).
        val lb = Letterbox.compute(10, 5, 5)
        assertEquals(3, lb.scaledHeight)
        assertEquals(1, lb.padY)
    }

    @Test
    fun roundTripToSource() {
        val lb = Letterbox.compute(4000, 3000, 640)
        val r = lb.toSource(PxRect(160f, 160f, 320f, 240f))
        assertEquals(1000f, r.left, 0.01f)
        assertEquals(500f, r.top, 0.01f)
        assertEquals(2000f, r.right, 0.01f)
        assertEquals(1000f, r.bottom, 0.01f)
    }

    @Test
    fun clampsBoxesInPadding() {
        val lb = Letterbox.compute(3000, 4000, 640)
        val r = lb.toSource(PxRect(0f, 0f, 700f, 700f))
        assertEquals(0f, r.left, 0.01f)
        assertEquals(3000f, r.right, 0.01f)
        assertEquals(4000f, r.bottom, 0.01f)
    }
}
