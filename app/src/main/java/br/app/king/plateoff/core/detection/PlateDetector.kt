package br.app.king.plateoff.core.detection

import android.graphics.Bitmap
import br.app.king.plateoff.core.geometry.PxRect

/** Caixa detectada em pixels da imagem orientada passada ao detector. */
data class PlateDetection(val box: PxRect, val confidence: Float)

sealed interface DetectionResult {
    /**
     * Lista vazia = inferência ok, nenhuma placa encontrada. [suspects] = candidatas abaixo do limiar (não viram
     * máscara sozinhas; pedem conferência — ver [DetectionReview]).
     */
    data class Success(val plates: List<PlateDetection>, val suspects: List<PlateDetection> = emptyList()) : DetectionResult
    /** Nenhum modelo licenciado embutido nesta build. Nunca simular detecções no lugar. */
    data object ModelUnavailable : DetectionResult
    data class Failure(val cause: Throwable) : DetectionResult
}

interface PlateDetector : AutoCloseable {
    /** Lado da entrada do modelo (para planejar blocos); 0 = sem modelo. */
    val inputSize: Int get() = 0

    suspend fun detect(image: Bitmap): DetectionResult
    override fun close() {}
}

/**
 * Detector usado enquanto o modelo licenciado não existe (plano 1.2, fase 0). Responde sempre
 * [DetectionResult.ModelUnavailable]; o editor manual continua funcionando.
 */
object UnavailablePlateDetector : PlateDetector {
    override suspend fun detect(image: Bitmap) = DetectionResult.ModelUnavailable
}
