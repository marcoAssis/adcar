package br.app.king.plateoff.core.detection

import br.app.king.plateoff.core.geometry.Letterbox
import br.app.king.plateoff.core.geometry.PxRect
import kotlin.math.max
import kotlin.math.min

/**
 * Saída do modelo [N, 5] = (cx, cy, w, h, score) em pixels do tensor → caixas na imagem de origem.
 * Espelha ml/plateoff_ml/metrics.py::postprocess (filtro por score, NMS guloso, desfaz letterbox, clamp).
 */
object DetectionPostprocess {

    const val FIELDS = 5

    fun decode(output: FloatArray, letterbox: Letterbox, confThreshold: Float, nmsIou: Float): List<PlateDetection> {
        require(output.size % FIELDS == 0) { "saída com tamanho inválido: ${output.size}" }
        val candidates = ArrayList<PlateDetection>()
        var i = 0
        while (i < output.size) {
            val score = output[i + 4]
            if (score >= confThreshold && score.isFinite()) {
                val cx = output[i]
                val cy = output[i + 1]
                val hw = output[i + 2] / 2f
                val hh = output[i + 3] / 2f
                candidates += PlateDetection(PxRect(cx - hw, cy - hh, cx + hw, cy + hh), score)
            }
            i += FIELDS
        }
        return nms(candidates, nmsIou).mapNotNull { d ->
            val box = letterbox.toSource(d.box)
            if (box.width >= 1f && box.height >= 1f) d.copy(box = box) else null
        }
    }

    fun nms(detections: List<PlateDetection>, iouThreshold: Float): List<PlateDetection> {
        val remaining = detections.sortedByDescending { it.confidence }.toMutableList()
        val kept = ArrayList<PlateDetection>()
        while (remaining.isNotEmpty()) {
            val best = remaining.removeAt(0)
            kept += best
            remaining.removeAll { iou(best.box, it.box) >= iouThreshold }
        }
        return kept
    }

    fun iou(a: PxRect, b: PxRect): Float {
        val iw = max(0f, min(a.right, b.right) - max(a.left, b.left))
        val ih = max(0f, min(a.bottom, b.bottom) - max(a.top, b.top))
        val inter = iw * ih
        val union = a.width * a.height + b.width * b.height - inter
        return if (union <= 0f) 0f else inter / union
    }
}
