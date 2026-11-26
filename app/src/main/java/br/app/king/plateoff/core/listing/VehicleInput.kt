package br.app.king.plateoff.core.listing

import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale

/** Regras de entrada do formulário do veículo (puras, testáveis). */
object VehicleInput {
    const val MIN_YEAR = 1900
    private const val MAX_PRICE_DIGITS = 12
    private const val MAX_MILEAGE_DIGITS = 7

    fun maxYear(now: Calendar = Calendar.getInstance()) = now.get(Calendar.YEAR) + 1

    fun priceDigits(input: String) = digits(input, MAX_PRICE_DIGITS)

    fun mileageDigits(input: String) = digits(input, MAX_MILEAGE_DIGITS)

    fun yearDigits(input: String) = digits(input, 4)

    /** Ano válido (4 dígitos entre [MIN_YEAR] e o próximo ano) ou null. */
    fun parseYear(digits: String, now: Calendar = Calendar.getInstance()): Int? =
        digits.takeIf { it.length == 4 }?.toIntOrNull()?.takeIf { it in MIN_YEAR..maxYear(now) }

    /** Agrupa milhares com o separador do idioma: "18900" → "18.900" (pt) / "18,900" (en). */
    fun group(digits: String, locale: Locale = Locale.getDefault()): String {
        if (digits.isEmpty()) return ""
        val sep = DecimalFormatSymbols.getInstance(locale).groupingSeparator
        val clean = digits.trimStart('0').ifEmpty { "0" }
        return clean.reversed().chunked(3).joinToString(sep.toString()).reversed()
    }

    /** Milhas nos países que usam (EUA, Reino Unido, Libéria, Mianmar); km no resto. */
    fun defaultDistanceUnit(locale: Locale = Locale.getDefault()) =
        if (locale.country.uppercase() in setOf("US", "GB", "LR", "MM")) "mi" else "km"

    /** Moedas oferecidas no seletor: mercados do plano + as mais comuns. A do aparelho entra se faltar. */
    fun currencyChoices(current: String): List<String> =
        (listOf("BRL", "USD", "EUR", "MXN", "ARS", "CLP", "COP", "PEN", "UYU", "PYG", "BOB", "GBP", "INR", "IDR", "TRY", "VND") + current).distinct()

    private fun digits(input: String, max: Int) = input.filter { it in '0'..'9' }.take(max)
}
