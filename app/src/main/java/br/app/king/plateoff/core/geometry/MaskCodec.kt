package br.app.king.plateoff.core.geometry

/**
 * Serialização compacta das máscaras para o SavedStateHandle (sobrevive à morte do processo).
 * Formato por máscara: id,cx,cy,w,h,rot,STYLE,SOURCE — separadas por ';'.
 */
object MaskCodec {
    fun encode(masks: List<PlateMask>): String = masks.joinToString(";") {
        listOf(it.id, it.cx, it.cy, it.w, it.h, it.rotationDegrees, it.style.name, it.source.name).joinToString(",")
    }

    fun decode(text: String?): List<PlateMask> {
        if (text.isNullOrBlank()) return emptyList()
        return text.split(';').mapNotNull { item ->
            val p = item.split(',')
            if (p.size != 8) return@mapNotNull null
            runCatching {
                PlateMask(
                    id = p[0],
                    cx = p[1].toFloat(), cy = p[2].toFloat(), w = p[3].toFloat(), h = p[4].toFloat(),
                    rotationDegrees = p[5].toFloat(),
                    style = MaskStyle.valueOf(p[6]),
                    source = MaskSource.valueOf(p[7]),
                )
            }.getOrNull()
        }
    }
}
