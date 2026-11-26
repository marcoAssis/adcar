package br.app.king.plateoff.core.detection

import android.content.Context
import android.graphics.Bitmap

object PlateDetectors {
    /**
     * Detector LiteRT quando o modelo licenciado está empacotado em assets/models; caso contrário
     * [UnavailablePlateDetector]. Falha ao carregar um modelo presente vira [DetectionResult.Failure]: o usuário
     * é avisado e o editor manual continua.
     */
    fun create(context: Context): PlateDetector {
        val hasModel = runCatching { context.assets.list("models")?.contains("plate_detector.tflite") == true }.getOrDefault(false)
        if (!hasModel) return UnavailablePlateDetector
        return try {
            LiteRtPlateDetector(
                LiteRtPlateDetector.mapAsset(context, LiteRtPlateDetector.MODEL_ASSET),
                DetectorConfig.parse(LiteRtPlateDetector.readAssetText(context, LiteRtPlateDetector.CONFIG_ASSET)),
            )
        } catch (e: Throwable) {
            FailedPlateDetector(e)
        }
    }
}

private class FailedPlateDetector(private val cause: Throwable) : PlateDetector {
    override suspend fun detect(image: Bitmap) = DetectionResult.Failure(cause)
}
