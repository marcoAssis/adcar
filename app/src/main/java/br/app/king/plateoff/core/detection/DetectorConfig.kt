package br.app.king.plateoff.core.detection

import org.json.JSONObject

/** Thresholds recomendados, lidos do .json gerado por ml/scripts/export_tflite.py. */
data class DetectorConfig(val confThreshold: Float = 0.35f, val nmsIou: Float = 0.45f, val sha256: String? = null) {
    companion object {
        fun parse(json: String?): DetectorConfig {
            if (json.isNullOrBlank()) return DetectorConfig()
            return runCatching {
                val root = JSONObject(json)
                val rec = root.optJSONObject("recommended")
                DetectorConfig(
                    confThreshold = rec?.optDouble("conf", 0.35)?.toFloat() ?: 0.35f,
                    nmsIou = rec?.optDouble("nms_iou", 0.45)?.toFloat() ?: 0.45f,
                    sha256 = root.optString("sha256").ifBlank { null },
                )
            }.getOrDefault(DetectorConfig())
        }
    }
}
