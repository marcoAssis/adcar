package br.app.king.plateoff.core.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import br.app.king.plateoff.core.geometry.MaskGeometry
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.geometry.PlateMask
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Desenha as máscaras nos pixels de uma cópia da imagem. O mesmo código serve à prévia e à exportação final,
 * para que o resultado salvo seja igual ao revisado.
 *
 * Pixelização e desfoque leem da imagem já mascarada até ali, então máscaras sobrepostas nunca reexpõem pixels
 * originais. Intensidades mínimas são proporcionais ao tamanho da placa (plano 1.2, seção 7).
 */
object MaskRenderer {

    /** No máximo este número de blocos na altura da placa ao pixelizar. */
    const val PIXELATE_MAX_BLOCKS_TALL = 5

    /** O desfoque reduz a placa para esta altura em pixels antes de ampliar de volta. */
    const val BLUR_REDUCED_HEIGHT_PX = 3

    private val solidPaint = Paint().apply { color = Color.BLACK; style = Paint.Style.FILL; isAntiAlias = false }
    private val pixelPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val blurPaint = Paint().apply { isFilterBitmap = true; isAntiAlias = false }

    fun render(source: Bitmap, masks: List<PlateMask>): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        for (mask in masks) drawMask(canvas, out, mask)
        return out
    }

    private fun drawMask(canvas: Canvas, image: Bitmap, mask: PlateMask) {
        val w = image.width
        val h = image.height
        val corners = MaskGeometry.corners(mask, w, h)
        // Sem anti-aliasing: a borda não pode ficar semitransparente sobre o caractere da placa.
        val path = Path().apply {
            moveTo(corners[0].x, corners[0].y)
            for (i in 1 until corners.size) lineTo(corners[i].x, corners[i].y)
            close()
        }
        if (mask.style == MaskStyle.SOLID) {
            canvas.drawPath(path, solidPaint)
            return
        }

        val b = MaskGeometry.bounds(mask, w, h)
        val region = Rect(
            floor(b.left).toInt().coerceIn(0, w - 1),
            floor(b.top).toInt().coerceIn(0, h - 1),
            ceil(b.right).toInt().coerceIn(1, w),
            ceil(b.bottom).toInt().coerceIn(1, h),
        )
        if (region.width() <= 0 || region.height() <= 0) return
        val crop = Bitmap.createBitmap(image, region.left, region.top, region.width(), region.height())

        val plateHeightPx = max(1f, min(mask.h * h, mask.w * w))
        val (reducedW, reducedH, paint) = when (mask.style) {
            MaskStyle.PIXELATE -> {
                val block = max(1f, plateHeightPx / PIXELATE_MAX_BLOCKS_TALL)
                Triple(cells(region.width(), block), cells(region.height(), block), pixelPaint)
            }
            else -> {
                val factor = plateHeightPx / BLUR_REDUCED_HEIGHT_PX
                Triple(cells(region.width(), factor), cells(region.height(), factor), blurPaint)
            }
        }
        val small = Bitmap.createScaledBitmap(crop, reducedW, reducedH, true)
        canvas.save()
        canvas.clipPath(path)
        canvas.drawBitmap(small, null, RectF(region), paint)
        canvas.restore()
        small.recycle()
        if (crop !== image) crop.recycle()
    }

    private fun cells(lengthPx: Int, cellPx: Float) = max(1, (lengthPx / cellPx).roundToInt())
}
