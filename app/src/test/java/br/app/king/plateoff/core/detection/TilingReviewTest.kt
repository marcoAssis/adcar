package br.app.king.plateoff.core.detection

import br.app.king.plateoff.core.geometry.MaskSource
import br.app.king.plateoff.core.geometry.PlateMask
import br.app.king.plateoff.core.geometry.PxRect
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.ListingJson
import br.app.king.plateoff.core.listing.ListingPhoto
import br.app.king.plateoff.core.listing.PhotoAngle
import br.app.king.plateoff.core.listing.PhotoStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TilingReviewTest {

    private fun det(l: Float, t: Float, r: Float, b: Float, c: Float = 0.9f) = PlateDetection(PxRect(l, t, r, b), c)

    @Test fun smallImageHasNoTiles() {
        assertTrue(TilePlan.tiles(640, 480, 640).isEmpty())
        assertTrue(TilePlan.tiles(900, 900, 640).isEmpty()) // < 1,5 × entrada
    }

    @Test fun largeImageGets2x2TilesCoveringEverythingWithOverlap() {
        val w = 2048; val h = 1536
        val tiles = TilePlan.tiles(w, h, 640)
        assertEquals(4, tiles.size)
        // Cobrem a foto inteira.
        assertEquals(0f, tiles.minOf { it.left }); assertEquals(0f, tiles.minOf { it.top })
        assertEquals(w.toFloat(), tiles.maxOf { it.right }); assertEquals(h.toFloat(), tiles.maxOf { it.bottom })
        // Sobreposição: uma placa de 2% da largura (~41 px) no meio cabe inteira num bloco.
        val plate = PxRect(w / 2f - 20, h / 2f - 8, w / 2f + 21, h / 2f + 8)
        assertTrue(tiles.any { DetectionMerge.containment(plate, it) == 1f })
        // Cada bloco é menor que a foto (ganho de resolução).
        assertTrue(tiles.all { it.width < w * 0.7f && it.height < h * 0.7f })
    }

    @Test fun wideImageSplitsOnlyHorizontally() {
        val tiles = TilePlan.tiles(2400, 800, 640)
        assertEquals(2, tiles.size)
        assertTrue(tiles.all { it.top == 0f && it.bottom == 800f })
    }

    @Test fun mergeKeepsOnePlateAndCoversTheCutPart() {
        val full = det(100f, 100f, 200f, 130f, 0.8f)
        val cut = det(100f, 100f, 160f, 132f, 0.9f) // cortada na borda do bloco, mais confiante
        val other = det(500f, 500f, 560f, 520f)
        val out = DetectionMerge.merge(listOf(full, cut, other), 0.45f)
        assertEquals(2, out.size)
        val merged = out.first { it.box.left < 300 }
        // Mantém a confiança da melhor e não encolhe a máscara.
        assertEquals(0.9f, merged.confidence)
        assertEquals(200f, merged.box.right); assertEquals(132f, merged.box.bottom)
    }

    @Test fun offsetMovesToImageCoordinates() {
        val d = DetectionMerge.offset(det(10f, 20f, 30f, 40f), PxRect(1000f, 500f, 2000f, 1500f))
        assertEquals(PxRect(1010f, 520f, 1030f, 540f), d.box)
    }

    @Test fun reviewRules() {
        val good = det(0f, 0f, 10f, 5f, 0.9f)
        val weak = det(0f, 0f, 10f, 5f, 0.4f)
        val suspect = det(50f, 50f, 60f, 55f, 0.2f)
        assertNull(DetectionReview.check(listOf(good), emptyList(), PhotoAngle.FRONT_LEFT))
        assertEquals(PhotoCheck.POSSIBLE_PLATE, DetectionReview.check(listOf(good), listOf(suspect), PhotoAngle.DASHBOARD))
        assertEquals(PhotoCheck.NO_PLATE_EXTERIOR, DetectionReview.check(emptyList(), emptyList(), PhotoAngle.REAR_RIGHT))
        // Interior sem placa é o esperado.
        assertNull(DetectionReview.check(emptyList(), emptyList(), PhotoAngle.DASHBOARD))
        assertNull(DetectionReview.check(emptyList(), emptyList(), null))
        assertEquals(PhotoCheck.LOW_CONFIDENCE, DetectionReview.check(listOf(weak), emptyList(), null))
    }

    @Test fun suspectOverlappingAPlateIsNotCountedTwice() {
        val plate = det(100f, 100f, 200f, 130f)
        val same = det(110f, 105f, 190f, 128f, 0.2f)
        val elsewhere = det(400f, 100f, 450f, 115f, 0.2f)
        assertEquals(listOf(elsewhere), DetectionReview.freeSuspects(listOf(plate), listOf(same, elsewhere)))
    }

    @Test fun checkAndSuspectsSurviveJson() {
        val s = PlateMask("s1", 0.5f, 0.5f, 0.1f, 0.05f, source = MaskSource.AUTO)
        val l = Listing(id = "x", createdAt = 1, updatedAt = 1, photos = listOf(
            ListingPhoto("p", "p.jpg", status = PhotoStatus.PLATES_FOUND, check = PhotoCheck.POSSIBLE_PLATE, suspects = listOf(s)),
            ListingPhoto("q", "q.jpg"),
        ))
        val back = ListingJson.decode(ListingJson.encode(l))
        assertEquals(PhotoCheck.POSSIBLE_PLATE, back.photos[0].check)
        assertEquals(1, back.photos[0].suspects.size)
        assertTrue(back.photos[0].needsAttention)
        assertNull(back.photos[1].check)
        assertTrue(back.photos[1].suspects.isEmpty())
        assertTrue(!back.photos[0].copy(reviewed = true).needsAttention)
    }
}
