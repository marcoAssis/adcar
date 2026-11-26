package br.app.king.plateoff.core.detection

import br.app.king.plateoff.core.geometry.Letterbox
import kotlin.math.floor

/**
 * Letterbox + redimensionamento bilinear com a mesma convenção de `cv2.resize(..., INTER_LINEAR)`, usado no treino
 * e na avaliação (centro do pixel em +0,5, borda replicada, sem antialiasing). Feito à mão para não depender do
 * filtro do Skia, que muda o resultado e, com ele, as caixas em placas pequenas.
 */
object LetterboxResampler {

    /** Pixels ARGB da origem → RGB float 0–255 em [out] (target × target × 3), fundo [Letterbox.PAD_VALUE]. */
    fun fill(src: IntArray, srcW: Int, srcH: Int, lb: Letterbox, out: FloatArray) {
        val t = lb.target
        require(out.size == t * t * 3) { "buffer de entrada com tamanho errado" }
        out.fill(Letterbox.PAD_VALUE.toFloat())
        val resized = resize(src, srcW, srcH, lb.scaledWidth, lb.scaledHeight)
        for (y in 0 until lb.scaledHeight) {
            var o = ((y + lb.padY) * t + lb.padX) * 3
            var i = y * lb.scaledWidth
            repeat(lb.scaledWidth) {
                val p = resized[i++]
                out[o++] = ((p shr 16) and 0xFF).toFloat()
                out[o++] = ((p shr 8) and 0xFF).toFloat()
                out[o++] = (p and 0xFF).toFloat()
            }
        }
    }

    /** Bilinear estilo OpenCV. Entrada e saída em ARGB (alfa descartado, saída opaca). */
    fun resize(src: IntArray, srcW: Int, srcH: Int, dstW: Int, dstH: Int): IntArray {
        require(src.size >= srcW * srcH && dstW > 0 && dstH > 0)
        val x0 = IntArray(dstW)
        val x1 = IntArray(dstW)
        val wx = FloatArray(dstW)
        val sx = srcW.toDouble() / dstW
        for (x in 0 until dstW) {
            val (i, f) = coord(x, sx, srcW)
            x0[x] = i; x1[x] = minOf(i + 1, srcW - 1); wx[x] = f
        }
        val sy = srcH.toDouble() / dstH
        val out = IntArray(dstW * dstH)
        for (y in 0 until dstH) {
            val (yi, fy) = coord(y, sy, srcH)
            val r0 = yi * srcW
            val r1 = minOf(yi + 1, srcH - 1) * srcW
            for (x in 0 until dstW) {
                val fx = wx[x]
                val a = src[r0 + x0[x]]; val b = src[r0 + x1[x]]
                val c = src[r1 + x0[x]]; val d = src[r1 + x1[x]]
                out[y * dstW + x] = (0xFF shl 24) or
                    (lerp(a, b, c, d, 16, fx, fy) shl 16) or
                    (lerp(a, b, c, d, 8, fx, fy) shl 8) or
                    lerp(a, b, c, d, 0, fx, fy)
            }
        }
        return out
    }

    /** Coordenada de origem e peso, como em cv2 (borda: peso 0 e índice limitado). */
    private fun coord(dst: Int, scale: Double, size: Int): Pair<Int, Float> {
        val f = (dst + 0.5) * scale - 0.5
        var i = floor(f).toInt()
        var w = (f - i).toFloat()
        if (i < 0) { i = 0; w = 0f }
        if (i >= size - 1) { i = size - 1; w = 0f }
        return i to w
    }

    private fun lerp(a: Int, b: Int, c: Int, d: Int, shift: Int, fx: Float, fy: Float): Int {
        val top = ((a shr shift) and 0xFF) * (1 - fx) + ((b shr shift) and 0xFF) * fx
        val bottom = ((c shr shift) and 0xFF) * (1 - fx) + ((d shr shift) and 0xFF) * fx
        return (top * (1 - fy) + bottom * fy + 0.5f).toInt().coerceIn(0, 255)
    }
}
