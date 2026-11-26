package br.app.king.plateoff.core.copy

import android.content.Context
import android.content.res.Configuration
import br.app.king.plateoff.R
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.VehicleInfo
import br.app.king.plateoff.core.template.TemplateResources
import java.util.Locale

/** Gera o texto do anúncio com as frases do idioma escolhido (independente do idioma do app). */
object AdCopyResources {
    fun appLocale(context: Context): Locale = context.resources.configuration.locales[0]

    fun language(context: Context, listing: Listing): String =
        listing.adLanguage?.takeIf { it in AdLanguages.supported } ?: AdLanguages.default(appLocale(context))

    fun generate(context: Context, vehicle: VehicleInfo, language: String): AdCopy {
        val locale = AdLanguages.locale(language, appLocale(context))
        val config = Configuration(context.resources.configuration).apply { setLocale(locale) }
        val r = context.createConfigurationContext(config).resources
        val strings = CopyStrings(
            typeName = r.getString(TemplateResources.typeNameRes(vehicle.type)),
            forSale = r.getString(R.string.copy_for_sale),
            price = r.getString(R.string.copy_price),
            year = r.getString(R.string.copy_year),
            mileage = r.getString(R.string.copy_mileage),
            city = r.getString(R.string.copy_city),
            contact = r.getString(R.string.copy_contact),
            highlights = r.getString(R.string.copy_highlights),
        )
        return AdCopyGenerator.generate(vehicle, strings, locale)
    }

    /** O texto que o usuário vê na tela de texto: edições dele, ou o gerado dos dados atuais. */
    fun current(context: Context, listing: Listing): AdCopy {
        val generated = generate(context, listing.vehicle, language(context, listing))
        return AdCopy(listing.adTitle ?: generated.title, listing.adBody ?: generated.body)
    }
}
