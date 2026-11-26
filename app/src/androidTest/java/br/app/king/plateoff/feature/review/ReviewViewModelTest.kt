package br.app.king.plateoff.feature.review

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.king.plateoff.core.detection.DetectionResult
import br.app.king.plateoff.core.detection.PlateDetection
import br.app.king.plateoff.core.detection.PlateDetector
import br.app.king.plateoff.core.geometry.MaskSource
import br.app.king.plateoff.core.geometry.PlateMask
import br.app.king.plateoff.core.geometry.PxRect
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.listing.PhotoStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReviewViewModelTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val repo = ListingRepository(app)
    private var listingId: String? = null

    /** Detector falso: uma placa no canto superior esquerdo de qualquer imagem. */
    private val fakeDetector = object : PlateDetector {
        override suspend fun detect(image: Bitmap) =
            DetectionResult.Success(listOf(PlateDetection(PxRect(10f, 10f, 110f, 40f), 0.9f)))
    }

    private fun addJpeg(id: String): String {
        val file = repo.newPhotoFile(id)
        val bmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return repo.addPhoto(id, file)!!.photos.last().id
    }

    @After
    fun cleanup() { listingId?.let(repo::delete) }

    @Test
    fun detectsPendingPhotosWithoutTouchingReviewedOnes() = runBlocking {
        val id = repo.create("BRL").id.also { listingId = it }
        val pending = addJpeg(id)
        val reviewed = addJpeg(id)
        val manual = PlateMask("manual", 0.5f, 0.5f, 0.2f, 0.1f, source = MaskSource.MANUAL)
        repo.updatePhoto(id, reviewed) { it.copy(masks = listOf(manual), reviewed = true) }

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        lateinit var vm: ReviewViewModel
        instrumentation.runOnMainSync { vm = ReviewViewModel(app, SavedStateHandle(mapOf(ReviewViewModel.ARG_ID to id))) { fakeDetector } }

        withTimeout(15_000) {
            while (repo.get(id)!!.photos.first { it.id == pending }.status == PhotoStatus.PENDING) delay(100)
        }
        val photos = repo.get(id)!!.photos
        val p = photos.first { it.id == pending }
        assertEquals(PhotoStatus.PLATES_FOUND, p.status)
        assertEquals(1, p.masks.size)
        val m = p.masks.single()
        assertEquals(MaskSource.AUTO, m.source)
        // Caixa 10..110 × 10..40 numa imagem 400×300, expandida 12%.
        assertEquals(60f / 400f, m.cx, 1e-3f)
        assertEquals(25f / 300f, m.cy, 1e-3f)
        assertEquals(100f / 400f * 1.12f, m.w, 1e-3f)

        val r = photos.first { it.id == reviewed }
        assertEquals(listOf(manual), r.masks)
        assertTrue(r.reviewed)
        assertEquals("foto conferida pelo usuário continua pendente de detecção, sem máscara automática", PhotoStatus.PENDING, r.status)
        check(vm.listingId == id)
    }
}
