package br.app.king.plateoff.core.listing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoGuideTest {
    private fun listing(type: VehicleType = VehicleType.CAR, photos: List<String?> = emptyList(), skipped: List<String> = emptyList()) =
        Listing("x", 0, 0, vehicle = VehicleInfo(type = type), photos = photos.mapIndexed { i, a -> ListingPhoto("p$i", "p$i.jpg", angle = a) }, skippedAngles = skipped)

    @Test
    fun sixRecommendedForEveryTypeStartingWithFrontLeftDiagonal() {
        for (t in VehicleType.entries) {
            val r = PhotoGuide.recommended(t)
            assertEquals(t.name, 6, r.size)
            assertEquals(PhotoAngle.FRONT_LEFT, r.first())
            assertTrue(t.name, PhotoGuide.optional(t).none { it in r })
        }
        assertEquals(
            listOf(PhotoAngle.FRONT_LEFT, PhotoAngle.FRONT_RIGHT, PhotoAngle.REAR_RIGHT, PhotoAngle.REAR_LEFT, PhotoAngle.DASHBOARD, PhotoAngle.REAR_SEATS),
            PhotoGuide.recommended(VehicleType.CAR),
        )
    }

    @Test
    fun pendingSkipsCapturedAndSkippedButProgressCountsOnlyRealPhotos() {
        val l = listing(photos = listOf("front_left", null, "dashboard"), skipped = listOf("front_right"))
        assertEquals(listOf(PhotoAngle.REAR_RIGHT, PhotoAngle.REAR_LEFT, PhotoAngle.REAR_SEATS), PhotoGuide.pending(l))
        assertEquals(2, PhotoGuide.progress(l))
        assertEquals(PhotoAngle.REAR_LEFT, PhotoGuide.nextAfter(l, PhotoAngle.REAR_RIGHT))
        assertNull(PhotoGuide.nextAfter(listing(photos = PhotoGuide.recommended(VehicleType.CAR).map { it.id }), null))
    }

    @Test
    fun idsAreStableAndDiagramCoordinatesNormalized() {
        assertEquals(PhotoAngle.REAR_SEATS, PhotoAngle.byId("rear_seats"))
        assertNull(PhotoAngle.byId("???"))
        assertEquals(PhotoAngle.entries.size, PhotoAngle.entries.map { it.id }.toSet().size)
        for (t in VehicleType.entries) for (a in PhotoAngle.entries) a.viewpoint(t).forEach { assertTrue("${t.name}/${a.name}", it in 0f..1f) }
        assertTrue(PhotoAngle.DASHBOARD.viewpoint(VehicleType.TRUCK)[3] < 0.3f)
    }
}
