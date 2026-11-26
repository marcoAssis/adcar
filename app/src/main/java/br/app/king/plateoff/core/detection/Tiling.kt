package br.app.king.plateoff.core.detection

import br.app.king.plateoff.core.geometry.PxRect
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Detecção em blocos para placas pequenas: além da passada na foto inteira, o detector roda em recortes com
 * sobreposição. Numa foto de 2048 px com modelo de 640 px, a passada inteira reduz a placa ~3,2×; num bloco de
 * 2×2 a redução cai para ~1,8× — placa de carro ao fundo passa a ter pixels suficientes.
 */
object TilePlan {
    /** Sobreposição entre blocos vizinhos (fração do bloco): uma placa pequena sempre cabe inteira em algum bloco. */
    const val OVERLAP = 0.2f

    /** Só vale dividir se o lado tiver pelo menos isto × a entrada do modelo (senão a passada inteira já basta). */
    const val MIN_RATIO = 1.5f

    /** No máximo [MAX_PER_SIDE] blocos por lado (custo: 1 + linhas × colunas inferências). */
    const val MAX_PER_SIDE = 2

    fun tiles(width: Int, height: Int, inputSize: Int): List<PxRect> {
        val cols = count(width, inputSize)
        val rows = count(height, inputSize)
        if (cols * rows <= 1) return emptyList()
        val tw = side(width, cols)
        val th = side(height, rows)
        val out = ArrayList<PxRect>(cols * rows)
        for (r in 0 until rows) for (c in 0 until cols) {
            val left = if (cols == 1) 0 else ((width - tw) * c / (cols - 1).toFloat()).roundToInt()
            val top = if (rows == 1) 0 else ((height - th) * r / (rows - 1).toFloat()).roundToInt()
            out += PxRect(left.toFloat(), top.toFloat(), (left + tw).toFloat(), (top + th).toFloat())
        }
        return out
    }

    private fun count(side: Int, input: Int) = if (side < input * MIN_RATIO) 1 else MAX_PER_SIDE

    /** Lado do bloco para [n] blocos cobrirem [side] com [OVERLAP] de sobreposição. */
    private fun side(side: Int, n: Int): Int = if (n == 1) side else min(side, ceil(side / (n - (n - 1) * OVERLAP)).toInt())
}

object DetectionMerge {
    /** Uma caixa com esta fração da própria área dentro de outra mais confiável é a mesma placa (cortada na borda). */
    const val CONTAINMENT = 0.6f

    /**
     * Junta detecções da foto inteira e dos blocos: NMS por IoU e também por contenção (placa cortada na borda de
     * um bloco vira uma caixa menor dentro da caixa inteira). Mantém a mais confiável e, para não encolher a
     * máscara, a estende para cobrir a caixa absorvida.
     */
    fun merge(detections: List<PlateDetection>, iouThreshold: Float): List<PlateDetection> {
        val remaining = detections.sortedByDescending { it.confidence }.toMutableList()
        val kept = ArrayList<PlateDetection>()
        while (remaining.isNotEmpty()) {
            var best = remaining.removeAt(0)
            val it = remaining.iterator()
            while (it.hasNext()) {
                val other = it.next()
                if (DetectionPostprocess.iou(best.box, other.box) >= iouThreshold || containment(other.box, best.box) >= CONTAINMENT ||
                    containment(best.box, other.box) >= CONTAINMENT
                ) {
                    best = best.copy(box = union(best.box, other.box))
                    it.remove()
                }
            }
            kept += best
        }
        return kept
    }

    /** Fração da área de [a] que está dentro de [b]. */
    fun containment(a: PxRect, b: PxRect): Float {
        val iw = max(0f, min(a.right, b.right) - max(a.left, b.left))
        val ih = max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))
        val area = a.width * a.height
        return if (area <= 0f) 0f else iw * ih / area
    }

    private fun union(a: PxRect, b: PxRect) = PxRect(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom))

    /** Caixa no sistema do bloco → sistema da foto. */
    fun offset(d: PlateDetection, tile: PxRect) =
        d.copy(box = PxRect(d.box.left + tile.left, d.box.top + tile.top, d.box.right + tile.left, d.box.bottom + tile.top))
}
