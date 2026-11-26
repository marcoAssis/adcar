package br.app.king.plateoff.feature.editor

import br.app.king.plateoff.core.geometry.PxPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class ViewportTest {
    // Área 1000×1000, foto 2000×1000 → encaixe escala 0,5, faixa vertical de 250 px acima e abaixo.
    private val bw = 1000
    private val bh = 1000
    private val iw = 2000
    private val ih = 1000

    @Test
    fun fitWithoutZoomCentersImage() {
        val f = Viewport().fit(bw, bh, iw, ih)
        assertEquals(0.5f, f.scale, 1e-6f)
        assertEquals(0f, f.offsetX, 1e-4f)
        assertEquals(250f, f.offsetY, 1e-4f)
    }

    @Test
    fun zoomKeepsPointUnderFingers() {
        val v0 = Viewport()
        val before = v0.fit(bw, bh, iw, ih).toImage(600f, 500f)
        val v1 = v0.transformed(2f, 600f, 500f, 0f, 0f, bw, bh, iw, ih)
        val after = v1.fit(bw, bh, iw, ih).toImage(600f, 500f)
        assertEquals(2f, v1.zoom, 1e-6f)
        assertEquals(before.x, after.x, 0.01f)
        assertEquals(before.y, after.y, 0.01f)
    }

    @Test
    fun screenAndImageRoundTripAtAnyZoom() {
        val f = Viewport().transformed(3.3f, 120f, 870f, -40f, 15f, bw, bh, iw, ih).fit(bw, bh, iw, ih)
        val p = PxPoint(1234f, 567f)
        val s = f.toScreen(p)
        val back = f.toImage(s.x, s.y)
        assertEquals(p.x, back.x, 0.01f)
        assertEquals(p.y, back.y, 0.01f)
    }

    @Test
    fun zoomIsClampedToLimits() {
        assertEquals(Viewport.MAX_ZOOM, Viewport().transformed(100f, 0f, 0f, 0f, 0f, bw, bh, iw, ih).zoom, 1e-6f)
        assertEquals(Viewport.MIN_ZOOM, Viewport(2f).transformed(0.01f, 0f, 0f, 0f, 0f, bw, bh, iw, ih).zoom, 1e-6f)
    }

    @Test
    fun panCannotRevealBeyondImageEdges() {
        val f = Viewport(4f).transformed(1f, 500f, 500f, 99999f, 99999f, bw, bh, iw, ih).fit(bw, bh, iw, ih)
        assertEquals(0f, f.offsetX, 0.01f)
        assertEquals(0f, f.offsetY, 0.01f)
        val f2 = Viewport(4f).transformed(1f, 500f, 500f, -99999f, -99999f, bw, bh, iw, ih).fit(bw, bh, iw, ih)
        assertEquals(bw.toFloat(), f2.offsetX + iw * f2.scale, 0.01f)
        assertEquals(bh.toFloat(), f2.offsetY + ih * f2.scale, 0.01f)
    }

    @Test
    fun smallContentStaysCentered() {
        // Zoom 1,5: altura do conteúdo 750 < 1000 → centralizado na vertical mesmo com pan.
        val f = Viewport(1.5f).transformed(1f, 0f, 0f, 0f, 400f, bw, bh, iw, ih).fit(bw, bh, iw, ih)
        assertEquals((bh - ih * f.scale) / 2f, f.offsetY, 0.01f)
    }
}
