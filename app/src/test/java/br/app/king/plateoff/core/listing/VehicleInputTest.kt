package br.app.king.plateoff.core.listing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class VehicleInputTest {
    private val nov2026 = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 26) }

    @Test
    fun digitsAreFilteredAndCapped() {
        assertEquals("18900", VehicleInput.priceDigits("R$ 18.900"))
        assertEquals("1234567", VehicleInput.mileageDigits("12345678 km"))
        assertEquals("2022", VehicleInput.yearDigits("2022a5"))
    }

    @Test
    fun groupingFollowsLocale() {
        assertEquals("18.900", VehicleInput.group("18900", Locale.forLanguageTag("pt-BR")))
        assertEquals("18,900", VehicleInput.group("18900", Locale.US))
        assertEquals("1.250.000", VehicleInput.group("1250000", Locale.forLanguageTag("es-ES")))
        assertEquals("900", VehicleInput.group("00900", Locale.US))
        assertEquals("0", VehicleInput.group("000", Locale.US))
        assertEquals("", VehicleInput.group("", Locale.US))
    }

    @Test
    fun yearValidation() {
        assertEquals(2022, VehicleInput.parseYear("2022", nov2026))
        assertEquals(2027, VehicleInput.parseYear("2027", nov2026)) // modelo do ano seguinte
        assertNull(VehicleInput.parseYear("2028", nov2026))
        assertNull(VehicleInput.parseYear("1899", nov2026))
        assertNull(VehicleInput.parseYear("202", nov2026))
    }

    @Test
    fun distanceUnitAndCurrencies() {
        assertEquals("mi", VehicleInput.defaultDistanceUnit(Locale.US))
        assertEquals("mi", VehicleInput.defaultDistanceUnit(Locale.UK))
        assertEquals("km", VehicleInput.defaultDistanceUnit(Locale.forLanguageTag("pt-BR")))
        assertEquals("km", VehicleInput.defaultDistanceUnit(Locale.forLanguageTag("es-MX")))
        assertTrue("CHF" in VehicleInput.currencyChoices("CHF"))
        assertEquals(VehicleInput.currencyChoices("BRL").size, VehicleInput.currencyChoices("BRL").distinct().size)
    }
}
