package br.app.king.plateoff.core.geometry

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Letterbox: encaixa uma imagem [sourceWidth]×[sourceHeight] num tensor quadrado [target] preservando proporção.
 *
 * Mesma convenção do treino (ml/plateoff_ml/data.py::letterbox): tamanho arredondado meio para cima, offset inteiro
 * `floor((target − tamanho) / 2)`, fundo 114. Qualquer divergência desloca as caixas do detector.
 */
data class Letterbox(
    val sourceWidth: Int,
    val sourceHeight: Int,
    val target: Int,
    val scale: Float,
    val scaledWidth: Int,
    val scaledHeight: Int,
    val padX: Int,
    val padY: Int,
) {
    /** Caixa em pixels do tensor → pixels da imagem de origem, limitada às bordas. */
    fun toSource(box: PxRect) = PxRect(
        left = ((box.left - padX) / scale).coerceIn(0f, sourceWidth.toFloat()),
        top = ((box.top - padY) / scale).coerceIn(0f, sourceHeight.toFloat()),
        right = ((box.right - padX) / scale).coerceIn(0f, sourceWidth.toFloat()),
        bottom = ((box.bottom - padY) / scale).coerceIn(0f, sourceHeight.toFloat()),
    )

    companion object {
        const val PAD_VALUE = 114

        fun compute(sourceWidth: Int, sourceHeight: Int, target: Int): Letterbox {
            require(sourceWidth > 0 && sourceHeight > 0 && target > 0)
            val scale = min(target.toFloat() / sourceWidth, target.toFloat() / sourceHeight)
            val w = (sourceWidth * scale).roundToInt().coerceIn(1, target)
            val h = (sourceHeight * scale).roundToInt().coerceIn(1, target)
            return Letterbox(sourceWidth, sourceHeight, target, scale, w, h, (target - w) / 2, (target - h) / 2)
        }
    }
}
