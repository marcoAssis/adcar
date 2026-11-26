package br.app.king.plateoff.core.image

import org.junit.Assert.assertTrue
import org.junit.Test

class NoteLayoutTest {
    private fun inside(r: FloatArray, w: Float, h: Float) = r[0] >= 0f && r[1] >= 0f && r[2] <= w && r[3] <= h

    @Test
    fun labelStaysInsideImageAndOffThePoint() {
        val w = 1000f; val h = 750f; val lw = 300f; val lh = 60f
        for ((x, y) in listOf(0.5f to 0.5f, 0.98f to 0.02f, 0.02f to 0.98f, 0.99f to 0.99f, 0f to 0f)) {
            val r = NoteLayout.label(x * w, y * h, lw, lh, w, h, gap = 20f, margin = 12f)
            assertTrue("($x,$y) fora: ${r.toList()}", inside(r, w, h))
            val px = x * w; val py = y * h
            val coversPoint = px > r[0] && px < r[2] && py > r[1] && py < r[3]
            assertTrue("($x,$y) etiqueta cobre o ponto", !coversPoint)
        }
    }

    @Test
    fun prefersUpperRightWhenThereIsRoom() {
        val r = NoteLayout.label(200f, 400f, 300f, 60f, 1000f, 750f, gap = 20f, margin = 12f)
        assertTrue(r[0] > 200f && r[3] < 400f)
    }
}
