package br.app.king.plateoff.core.listing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ListingFormatTest {
    private fun clean(s: String) = s.replace(' ', ' ').replace(' ', ' ')

    @Test
    fun priceUsesLocaleFormatWithoutCents() {
        assertEquals("R$ 18.900", clean(ListingFormat.price(18900, "BRL", Locale.forLanguageTag("pt-BR"))))
        assertEquals("$18,900", ListingFormat.price(18900, "USD", Locale.US))
        val mx = clean(ListingFormat.price(250000, "MXN", Locale.forLanguageTag("es-MX")))
        assertTrue(mx, mx.contains("250,000"))
    }

    @Test
    fun defaultCurrencyFollowsCountry() {
        assertEquals("BRL", ListingFormat.defaultCurrency(Locale.forLanguageTag("pt-BR")))
        assertEquals("MXN", ListingFormat.defaultCurrency(Locale.forLanguageTag("es-MX")))
        assertEquals("BRL", ListingFormat.defaultCurrency(Locale.forLanguageTag("pt"))) // sem país
    }

    @Test
    fun foreignCurrencyUsesNativeSymbolNotCode() {
        val es = clean(ListingFormat.price(54900, "BRL", Locale.forLanguageTag("es-419")))
        assertTrue(es, es.contains("R$") && !es.contains("BRL"))
        val en = clean(ListingFormat.price(54900, "BRL", Locale.US))
        assertTrue(en, en.contains("R$") && !en.contains("BRL"))
    }
}
