package br.app.king.plateoff.core.geometry

/**
 * Orientação EXIF (1–8) traduzida para rotação horária seguida de espelhamento horizontal, nessa ordem.
 * Valores fora da faixa são tratados como "normal".
 */
data class ExifTransform(val rotationDegrees: Int, val flipHorizontal: Boolean) {
    val swapsDimensions get() = rotationDegrees == 90 || rotationDegrees == 270

    companion object {
        fun fromOrientation(orientation: Int) = when (orientation) {
            2 -> ExifTransform(0, true)      // FLIP_HORIZONTAL
            3 -> ExifTransform(180, false)   // ROTATE_180
            4 -> ExifTransform(180, true)    // FLIP_VERTICAL = flip + 180
            5 -> ExifTransform(90, true)     // TRANSPOSE = flip + 90
            6 -> ExifTransform(90, false)    // ROTATE_90
            7 -> ExifTransform(270, true)    // TRANSVERSE = flip + 270
            8 -> ExifTransform(270, false)   // ROTATE_270
            else -> ExifTransform(0, false)
        }
    }
}
