package br.app.king.plateoff.feature.export

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.geometry.PlateMask
import br.app.king.plateoff.core.listing.CoverMode
import br.app.king.plateoff.core.listing.ListingGoal
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.listing.PhotoNote
import br.app.king.plateoff.core.template.OutputFormat
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Privacidade do pacote exportado: todas as imagens que saem do app (templates + fotos) estão sem a placa mascarada
 * e sem metadados da câmera; nenhuma foto original é copiada.
 */
@RunWith(AndroidJUnit4::class)
class ExportViewModelTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val repo = ListingRepository(app)
    private var listingId: String? = null

    @After
    fun cleanup() { listingId?.let(repo::delete) }

    private fun redPixels(b: Bitmap): Int {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return px.count { p -> Color.red(p) > 60 && Color.red(p) > 2 * Color.green(p) + 20 && Color.red(p) > 2 * Color.blue(p) + 20 }
    }

    @Test
    fun packageHasEveryFormatAndPhotoAllMaskedWithoutMetadata() = runBlocking {
        val id = repo.create("BRL").id.also { listingId = it }
        val mask = PlateMask("p", cx = 0.5f, cy = 0.7f, w = 0.2f, h = 0.09f, style = MaskStyle.SOLID)
        repeat(3) {
            val file = repo.newPhotoFile(id)
            val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
            Canvas(bmp).apply {
                drawColor(Color.rgb(120, 130, 140))
                drawRect(500f, 600f, 700f, 660f, Paint().apply { color = Color.rgb(255, 0, 0) })
            }
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            // Metadado que não pode sair: marca da câmera na foto original.
            ExifInterface(file).apply { setAttribute(ExifInterface.TAG_MAKE, "CameraSecreta"); saveAttributes() }
            val photoId = repo.addPhoto(id, file)!!.photos.last().id
            repo.updatePhoto(id, photoId) { p -> p.copy(masks = listOf(mask)) }
        }
        val formats = listOf(OutputFormat.FEED_SQUARE, OutputFormat.STORY, OutputFormat.MARKETPLACE)
        repo.update(id) { it.copy(formats = formats.map { f -> f.name }, vehicle = it.vehicle.copy(make = "Fiat", price = 30000)) }

        lateinit var vm: ExportViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = ExportViewModel(app, SavedStateHandle(mapOf(ExportViewModel.ARG_ID to id))) }
        withTimeout(60_000) { while (!vm.state.value.ready) { assertTrue(!vm.state.value.failed); delay(100) } }

        val s = vm.state.value
        assertEquals(formats.size + 3, s.images.size)
        assertEquals(formats.size, s.images.count { it.isTemplate })
        assertTrue(s.text.title.startsWith("Fiat"))
        val originals = repo.get(id)!!.photos.map { repo.photoFile(id, it).readBytes().contentHashCode() }.toSet()
        for (img in s.images) {
            assertTrue(img.file.canonicalPath.startsWith(app.cacheDir.canonicalPath))
            assertTrue("foto original copiada: ${img.file.name}", img.file.readBytes().contentHashCode() !in originals)
            assertNull("EXIF vazou em ${img.file.name}", ExifInterface(img.file).getAttribute(ExifInterface.TAG_MAKE))
            val bmp = BitmapFactory.decodeFile(img.file.path)
            assertEquals("placa vazou em ${img.file.name}", 0, redPixels(bmp))
            bmp.recycle()
        }
        // Templates no tamanho exato do formato.
        s.images.filter { it.isTemplate }.zip(formats).forEach { (img, f) ->
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(img.file.path, o)
            assertEquals(f.width, o.outWidth); assertEquals(f.height, o.outHeight)
        }
        vm.setIncludePhotos(false)
        assertEquals(formats.size, vm.state.value.selected.size)
    }

    @Test
    fun photosOnlyGoalExportsJustCleanPhotos() = runBlocking {
        val id = repo.create("BRL", goal = ListingGoal.PHOTOS).id.also { listingId = it }
        repeat(2) {
            val file = repo.newPhotoFile(id)
            Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
                .also { b -> file.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
            repo.addPhoto(id, file)
        }
        lateinit var vm: ExportViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = ExportViewModel(app, SavedStateHandle(mapOf(ExportViewModel.ARG_ID to id))) }
        withTimeout(30_000) { while (!vm.state.value.ready) { assertTrue(!vm.state.value.failed); delay(100) } }
        val s = vm.state.value
        assertTrue(s.photosOnly)
        assertEquals(2, s.selected.size)
        assertTrue(s.images.none { it.isTemplate })
        assertEquals("", s.text.full)
        // Mesmo desligando a opção de fotos (oculta nesse modo), as fotos continuam no pacote.
        vm.setIncludePhotos(false)
        assertEquals(2, vm.state.value.selected.size)
    }

    @Test
    fun photoNotesAreDrawnOnlyWhenEnabledAndNeverUncoverThePlate() = runBlocking {
        val id = repo.create("BRL", goal = ListingGoal.PHOTOS).id.also { listingId = it }
        val mask = PlateMask("p", cx = 0.5f, cy = 0.7f, w = 0.2f, h = 0.09f, style = MaskStyle.SOLID)
        repeat(4) {
            val file = repo.newPhotoFile(id)
            val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
            Canvas(bmp).apply {
                drawColor(Color.rgb(120, 130, 140))
                drawRect(500f, 600f, 700f, 660f, Paint().apply { color = Color.rgb(255, 0, 0) })
            }
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            val pid = repo.addPhoto(id, file)!!.photos.last().id
            repo.updatePhoto(id, pid) { p -> p.copy(masks = listOf(mask)) }
        }
        val first = repo.get(id)!!.photos.first().id
        // Destaque perto da placa, para conferir que a etiqueta não "reabre" a área mascarada.
        repo.updatePhoto(id, first) { it.copy(notes = listOf(PhotoNote("n", 0.2f, 0.2f, "Motor 1.0 turbo, 116 cv"))) }

        lateinit var vm: ExportViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = ExportViewModel(app, SavedStateHandle(mapOf(ExportViewModel.ARG_ID to id))) }
        suspend fun awaitReady() = withTimeout(30_000) { while (!vm.state.value.ready) { assertTrue(!vm.state.value.failed); delay(100) } }
        fun markerAt(file: java.io.File): Boolean {
            val b = BitmapFactory.decodeFile(file.path)
            val p = b.getPixel((b.width * 0.2f).toInt(), (b.height * 0.2f).toInt())
            val red = redPixels(b)
            b.recycle()
            assertEquals("placa vazou em ${file.name}", 0, red)
            // Centro do marcador é cobalto (#2458F5): azul dominante.
            return Color.blue(p) > 200 && Color.red(p) < 90
        }

        awaitReady()
        assertTrue(vm.state.value.hasNotes)
        assertTrue("marcador ausente com destaques ligados", markerAt(vm.state.value.images.first().file))
        assertTrue("foto sem destaque ganhou marcador", !markerAt(vm.state.value.images[1].file))

        vm.setShowNotes(false)
        delay(200)
        awaitReady()
        assertEquals(4, vm.state.value.images.size)
        assertTrue("marcador presente com destaques desligados", !markerAt(vm.state.value.images.first().file))
    }

    @Test
    fun coverArtComesFirstAtMarketplaceSizeWithoutLeakingThePlate() = runBlocking {
        val id = repo.create("BRL", goal = ListingGoal.PHOTOS).id.also { listingId = it }
        val mask = PlateMask("p", cx = 0.5f, cy = 0.7f, w = 0.2f, h = 0.09f, style = MaskStyle.SOLID)
        repeat(4) {
            val file = repo.newPhotoFile(id)
            val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
            Canvas(bmp).apply {
                drawColor(Color.rgb(120, 130, 140))
                drawRect(500f, 600f, 700f, 660f, Paint().apply { color = Color.rgb(255, 0, 0) })
            }
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            val pid = repo.addPhoto(id, file)!!.photos.last().id
            repo.updatePhoto(id, pid) { p -> p.copy(masks = listOf(mask)) }
        }
        repo.update(id) { it.copy(coverMode = CoverMode.ART, vehicle = it.vehicle.copy(make = "Fiat", price = 30000)) }
        lateinit var vm: ExportViewModel
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = ExportViewModel(app, SavedStateHandle(mapOf(ExportViewModel.ARG_ID to id))) }
        suspend fun awaitReady() = withTimeout(30_000) { while (!vm.state.value.ready) { assertTrue(!vm.state.value.failed); delay(100) } }
        fun checkCover() {
            val s = vm.state.value
            assertEquals(5, s.selected.size)
            assertEquals(ImageKind.COVER, s.selected.first().kind)
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(s.selected.first().file.path, o)
            assertEquals(1600, o.outWidth); assertEquals(1200, o.outHeight)
            val b = BitmapFactory.decodeFile(s.selected.first().file.path)
            assertEquals("placa vazou na capa", 0, redPixels(b)); b.recycle()
        }
        awaitReady(); checkCover()
        vm.setCoverArtInfo(false)
        delay(200); awaitReady(); checkCover()
        // Voltar para foto: sem arte, só as 4 fotos.
        vm.setCoverMode(CoverMode.PHOTO)
        delay(200); awaitReady()
        assertEquals(4, vm.state.value.selected.size)
        assertTrue(vm.state.value.selected.none { it.kind == ImageKind.COVER })
    }
}
