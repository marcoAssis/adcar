package br.app.king.plateoff.core.listing

import br.app.king.plateoff.core.geometry.MaskSource
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.geometry.PlateMask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ListingRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun repo() = ListingRepository(tmp.root)

    @Test
    fun createSaveAndReload() {
        val r = repo()
        val l = r.create("BRL", now = 1000)
        r.update(l.id, now = 2000) {
            it.copy(vehicle = it.vehicle.copy(type = VehicleType.MOTORCYCLE, make = "Honda", model = "CG 160", year = 2022, price = 18900, mileage = 12000, mileageUnit = "mi", highlights = listOf("Único dono", "Revisada")))
        }
        val back = repo().get(l.id)!!
        assertEquals(VehicleType.MOTORCYCLE, back.vehicle.type)
        assertEquals("Honda CG 160 2022", back.vehicle.title)
        assertEquals(18900L, back.vehicle.price)
        assertEquals(12000, back.vehicle.mileage)
        assertEquals("mi", back.vehicle.mileageUnit)
        assertEquals(listOf("Único dono", "Revisada"), back.vehicle.highlights)
        assertEquals(1000L, back.createdAt)
        assertEquals(2000L, back.updatedAt)
    }

    @Test
    fun photosKeepOrderMasksAndCanBeReorderedAndRemoved() {
        val r = repo()
        val l = r.create("BRL")
        val ids = (1..3).map { i ->
            val f = r.newPhotoFile(l.id).apply { writeText("foto$i") }
            r.addPhoto(l.id, f)!!.photos.last().id
        }
        val mask = PlateMask("m1", 0.5f, 0.5f, 0.2f, 0.05f, 10f, MaskStyle.BLUR, MaskSource.AUTO)
        r.updatePhoto(l.id, ids[1]) { it.copy(masks = listOf(mask), status = PhotoStatus.PLATES_FOUND) }
        r.movePhoto(l.id, ids[2], 0)
        var back = r.get(l.id)!!
        assertEquals(listOf(ids[2], ids[0], ids[1]), back.photos.map { it.id })
        assertEquals(listOf(mask), back.photos[2].masks)
        assertEquals(PhotoStatus.PLATES_FOUND, back.photos[2].status)
        assertEquals(ids[2], back.cover!!.id)

        val removedFile = r.photoFile(l.id, back.photos[0])
        r.removePhoto(l.id, ids[2])
        back = r.get(l.id)!!
        assertEquals(listOf(ids[0], ids[1]), back.photos.map { it.id })
        assertFalse(removedFile.exists())
    }

    @Test
    fun enforcesPhotoLimit() {
        val r = repo()
        val l = r.create("BRL")
        repeat(ListingRepository.MAX_PHOTOS) { assertNotNull(r.importPhoto(l.id, "x".byteInputStream())) }
        val extra = r.newPhotoFile(l.id).apply { writeText("extra") }
        assertNull(r.addPhoto(l.id, extra))
        assertFalse("arquivo recusado é apagado", extra.exists())
        assertEquals(ListingRepository.MAX_PHOTOS, r.get(l.id)!!.photos.size)
    }

    @Test
    fun listSortsByUpdateAndDeleteErasesEverything() {
        val r = repo()
        val a = r.create("BRL", now = 1)
        val b = r.create("BRL", now = 2)
        r.update(a.id, now = 3) { it }
        assertEquals(listOf(a.id, b.id), r.list().map { it.id })
        r.importPhoto(a.id, "x".byteInputStream())
        assertTrue(r.delete(a.id))
        assertFalse(tmp.root.resolve(a.id).exists())
        assertEquals(listOf(b.id), r.list().map { it.id })
    }

    @Test
    fun decodeToleratesMissingFieldsAndUnknownEnums() {
        val l = ListingJson.decode("""{"id":"x","vehicle":{"type":"SPACESHIP"},"photos":[{"id":"p","file":"p.jpg","status":"???"},{"id":""}]}""")
        assertEquals(VehicleType.CAR, l.vehicle.type)
        assertEquals("BRL", l.vehicle.currency)
        assertEquals(1, l.photos.size)
        assertEquals(PhotoStatus.PENDING, l.photos[0].status)
        assertNull(l.vehicle.price)
        assertNull(l.adTitle)
        assertNull(l.adLanguage)
    }

    @Test
    fun adTextRoundTripsIncludingEmptyEditedBody() {
        val l = Listing(id = "x", createdAt = 1, updatedAt = 2, adLanguage = "es", adTitle = "Título\n\"x\"", adBody = "")
        val back = ListingJson.decode(ListingJson.encode(l))
        assertEquals("es", back.adLanguage)
        assertEquals("Título\n\"x\"", back.adTitle)
        // Descrição apagada de propósito pelo usuário ≠ automática.
        assertEquals("", back.adBody)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPathTraversalIds() {
        repo().get("../etc")
    }

    @Test
    fun goalsPersistAndStoryStartsWithStoryFormat() {
        val r = repo()
        val story = r.create("BRL", goal = ListingGoal.STORY)
        assertEquals(listOf("STORY"), story.formats)
        assertEquals("impact", story.templateId)
        assertEquals(ListingGoal.STORY, r.get(story.id)!!.goal)
        assertEquals(ListingGoal.PHOTOS, r.get(r.create("BRL", goal = ListingGoal.PHOTOS).id)!!.goal)
        // Rascunhos antigos (sem "goal") abrem como anúncio completo.
        assertEquals(ListingGoal.FULL, ListingJson.decode("""{"id":"x"}""").goal)
    }

    @Test
    fun stateRoundTripsAndLocationFormats() {
        val v = VehicleInfo(city = "Belo Horizonte", state = "MG")
        assertEquals("Belo Horizonte - MG", v.location)
        assertEquals("MG", VehicleInfo(state = "MG").location)
        assertEquals("Lisboa", VehicleInfo(city = " Lisboa ").location)
        val back = ListingJson.decode(ListingJson.encode(Listing(id = "x", createdAt = 1, updatedAt = 1, vehicle = v)))
        assertEquals("MG", back.vehicle.state)
        assertEquals("", ListingJson.decode("""{"id":"x","vehicle":{"city":"Campinas"}}""").vehicle.state)
    }

    @Test
    fun photoLimitsAreFourToTen() {
        assertEquals(10, ListingRepository.MAX_PHOTOS)
        assertEquals(4, ListingRepository.MIN_PHOTOS)
    }

    @Test
    fun photoNotesRoundTripAndAreSanitized() {
        val photo = ListingPhoto("p", "p.jpg", notes = listOf(PhotoNote("n1", 0.25f, 0.75f, "Motor 1.0 turbo, 116 cv")))
        val back = ListingJson.decode(ListingJson.encode(Listing(id = "x", createdAt = 1, updatedAt = 1, photos = listOf(photo)))).photos.single()
        assertEquals(photo.notes, back.notes)
        // Texto vazio some, coordenadas fora de 0..1 são limitadas, no máximo 4 por foto.
        val raw = """{"id":"x","photos":[{"id":"p","file":"p.jpg","notes":[
            {"id":"a","x":1.7,"y":-2,"text":"Pneus novos"},{"id":"b","x":0.1,"y":0.1,"text":"  "},
            {"id":"c","x":0.2,"y":0.2,"text":"c"},{"id":"d","x":0.3,"y":0.3,"text":"d"},{"id":"e","x":0.4,"y":0.4,"text":"e"},{"id":"f","x":0.5,"y":0.5,"text":"f"}]}]}"""
        val notes = ListingJson.decode(raw).photos.single().notes
        assertEquals(4, notes.size)
        assertEquals(1f, notes[0].x); assertEquals(0f, notes[0].y)
        assertTrue(notes.none { it.text.isBlank() })
    }

    @Test
    fun retakingAnAngleReplacesThePhotoInPlaceAndUnskips() {
        val r = repo()
        val l = r.create("BRL")
        r.setSkipped(l.id, "rear_seats", true)
        r.addPhoto(l.id, r.newPhotoFile(l.id).apply { writeText("a") }, "front_left")
        r.addPhoto(l.id, r.newPhotoFile(l.id).apply { writeText("b") }, null)
        val first = r.get(l.id)!!.photos[0]
        val retake = r.newPhotoFile(l.id).apply { writeText("c") }
        val after = r.addPhoto(l.id, retake, "front_left")!!
        assertEquals(2, after.photos.size)
        assertEquals(retake.nameWithoutExtension, after.photos[0].id)
        assertEquals("front_left", after.photos[0].angle)
        assertFalse("foto antiga apagada", r.photoFile(l.id, first).exists())
        // Fotografar um ângulo pulado tira o “pulado”.
        val shot = r.addPhoto(l.id, r.newPhotoFile(l.id).apply { writeText("d") }, "rear_seats")!!
        assertTrue(shot.skippedAngles.isEmpty())
        val back = ListingJson.decode(ListingJson.encode(shot))
        assertEquals(listOf("front_left", "rear_seats", null), back.photos.map { it.angle })
    }

    @Test
    fun recommendedAnglesTakeTheirRoutePositionBeforeFreePhotos() {
        val r = repo()
        val l = r.create("BRL")
        fun add(angle: String?) = r.addPhoto(l.id, r.newPhotoFile(l.id).apply { writeText(angle ?: "free") }, angle)!!
        add(null)                 // foto livre importada antes
        add("rear_right")
        add("engine")             // extra: vai para o fim
        val out = add("front_left")
        assertEquals(listOf("front_left", "rear_right", null, "engine"), out.photos.map { it.angle })
    }

    @Test
    fun chosenCoverStaysFirstAndSettingsPersist() {
        val r = repo()
        val l = r.create("BRL")
        fun add(angle: String?) = r.addPhoto(l.id, r.newPhotoFile(l.id).apply { writeText(angle ?: "free") }, angle)!!
        val free = add(null).photos.last()
        add("rear_right")
        r.setCover(l.id, free.id)
        // A dianteira ¾ esquerda entraria em 1º pelo roteiro, mas a capa escolhida tem prioridade.
        val out = add("front_left")
        assertEquals(free.id, out.photos.first().id)
        assertEquals(free.id, out.cover?.id)
        assertEquals(listOf(null, "front_left", "rear_right"), out.photos.map { it.angle })
        val saved = r.update(l.id) { it.copy(coverMode = CoverMode.ART, coverArtInfo = false) }!!
        val back = ListingJson.decode(ListingJson.encode(saved))
        assertEquals(CoverMode.ART, back.coverMode); assertFalse(back.coverArtInfo); assertEquals(free.id, back.coverPhotoId)
        // Apagar a foto da capa limpa a escolha.
        assertNull(r.removePhoto(l.id, free.id)!!.coverPhotoId)
        assertEquals(CoverMode.PHOTO, ListingJson.decode("""{"id":"x"}""").coverMode)
    }
}
