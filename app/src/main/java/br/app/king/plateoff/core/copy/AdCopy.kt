package br.app.king.plateoff.core.copy

import br.app.king.plateoff.core.listing.ListingFormat
import br.app.king.plateoff.core.listing.VehicleInfo
import java.util.Locale

/**
 * Frases traduzidas usadas no texto do anúncio, já no idioma escolhido para o texto (que pode diferir do idioma
 * do app: quem vende para outro país gera o texto na língua do comprador). Formatos com `%1$s`.
 */
data class CopyStrings(
    val typeName: String,
    /** "%1$s à venda" — título quando marca/modelo não foram preenchidos. */
    val forSale: String,
    val price: String,
    val year: String,
    val mileage: String,
    val city: String,
    val contact: String,
    /** Cabeçalho da lista de destaques ("Destaques:"). */
    val highlights: String,
)

/** Texto do anúncio em duas partes, como os marketplaces pedem: título e descrição. */
data class AdCopy(val title: String, val body: String) {
    /** Título + descrição, para colar em redes sociais/mensageiros, que têm um campo só. */
    val full get() = listOf(title.trim(), body.trim()).filter { it.isNotEmpty() }.joinToString("\n\n")
}

object AdCopyGenerator {
    /**
     * Gera o texto só com o que foi preenchido: nenhuma linha vazia ou "Ano: —". Moeda e números no formato
     * de [locale]. Destaques e observações entram como o usuário digitou (não há tradução automática).
     */
    fun generate(v: VehicleInfo, s: CopyStrings, locale: Locale): AdCopy {
        val title = v.title.ifBlank { s.forSale.format(locale, s.typeName) }
        val facts = listOfNotNull(
            v.price?.let { s.price.format(locale, ListingFormat.price(it, v.currency, locale)) },
            v.year?.let { s.year.format(locale, it.toString()) },
            v.mileage?.let { s.mileage.format(locale, ListingFormat.number(it.toLong(), locale) + " " + v.mileageUnit) },
            v.location.takeIf { it.isNotEmpty() }?.let { s.city.format(locale, it) },
        )
        val highlights = v.highlights.map { it.trim() }.filter { it.isNotEmpty() }
        val sections = listOfNotNull(
            facts.joinToString("\n").takeIf { it.isNotEmpty() },
            highlights.takeIf { it.isNotEmpty() }?.let { h -> (listOf(s.highlights) + h.map { "• $it" }).joinToString("\n") },
            v.notes.trim().takeIf { it.isNotEmpty() },
            v.contact.trim().takeIf { it.isNotEmpty() }?.let { s.contact.format(locale, it) },
        )
        return AdCopy(title, sections.joinToString("\n\n"))
    }
}

/** Idiomas em que o texto do anúncio pode ser gerado (os de lançamento). */
object AdLanguages {
    val supported = listOf("pt", "en", "es")

    /** Idioma inicial do texto: o do app, se suportado; senão inglês. */
    fun default(appLocale: Locale): String = appLocale.language.takeIf { it in supported } ?: "en"

    /**
     * Locale para formatar moeda/números no idioma [language]. Mantém o país do app quando o idioma coincide
     * (pt-PT continua pt-PT); senão usa o país mais comum do idioma no nosso mercado.
     */
    fun locale(language: String, appLocale: Locale): Locale = when {
        appLocale.language == language && appLocale.country.isNotEmpty() -> appLocale
        language == "pt" -> Locale.forLanguageTag("pt-BR")
        language == "es" -> Locale.forLanguageTag("es-419")
        else -> Locale.forLanguageTag("en-US")
    }

    /** Nome do idioma nele mesmo ("Português", "English", "Español"). */
    fun displayName(language: String): String {
        val l = Locale.forLanguageTag(language)
        return l.getDisplayLanguage(l).replaceFirstChar { it.titlecase(l) }
    }
}
