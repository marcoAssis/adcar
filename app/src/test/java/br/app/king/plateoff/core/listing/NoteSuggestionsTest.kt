package br.app.king.plateoff.core.listing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class NoteSuggestionsTest {
    private val pt = Locale.forLanguageTag("pt-BR")
    private val v = VehicleInfo(version = "1.0 Turbo", year = 2021, mileage = 38000, highlights = listOf("Câmbio automático", "Multimídia"))

    @Test
    fun angleDecidesWhatComesFirst() {
        assertEquals("38.000 km", NoteSuggestions.forPhoto(PhotoAngle.DASHBOARD, v, pt).first())
        assertEquals("1.0 Turbo", NoteSuggestions.forPhoto(PhotoAngle.ENGINE, v, pt).first())
        assertEquals("Câmbio automático", NoteSuggestions.forPhoto(PhotoAngle.REAR_SEATS, v, pt).first())
    }

    @Test
    fun noDuplicatesAndEmptyWhenNothingFilled() {
        val s = NoteSuggestions.forPhoto(PhotoAngle.ENGINE, v, pt)
        assertEquals(s.size, s.map { it.lowercase() }.toSet().size)
        assertTrue(NoteSuggestions.forPhoto(PhotoAngle.DASHBOARD, VehicleInfo(), pt).isEmpty())
        assertTrue(NoteSuggestions.forPhoto(null, v, pt).size <= 6)
    }
}
