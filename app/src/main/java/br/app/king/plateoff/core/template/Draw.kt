package br.app.king.plateoff.core.template

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils

/** Kit de desenho compartilhado pelos templates. Todas as medidas chegam em pixels do canvas de destino. */
object Draw {
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    enum class Weight { REGULAR, BOLD, BLACK }

    /** Foto preenchendo [dst] (recorte "cover"); sem foto, cinza neutro. */
    fun photo(c: Canvas, bmp: Bitmap?, dst: RectF, radius: Float = 0f) {
        c.save()
        if (radius > 0f) c.clipPath(Path().apply { addRoundRect(dst, radius, radius, Path.Direction.CW) })
        if (bmp == null) {
            rect(c, dst, 0xFFD5D8DE.toInt())
        } else {
            val r = TemplateMath.coverCrop(bmp.width, bmp.height, dst.width(), dst.height())
            c.drawBitmap(bmp, Rect(r[0], r[1], r[2], r[3]), dst, bitmapPaint)
        }
        c.restore()
    }

    fun rect(c: Canvas, r: RectF, color: Int, radius: Float = 0f) {
        fill.shader = null
        fill.color = color
        if (radius > 0f) c.drawRoundRect(r, radius, radius, fill) else c.drawRect(r, fill)
    }

    fun gradient(c: Canvas, r: RectF, top: Int, bottom: Int) {
        fill.shader = LinearGradient(0f, r.top, 0f, r.bottom, top, bottom, Shader.TileMode.CLAMP)
        c.drawRect(r, fill)
        fill.shader = null
    }

    fun line(c: Canvas, x1: Float, y: Float, x2: Float, color: Int, stroke: Float) {
        fill.shader = null
        fill.color = color
        fill.strokeWidth = stroke
        c.drawLine(x1, y, x2, y, fill)
    }

    /** Layout de texto; reduz o tamanho (até [minSize]) para caber em [maxHeight] e [maxLines], com "…" no limite. */
    fun fit(
        text: CharSequence,
        width: Float,
        maxHeight: Float,
        maxLines: Int,
        size: Float,
        minSize: Float,
        color: Int,
        weight: Weight = Weight.REGULAR,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
    ): StaticLayout {
        var s = size
        while (true) {
            val l = layout(text, width, s, color, weight, maxLines, align)
            val truncated = l.lineCount > 0 && l.getEllipsisCount(l.lineCount - 1) > 0
            if ((l.height <= maxHeight && !truncated) || s <= minSize) return l
            s = maxOf(minSize, s * 0.9f)
        }
    }

    fun layout(text: CharSequence, width: Float, size: Float, color: Int, weight: Weight, maxLines: Int, align: Layout.Alignment): StaticLayout {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = when (weight) { Weight.REGULAR -> TemplateFonts.regular; Weight.BOLD -> TemplateFonts.bold; Weight.BLACK -> TemplateFonts.black }
        }
        val w = width.toInt().coerceAtLeast(1)
        return StaticLayout.Builder.obtain(text, 0, text.length, p, w)
            .setAlignment(align)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.05f)
            .build()
    }

    fun draw(c: Canvas, l: StaticLayout, x: Float, y: Float) {
        c.save()
        c.translate(x, y)
        l.draw(c)
        c.restore()
    }

    /** Largura real ocupada pelo texto (para selos e alinhamentos). */
    fun textWidth(l: StaticLayout): Float = (0 until l.lineCount).maxOfOrNull { l.getLineWidth(it) } ?: 0f

    /**
     * Selo arredondado (ex.: preço). Mede, desenha com o canto superior esquerdo em ([x], [y]) e retorna o retângulo.
     * [maxWidth] limita a largura total; o texto encolhe para caber.
     */
    fun pill(c: Canvas, text: String, x: Float, y: Float, size: Float, minSize: Float, maxWidth: Float, bg: Int, fg: Int, measureOnly: Boolean = false): RectF {
        val padH = size * 0.55f
        val padV = size * 0.28f
        val l = fit(text, maxWidth - 2 * padH, size * 1.6f, 1, size, minSize, fg, Weight.BLACK)
        val r = RectF(x, y, x + textWidth(l) + 2 * padH, y + l.height + 2 * padV)
        if (!measureOnly) {
            rect(c, r, bg, r.height() / 2f)
            draw(c, l, x + padH, y + padV)
        }
        return r
    }

    fun withAlpha(color: Int, alpha: Float): Int = (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).toInt() shl 24)
}
