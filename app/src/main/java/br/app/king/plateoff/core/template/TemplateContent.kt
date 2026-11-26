package br.app.king.plateoff.core.template

import android.graphics.Bitmap
import br.app.king.plateoff.core.listing.ListingFormat
import br.app.king.plateoff.core.listing.VehicleInfo
import br.app.king.plateoff.core.listing.VehicleInput
import java.util.Locale

/** Rótulos traduzidos usados dentro das imagens. */
data class TemplateLabels(
    val typeName: String,
    val year: String,
    val mileage: String,
    val city: String,
    val contact: String,
)

/** Textos já formatados para os templates (sem lógica de formatação dentro do desenho). */
data class TemplateText(
    val title: String,
    val price: String,
    val year: String?,
    val mileage: String?,
    val city: String?,
    val contact: String?,
    val highlights: List<String>,
    val labels: TemplateLabels,
) {
    /** "2022 · 12.000 km · Campinas" — só o que foi preenchido. */
    val facts get() = listOfNotNull(year, mileage, city)

    companion object {
        fun from(v: VehicleInfo, labels: TemplateLabels, locale: Locale = Locale.getDefault()) = TemplateText(
            title = v.title.ifBlank { labels.typeName },
            price = v.price?.let { ListingFormat.price(it, v.currency, locale) }.orEmpty(),
            year = v.year?.toString(),
            mileage = v.mileage?.let { VehicleInput.group(it.toString(), locale) + " " + v.mileageUnit },
            city = v.location.ifBlank { null },
            contact = v.contact.ifBlank { null },
            highlights = v.highlights,
            labels = labels,
        )
    }
}

/**
 * Tudo que um template precisa. [photos] são SEMPRE fotos com as máscaras de placa já aplicadas
 * (ver TemplatePhotos): os templates nunca recebem a foto original.
 */
class TemplateContent(val text: TemplateText, val photos: List<Bitmap>, val accent: Int) {
    fun photo(i: Int): Bitmap? = photos.getOrNull(i)
}
