package br.app.king.plateoff.core.detection

import br.app.king.plateoff.core.geometry.Letterbox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Valores esperados gerados com cv2.resize(INTER_LINEAR) (OpenCV usa ponto fixo: tolerância de ±1). */
class LetterboxResamplerTest {

    private val srcRgb = intArrayOf(
        139, 74, 229, 241, 169, 65, 6, 160, 149, 106, 38, 175, 188, 205, 175, 229, 98, 249, 10, 148, 95, 86, 147, 198,
        66, 39, 106, 213, 171, 45, 167, 57, 69, 81, 55, 14, 153, 178, 215, 76, 52, 39, 250, 72, 215, 50, 161, 223, 112,
        172, 161, 233, 38, 17, 89, 1, 221, 6, 242, 127, 143, 6, 60, 210, 94, 25, 166, 33, 249, 189, 12, 204, 33, 57, 124,
        30, 199, 149, 202, 119, 72, 220, 3, 209, 122, 136, 147, 77, 133, 82, 115, 87, 162, 230, 70, 71, 240, 62, 47, 184,
        31, 34, 63, 65, 146,
    )
    private val src = IntArray(7 * 5) { i ->
        (0xFF shl 24) or (srcRgb[i * 3] shl 16) or (srcRgb[i * 3 + 1] shl 8) or srcRgb[i * 3 + 2]
    }

    private fun rgb(pixels: IntArray) = pixels.flatMap { listOf((it shr 16) and 0xFF, (it shr 8) and 0xFF, it and 0xFF) }

    private fun assertClose(expected: List<Int>, got: List<Int>) {
        assertEquals(expected.size, got.size)
        val worst = expected.indices.maxOf { abs(expected[it] - got[it]) }
        assertTrue("diferença máxima $worst", worst <= 1)
    }

    @Test
    fun downscaleMatchesOpenCv() {
        val expected = listOf(106, 91, 132, 152, 52, 96, 134, 130, 166, 159, 74, 156, 82, 60, 111, 192, 71, 106)
        assertClose(expected, rgb(LetterboxResampler.resize(src, 7, 5, 3, 2)))
    }

    @Test
    fun upscaleMatchesOpenCvFirstRowsAndEdges() {
        // Primeira linha (11 pixels) de cv2.resize para 11×8.
        val firstRow = listOf(
            139, 74, 229, 185, 117, 154, 219, 168, 73, 70, 162, 126, 42, 115, 158, 106, 38, 175, 158, 144, 175, 199,
            176, 195, 225, 108, 242, 110, 125, 165, 10, 148, 95,
        )
        val got = rgb(LetterboxResampler.resize(src, 7, 5, 11, 8))
        assertClose(firstRow, got.take(33))
        // Último pixel da imagem ampliada = último pixel da origem (borda replicada).
        assertEquals(listOf(65, 146).let { listOf(63) + it }, got.takeLast(3))
    }

    @Test
    fun fillPlacesImageAndPads() {
        val lb = Letterbox.compute(7, 5, 6)  // escala 6/7 → 6×4, padY 1
        val out = FloatArray(6 * 6 * 3)
        LetterboxResampler.fill(src, 7, 5, lb, out)
        assertEquals(114f, out[0], 0f)                      // linha 0 = pad
        assertEquals(114f, out[(5 * 6) * 3], 0f)            // linha 5 = pad
        assertTrue(out[(1 * 6) * 3] != 114f || out[(1 * 6) * 3 + 1] != 114f) // linha 1 = imagem
    }
}
