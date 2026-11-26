package br.app.king.plateoff.core.listing

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object ListingFormat {
    /** Preço na moeda do anúncio, no formato do idioma do usuário, sem centavos (ex.: "R$ 18.900"). */
    fun price(value: Long, currencyCode: String, locale: Locale = Locale.getDefault()): String {
        val f = NumberFormat.getCurrencyInstance(locale)
        val currency = runCatching { Currency.getInstance(currencyCode) }.getOrNull()
        if (currency != null) {
            f.currency = currency
            // Moeda estrangeira ao idioma costuma sair como código ("BRL54,900" em es-419): usa o símbolo do país dela.
            if (f is DecimalFormat && currency.getSymbol(locale) == currency.currencyCode) {
                nativeSymbol(currency)?.let { s -> f.decimalFormatSymbols = f.decimalFormatSymbols.apply { currencySymbol = s } }
            }
        }
        f.maximumFractionDigits = 0
        f.minimumFractionDigits = 0
        return f.format(value)
    }

    fun number(value: Long, locale: Locale = Locale.getDefault()): String = NumberFormat.getIntegerInstance(locale).format(value)

    /** Moeda padrão para um anúncio novo: a do país do aparelho (fallback BRL, mercado de validação). */
    fun defaultCurrency(locale: Locale = Locale.getDefault()): String =
        runCatching { Currency.getInstance(locale).currencyCode }.getOrNull() ?: "BRL"

    private val symbols = ConcurrentHashMap<String, String>()

    /** Símbolo da moeda no país que a usa (BRL → "R$"); null se nem lá houver símbolo próprio. */
    private fun nativeSymbol(c: Currency): String? = symbols.getOrPut(c.currencyCode) {
        Locale.getAvailableLocales().asSequence()
            .filter { it.country.length == 2 && runCatching { Currency.getInstance(it) }.getOrNull() == c }
            .map { c.getSymbol(it) }
            .firstOrNull { it != c.currencyCode } ?: ""
    }.ifEmpty { null }
}
