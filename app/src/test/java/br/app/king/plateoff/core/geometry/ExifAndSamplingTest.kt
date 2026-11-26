package br.app.king.plateoff.core.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExifAndSamplingTest {
    @Test
    fun exifOrientations() {
        assertEquals(ExifTransform(0, false), ExifTransform.fromOrientation(1))
        assertEquals(ExifTransform(0, true), ExifTransform.fromOrientation(2))
        assertEquals(ExifTransform(90, false), ExifTransform.fromOrientation(6))
        assertEquals(ExifTransform(270, false), ExifTransform.fromOrientation(8))
        assertEquals(ExifTransform(90, true), ExifTransform.fromOrientation(5))
        assertEquals(ExifTransform(270, true), ExifTransform.fromOrientation(7))
        assertEquals(ExifTransform(0, false), ExifTransform.fromOrientation(0))
        assertTrue(ExifTransform.fromOrientation(6).swapsDimensions)
        assertFalse(ExifTransform.fromOrientation(3).swapsDimensions)
    }

    @Test
    fun sampleSizeNeverDropsBelowTarget() {
        assertEquals(1, inSampleSizeFor(4000, 3000, 4096))
        assertEquals(1, inSampleSizeFor(4000, 3000, 2048))
        assertEquals(1, inSampleSizeFor(8160, 6120, 4096))
        assertEquals(2, inSampleSizeFor(8160, 6120, 2048))
        assertEquals(4, inSampleSizeFor(16320, 12240, 2048))
    }

    @Test
    fun maskCodecRoundTrip() {
        val masks = listOf(
            PlateMask("x1", 0.1f, 0.2f, 0.3f, 0.04f, 12.5f, MaskStyle.BLUR, MaskSource.AUTO),
            PlateMask("x2", 0.9f, 0.8f, 0.2f, 0.05f, 0f, MaskStyle.SOLID, MaskSource.MANUAL),
        )
        assertEquals(masks, MaskCodec.decode(MaskCodec.encode(masks)))
        assertEquals(emptyList<PlateMask>(), MaskCodec.decode(null))
        assertEquals(emptyList<PlateMask>(), MaskCodec.decode("lixo"))
    }
}
