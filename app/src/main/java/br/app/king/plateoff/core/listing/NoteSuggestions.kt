package br.app.king.plateoff.core.listing

import java.util.Locale

/**
 * Sugestões de texto para um destaque na foto, tiradas do que o usuário já preencheu do veículo, priorizando o que
 * combina com o ângulo da foto (painel → quilometragem; motor → versão; demais → destaques escolhidos).
 */
object NoteSuggestions {
    fun forPhoto(angle: PhotoAngle?, v: VehicleInfo, locale: Locale = Locale.getDefault(), limit: Int = 6): List<String> {
        val mileage = v.mileage?.let { ListingFormat.number(it.toLong(), locale) + " " + v.mileageUnit }
        val version = v.version.trim().ifEmpty { null }
        val highlights = v.highlights.map { it.trim() }.filter { it.isNotEmpty() }
        val first: List<String?> = when (angle) {
            PhotoAngle.DASHBOARD -> listOf(mileage)
            PhotoAngle.ENGINE -> listOf(version)
            PhotoAngle.FRONT_LEFT, PhotoAngle.FRONT_RIGHT, PhotoAngle.FRONT, PhotoAngle.SIDE_LEFT, PhotoAngle.SIDE_RIGHT,
            PhotoAngle.REAR_LEFT, PhotoAngle.REAR_RIGHT, PhotoAngle.REAR -> listOf(version, v.year?.toString())
            else -> emptyList()
        }
        return (first.filterNotNull() + highlights + listOfNotNull(mileage, version))
            .map { it.take(PhotoNote.MAX_LENGTH) }
            .distinctBy { it.lowercase(locale) }
            .take(limit)
    }
}
