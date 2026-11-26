package br.app.king.plateoff.feature.details

import br.app.king.plateoff.core.listing.VehicleInfo
import br.app.king.plateoff.core.listing.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsFormTest {
    @Test
    fun convertsDigitsAndTrimsText() {
        val v = DetailsForm(
            type = VehicleType.TRUCK, make = "  Volvo ", model = "FH 540", year = "2019", mileage = "350000",
            mileageUnit = "km", price = "489000", currency = "BRL", city = " Curitiba ",
            highlights = listOf("Baú", " Baú", "", "Aceita troca"),
        ).toVehicle()
        assertEquals(VehicleType.TRUCK, v.type)
        assertEquals("Volvo", v.make)
        assertEquals(2019, v.year)
        assertEquals(350000, v.mileage)
        assertEquals(489000L, v.price)
        assertEquals("Curitiba", v.city)
        assertEquals(listOf("Baú", "Aceita troca"), v.highlights)
        assertEquals("Volvo FH 540 2019", v.title)
    }

    @Test
    fun invalidOrEmptyValuesBecomeNull() {
        val f = DetailsForm(year = "1850", price = "0", mileage = "")
        val v = f.toVehicle()
        assertNull(v.year)
        assertNull(v.price)
        assertNull(v.mileage)
        assertTrue(f.yearError)
        assertFalse(f.priceValid)
        assertFalse(DetailsForm(year = "20").yearError) // ainda digitando
    }

    @Test
    fun roundTripFromSavedVehicle() {
        val saved = VehicleInfo(type = VehicleType.MOTORCYCLE, make = "Yamaha", model = "Fazer 250", year = 2021, mileage = 15000, mileageUnit = "mi", price = 21500, currency = "USD", highlights = listOf("ABS"))
        assertEquals(saved, DetailsForm.from(saved).toVehicle())
    }
}
