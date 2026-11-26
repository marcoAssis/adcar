package br.app.king.plateoff.robustness

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.king.plateoff.core.listing.CoverMode
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.feature.export.ExportViewModel
import br.app.king.plateoff.feature.export.ImageKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

/**
 * Critério do plano (seção 10): anúncio cheio — 10 fotos de 12 MP — gera o pacote inteiro sem OOM, e uma foto
 * corrompida não derruba a exportação das outras. Registra tempos e pico de memória no logcat (tag AdCarPerf).
 */
@RunWith(AndroidJUnit4::class)
class LargeListingTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val repo = ListingRepository(app)
    private var listingId: String? = null

    @After
    fun cleanup() { listingId?.let(repo::delete) }

    private fun twelveMegapixelJpeg(file: java.io.File, seed: Int) {
        // 4000×3000 com textura (JPEG realista de 2–4 MB, não um bloco liso que comprime para KB).
        val bmp = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = Random(seed)
        val p = Paint()
        c.drawColor(Color.rgb(90, 110, 130))
        repeat(1500) {
            p.color = Color.rgb(r.nextInt(256), r.nextInt(256), r.nextInt(256))
            val x = r.nextInt(4000).toFloat(); val y = r.nextInt(3000).toFloat()
            c.drawRect(x, y, x + r.nextInt(20, 300), y + r.nextInt(20, 300), p)
        }
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
        bmp.recycle()
    }

    @Test
    fun tenTwelveMegapixelPhotosExportWithoutOomAndSurviveACorruptFile() = runBlocking {
        val id = repo.create("BRL").id.also { listingId = it }
        repeat(9) { i -> val f = repo.newPhotoFile(id); twelveMegapixelJpeg(f, i); repo.addPhoto(id, f) }
        // 10ª foto corrompida (ex.: arquivo truncado, cartão com defeito).
        val bad = repo.newPhotoFile(id).apply { writeBytes(ByteArray(2048) { 0x42 }) }
        repo.addPhoto(id, bad)
        repo.update(id) {
            it.copy(
                formats = listOf("FEED_PORTRAIT", "STORY", "MARKETPLACE"), coverMode = CoverMode.ART,
                vehicle = it.vehicle.copy(make = "Chevrolet", model = "Onix", year = 2021, price = 54900, mileage = 38000, city = "Campinas"),
            )
        }
        assertEquals(10, repo.get(id)!!.photos.size)

        val rt = Runtime.getRuntime()
        System.gc()
        val base = rt.totalMemory() - rt.freeMemory()
        var peak = base
        // Bitmaps ficam na memória nativa (Android 8+): mede as duas.
        val nativeBase = android.os.Debug.getNativeHeapAllocatedSize()
        var nativePeak = nativeBase
        lateinit var vm: ExportViewModel
        val t0 = SystemClock.elapsedRealtime()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { vm = ExportViewModel(app, SavedStateHandle(mapOf(ExportViewModel.ARG_ID to id))) }
        var templatesAt = 0L
        withTimeout(180_000) {
            while (true) {
                val s = vm.state.value
                peak = maxOf(peak, rt.totalMemory() - rt.freeMemory())
                nativePeak = maxOf(nativePeak, android.os.Debug.getNativeHeapAllocatedSize())
                if (templatesAt == 0L && s.images.count { it.kind != ImageKind.PHOTO } >= 4) templatesAt = SystemClock.elapsedRealtime() - t0
                if (s.failed || !s.generating) break
                delay(50)
            }
        }
        val total = SystemClock.elapsedRealtime() - t0
        val s = vm.state.value
        Log.i("AdCarPerf", "artes(3 formatos + capa)=${templatesAt}ms total=${total}ms heapBase=${base shr 20}MB pico=${peak shr 20}MB max=${rt.maxMemory() shr 20}MB nativoBase=${nativeBase shr 20}MB nativoPico=${nativePeak shr 20}MB imagens=${s.images.size} ilegiveis=${s.unreadablePhotos}")
        assertTrue("pacote falhou por causa de 1 foto corrompida", !s.failed)
        assertEquals(1, s.unreadablePhotos)
        assertTrue("memória nativa passou de 512 MB", nativePeak - nativeBase < 512L shl 20)
        assertEquals("3 artes + capa + 9 fotos válidas", 13, s.images.size)
        assertTrue(s.ready)
        assertTrue("pico de memória acima de 75% do heap", peak < rt.maxMemory() * 0.75)
    }
}
