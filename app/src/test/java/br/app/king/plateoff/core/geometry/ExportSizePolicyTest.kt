package br.app.king.plateoff.core.geometry

import br.app.king.plateoff.core.settings.ExportSize
import br.app.king.plateoff.core.settings.ExportSizePolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportSizePolicyTest {
    private val heap512 = 512L * 1024 * 1024

    @Test
    fun neverUpscales() {
        assertEquals(1600, ExportSizePolicy.maxSide(ExportSize.STANDARD, 1600, heap512))
        assertEquals(1600, ExportSizePolicy.maxSide(ExportSize.COMPACT, 1600, heap512))
    }

    @Test
    fun presetsCapLargePhotos() {
        assertEquals(2048, ExportSizePolicy.maxSide(ExportSize.COMPACT, 8000, heap512))
        assertEquals(4096, ExportSizePolicy.maxSide(ExportSize.STANDARD, 8000, heap512))
    }

    @Test
    fun originalRespectsMemory() {
        // 512 MB → orçamento 256 MB / 6 bytes por lado² → ~6.688 px.
        val side = ExportSizePolicy.maxSide(ExportSize.ORIGINAL, 12000, heap512)
        assertEquals(6688, side, 2)
        assertEquals(5000, ExportSizePolicy.maxSide(ExportSize.ORIGINAL, 5000, heap512))
        // Heap pequeno (128 MB) reduz até abaixo do padrão.
        assertEquals(3344, ExportSizePolicy.maxSide(ExportSize.STANDARD, 8000, 128L * 1024 * 1024), 2)
    }

    private fun assertEquals(expected: Int, actual: Int, tolerance: Int) =
        org.junit.Assert.assertTrue("esperado ~$expected, obtido $actual", kotlin.math.abs(expected - actual) <= tolerance)
}
