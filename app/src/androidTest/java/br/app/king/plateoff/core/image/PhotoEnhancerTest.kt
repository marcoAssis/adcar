package br.app.king.plateoff.core.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Ajuste automático em fotos reais (fixtures do golden): tempo numa foto de 12 MP e antes/depois salvos em
 * cache/enhance/ para conferência visual (adb pull).
 */
@RunWith(AndroidJUnit4::class)
class PhotoEnhancerTest {
    private val ctx = InstrumentationRegistry.getInstrumentation()
    private val out = File(ctx.targetContext.cacheDir, "enhance").apply { mkdirs() }

    @Test
    fun realPhotosBeforeAfter() {
        val assets = ctx.context.assets
        assets.list("golden")!!.filter { it.endsWith(".jpg") }.forEach { name ->
            val src = assets.open("golden/$name").use { BitmapFactory.decodeStream(it) }
            val enhanced = PhotoEnhancer.apply(src.copy(Bitmap.Config.ARGB_8888, false))
            val side = Bitmap.createBitmap(src.width * 2, src.height, Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(side).apply { drawBitmap(src, 0f, 0f, null); drawBitmap(enhanced, src.width.toFloat(), 0f, null) }
            File(out, name).outputStream().use { side.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
    }

    @Test
    fun twelveMegapixelIsFast() {
        val bmp = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF6A5A48.toInt()) }
        PhotoEnhancer.apply(bmp) // aquece
        val t = SystemClock.elapsedRealtime()
        PhotoEnhancer.apply(bmp)
        val ms = SystemClock.elapsedRealtime() - t
        Log.i("AdCarPerf", "enhance 12MP: $ms ms")
        assertTrue("lento: $ms ms", ms < 1500)
    }
}
