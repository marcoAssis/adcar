package br.app.king.plateoff.core.image

/** Posição da etiqueta de um destaque (conta pura, testável sem Android). */
object NoteLayout {
    /**
     * Retângulo (left, top, right, bottom) da etiqueta [lw]×[lh] para o ponto ([px], [py]) numa imagem [w]×[h]:
     * prefere acima e à direita; troca de lado quando não cabe; nunca sai da imagem nem cobre o ponto.
     */
    fun label(px: Float, py: Float, lw: Float, lh: Float, w: Float, h: Float, gap: Float, margin: Float): FloatArray {
        val right = px + gap + lw <= w - margin
        val above = py - gap - lh >= margin
        var left = if (right) px + gap else px - gap - lw
        var top = if (above) py - gap - lh else py + gap
        left = left.coerceIn(margin, maxOf(margin, w - margin - lw))
        top = top.coerceIn(margin, maxOf(margin, h - margin - lh))
        // Se o ajuste às bordas fez a etiqueta cobrir o ponto, empurra na vertical para o outro lado.
        if (px in left..(left + lw) && py in top..(top + lh)) {
            top = if (above) py + gap else py - gap - lh
            top = top.coerceIn(margin, maxOf(margin, h - margin - lh))
        }
        return floatArrayOf(left, top, left + lw, top + lh)
    }
}
