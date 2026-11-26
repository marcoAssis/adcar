package br.app.king.plateoff.core.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import br.app.king.plateoff.core.listing.PhotoNote
import br.app.king.plateoff.core.template.Draw

/**
 * Desenha os destaques sobre a foto (já mascarada): marcador no ponto, linha até a etiqueta e etiqueta grafite com
 * texto branco (contraste alto sobre qualquer foto). Medidas relativas ao menor lado: igual na prévia e na exportação.
 */
object NoteRenderer {
    private const val GRAPHITE = 0xE6141B26.toInt()
    private const val COBALT = 0xFF2458F5.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    /** Desenha em [bitmap] (mutável), no lugar. */
    fun draw(bitmap: Bitmap, notes: List<PhotoNote>) {
        if (notes.isEmpty()) return
        val c = Canvas(bitmap)
        val w = bitmap.width.toFloat(); val h = bitmap.height.toFloat()
        val u = minOf(w, h) / 100f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (n in notes) {
            val px = n.x * w; val py = n.y * h
            val pad = 1.6f * u
            val text = Draw.fit(n.text, w * 0.55f - 2 * pad, 9f * u, 2, 3.4f * u, 2.4f * u, WHITE, Draw.Weight.BOLD)
            val lw = Draw.textWidth(text) + 2 * pad
            val lh = text.height + 2 * pad
            val r = NoteLayout.label(px, py, lw, lh, w, h, gap = 4f * u, margin = 2f * u)
            val rect = RectF(r[0], r[1], r[2], r[3])
            // Linha do ponto até o canto mais próximo da etiqueta.
            val cx = if (px < rect.centerX()) rect.left else rect.right
            val cy = if (py < rect.centerY()) rect.top else rect.bottom
            // Linha branca com contorno grafite: visível em fundo claro e escuro.
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = GRAPHITE; paint.strokeWidth = 1.0f * u; c.drawLine(px, py, cx, cy, paint)
            paint.color = WHITE; paint.strokeWidth = 0.45f * u; c.drawLine(px, py, cx, cy, paint)
            Draw.rect(c, rect, GRAPHITE, 1.4f * u)
            Draw.draw(c, text, rect.left + pad, rect.top + pad)
            // Marcador: anel branco com centro cobalto.
            paint.style = Paint.Style.FILL
            paint.color = GRAPHITE; c.drawCircle(px, py, 2.3f * u, paint)
            paint.color = WHITE; c.drawCircle(px, py, 1.9f * u, paint)
            paint.color = COBALT; c.drawCircle(px, py, 1.2f * u, paint)
        }
    }
}
