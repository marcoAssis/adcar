package br.app.king.plateoff.core.detection

import br.app.king.plateoff.core.geometry.MaskGeometry
import br.app.king.plateoff.core.geometry.MaskSource
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.geometry.PlateMask
import java.util.UUID

object DetectionMasks {
    /** Margem extra por dimensão: cobertura completa acima de precisão visual (plano, seção 6.2). */
    const val EXPANSION = 0.12f

    /** Detecções (pixels da imagem orientada [width]×[height]) → máscaras normalizadas e expandidas. */
    fun from(plates: List<PlateDetection>, width: Int, height: Int, style: MaskStyle): List<PlateMask> = plates.map {
        MaskGeometry.expand(
            MaskGeometry.fromPixelBox(UUID.randomUUID().toString().take(8), it.box, width, height, style, MaskSource.AUTO),
            EXPANSION,
        )
    }
}
