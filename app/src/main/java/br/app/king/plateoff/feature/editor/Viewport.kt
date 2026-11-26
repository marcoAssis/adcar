package br.app.king.plateoff.feature.editor

import br.app.king.plateoff.core.geometry.PxPoint
import kotlin.math.min

/**
 * Transformação imagem ↔ tela: encaixe (fit) na área + zoom/pan do usuário, combinados numa escala e num offset.
 * Desenho e toque usam a mesma instância, então as máscaras nunca se deslocam em relação à foto com zoom.
 */
internal data class Fit(val scale: Float, val offsetX: Float, val offsetY: Float, val imageWidth: Int, val imageHeight: Int) {
    fun toImage(x: Float, y: Float) = PxPoint((x - offsetX) / scale, (y - offsetY) / scale)
    fun toScreen(p: PxPoint) = PxPoint(p.x * scale + offsetX, p.y * scale + offsetY)
}

/** Zoom (1 = imagem inteira) e translação em pixels de tela. */
internal data class Viewport(val zoom: Float = 1f, val tx: Float = 0f, val ty: Float = 0f) {

    fun fit(boxW: Int, boxH: Int, imageW: Int, imageH: Int): Fit {
        val s = min(boxW.toFloat() / imageW, boxH.toFloat() / imageH)
        val ox = (boxW - imageW * s) / 2f
        val oy = (boxH - imageH * s) / 2f
        return Fit(s * zoom, ox * zoom + tx, oy * zoom + ty, imageW, imageH)
    }

    /** Aplica zoom em torno de ([cx], [cy]) e um pan, e limita para a foto não sair da área. */
    fun transformed(
        zoomFactor: Float, cx: Float, cy: Float, panX: Float, panY: Float,
        boxW: Int, boxH: Int, imageW: Int, imageH: Int,
    ): Viewport {
        val z = (zoom * zoomFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val k = z / zoom
        return Viewport(z, cx - (cx - tx) * k + panX, cy - (cy - ty) * k + panY).clamped(boxW, boxH, imageW, imageH)
    }

    /** Foto menor que a área: centraliza. Maior: não deixa aparecer faixa vazia além da borda. */
    fun clamped(boxW: Int, boxH: Int, imageW: Int, imageH: Int): Viewport {
        val base = Viewport(zoom, 0f, 0f).fit(boxW, boxH, imageW, imageH)
        val contentW = imageW * base.scale
        val contentH = imageH * base.scale
        fun axis(t: Float, baseOffset: Float, content: Float, box: Int): Float =
            if (content <= box) (box - content) / 2f - baseOffset
            else t.coerceIn(box - content - baseOffset, -baseOffset)
        return copy(tx = axis(tx, base.offsetX, contentW, boxW), ty = axis(ty, base.offsetY, contentH, boxH))
    }

    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 8f
        const val DOUBLE_TAP_ZOOM = 2.5f
    }
}
