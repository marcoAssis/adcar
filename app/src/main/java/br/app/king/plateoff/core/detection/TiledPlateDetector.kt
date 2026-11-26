package br.app.king.plateoff.core.detection

import android.graphics.Bitmap

/**
 * Passada na foto inteira + passadas em blocos ([TilePlan]) para placas pequenas, juntando tudo com
 * [DetectionMerge]. Foto pequena (ou modelo sem tamanho conhecido) = só a passada inteira.
 * Se um bloco falhar, vale o que já foi detectado: perder um bloco é melhor que perder a foto.
 */
class TiledPlateDetector(private val inner: PlateDetector, private val nmsIou: Float) : PlateDetector {

    override val inputSize get() = inner.inputSize

    override suspend fun detect(image: Bitmap): DetectionResult {
        val full = inner.detect(image)
        if (full !is DetectionResult.Success) return full
        val tiles = TilePlan.tiles(image.width, image.height, inner.inputSize)
        if (tiles.isEmpty()) return full
        val plates = ArrayList(full.plates)
        val suspects = ArrayList(full.suspects)
        for (t in tiles) {
            val crop = Bitmap.createBitmap(image, t.left.toInt(), t.top.toInt(), t.width.toInt(), t.height.toInt())
            val r = try { inner.detect(crop) } finally { if (crop !== image) crop.recycle() }
            if (r !is DetectionResult.Success) continue
            r.plates.mapTo(plates) { DetectionMerge.offset(it, t) }
            r.suspects.mapTo(suspects) { DetectionMerge.offset(it, t) }
        }
        val merged = DetectionMerge.merge(plates, nmsIou)
        return DetectionResult.Success(merged, DetectionReview.freeSuspects(merged, DetectionMerge.merge(suspects, nmsIou)))
    }

    override fun close() = inner.close()
}
