package br.app.king.plateoff.core.image

import android.graphics.Bitmap
import kotlin.math.max
import kotlin.math.roundToInt

/** Aplica o [AutoEnhance] num Bitmap. Medição numa amostra reduzida: o resultado não depende da resolução. */
object PhotoEnhancer {
    private const val SAMPLE_SIDE = 512
    private const val STRIP_ROWS = 128

    /** Devolve o bitmap ajustado: o próprio [src] se for mutável ARGB_8888, senão uma cópia. */
    fun apply(src: Bitmap): Bitmap {
        val params = AutoEnhance.analyze(sample(src))
        val out = if (src.isMutable && src.config == Bitmap.Config.ARGB_8888) src else src.copy(Bitmap.Config.ARGB_8888, true)
        val w = out.width
        val buf = IntArray(w * STRIP_ROWS)
        var y = 0
        while (y < out.height) {
            val rows = minOf(STRIP_ROWS, out.height - y)
            out.getPixels(buf, 0, w, 0, y, w, rows)
            AutoEnhance.apply(buf, w * rows, params)
            out.setPixels(buf, 0, w, 0, y, w, rows)
            y += rows
        }
        return out
    }

    private fun sample(src: Bitmap): IntArray {
        val scale = SAMPLE_SIDE.toFloat() / max(src.width, src.height)
        val small = if (scale < 1f) {
            Bitmap.createScaledBitmap(src, max(1, (src.width * scale).roundToInt()), max(1, (src.height * scale).roundToInt()), true)
        } else src
        val px = IntArray(small.width * small.height)
        small.getPixels(px, 0, small.width, 0, 0, small.width, small.height)
        if (small !== src) small.recycle()
        return px
    }
}
