package br.app.king.plateoff.core.detection

import br.app.king.plateoff.core.listing.PhotoAngle

/** Por que uma foto precisa de conferência humana mesmo depois da detecção automática. */
enum class PhotoCheck {
    /** O modelo viu algo parecido com placa, mas abaixo do limiar: não ocultou sozinho. */
    POSSIBLE_PLATE,
    /** Foto externa de frente/traseira sem nenhuma placa detectada: provável placa perdida. */
    NO_PLATE_EXTERIOR,
    /** Placa ocultada com confiança baixa: a máscara pode não cobrir tudo. */
    LOW_CONFIDENCE,
}

/**
 * Decide se a detecção precisa ser conferida. Erro do modelo nunca pode passar calado: a promessa é privacidade.
 * Ordem de prioridade: possível placa > nenhuma placa em foto externa > confiança baixa.
 */
object DetectionReview {
    /** Abaixo disto uma placa detectada (já ocultada) pede conferência. */
    const val LOW_CONFIDENCE = 0.5f

    /** Candidatas abaixo do limiar do modelo, mas acima de limiar × [SUSPECT_FACTOR], viram "possível placa". */
    const val SUSPECT_FACTOR = 0.5f

    /** Ângulos em que a placa costuma aparecer. */
    private val plateAngles = setOf(
        PhotoAngle.FRONT_LEFT, PhotoAngle.FRONT_RIGHT, PhotoAngle.REAR_LEFT, PhotoAngle.REAR_RIGHT, PhotoAngle.FRONT, PhotoAngle.REAR,
    )

    fun check(plates: List<PlateDetection>, suspects: List<PlateDetection>, angle: PhotoAngle?): PhotoCheck? = when {
        suspects.isNotEmpty() -> PhotoCheck.POSSIBLE_PLATE
        plates.isEmpty() && angle in plateAngles -> PhotoCheck.NO_PLATE_EXTERIOR
        plates.any { it.confidence < LOW_CONFIDENCE } -> PhotoCheck.LOW_CONFIDENCE
        else -> null
    }

    /** Candidatas que não coincidem com nenhuma placa já detectada (a mesma placa não conta duas vezes). */
    fun freeSuspects(plates: List<PlateDetection>, candidates: List<PlateDetection>): List<PlateDetection> =
        candidates.filter { s ->
            plates.none { p ->
                DetectionPostprocess.iou(p.box, s.box) > 0.1f || DetectionMerge.containment(s.box, p.box) > 0.3f
            }
        }
}
