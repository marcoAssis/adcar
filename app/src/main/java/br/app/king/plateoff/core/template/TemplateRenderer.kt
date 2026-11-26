package br.app.king.plateoff.core.template

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import kotlin.math.roundToInt

object TemplateRenderer {
    /** Renderiza [template] no [format]; [widthPx] menor serve para prévias (mesmo layout, escala menor). */
    fun render(template: ListingTemplate, format: OutputFormat, content: TemplateContent, widthPx: Int = format.width): Bitmap {
        val w = widthPx.coerceAtLeast(16)
        val h = (w / format.aspect).roundToInt().coerceAtLeast(16)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        template.draw(c, w.toFloat(), h.toFloat(), content)
        return bmp
    }
}
