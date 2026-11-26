package br.app.king.plateoff.core.geometry

enum class MaskStyle { SOLID, PIXELATE, BLUR }

enum class MaskSource { AUTO, MANUAL }

/**
 * Máscara sobre a imagem JÁ orientada (EXIF aplicado).
 *
 * Centro ([cx], [cy]) e tamanho ([w] relativo à largura, [h] relativo à altura) são normalizados para servir a
 * qualquer resolução de saída com a mesma proporção. A rotação é aplicada no espaço de pixels, em torno do centro:
 * girar no espaço normalizado distorceria a máscara em imagens não quadradas.
 */
data class PlateMask(
    val id: String,
    val cx: Float,
    val cy: Float,
    val w: Float,
    val h: Float,
    val rotationDegrees: Float = 0f,
    val style: MaskStyle = MaskStyle.SOLID,
    val source: MaskSource = MaskSource.MANUAL,
)

/** Ponto em pixels da imagem. */
data class PxPoint(val x: Float, val y: Float)

/** Retângulo alinhado aos eixos em pixels da imagem. */
data class PxRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
}
