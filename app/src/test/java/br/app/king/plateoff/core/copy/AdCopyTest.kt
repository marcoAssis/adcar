package br.app.king.plateoff.core.copy

import br.app.king.plateoff.core.listing.VehicleInfo
import br.app.king.plateoff.core.listing.VehicleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AdCopyTest {
    private val pt = CopyStrings(
        typeName = "Moto", forSale = "%1\$s à venda", price = "Preço: %1\$s", year = "Ano: %1\$s",
        mileage = "Quilometragem: %1\$s", city = "Local: %1\$s", contact = "Contato: %1\$s", highlights = "Destaques:",
    )
    private val ptBR = Locale.forLanguageTag("pt-BR")
    private val nbsp = Regex("[\\u00A0\\u202F]")

    @Test
    fun fullListing() {
        val v = VehicleInfo(
            type = VehicleType.MOTORCYCLE, make = "Honda", model = "CG 160", version = "Titan", year = 2022,
            mileage = 12000, price = 18900, currency = "BRL", city = "Campinas", contact = "(19) 99999-0000",
            highlights = listOf("Único dono", " ", "Revisada"), notes = "Aceito troca.",
        )
        val c = AdCopyGenerator.generate(v, pt, ptBR)
        assertEquals("Honda CG 160 Titan 2022", c.title)
        assertEquals(
            "Preço: R$ 18.900\nAno: 2022\nQuilometragem: 12.000 km\nLocal: Campinas\n\n" +
                "Destaques:\n• Único dono\n• Revisada\n\nAceito troca.\n\nContato: (19) 99999-0000",
            c.body.replace(nbsp, " "),
        )
        assertTrue(c.full.startsWith("Honda CG 160 Titan 2022\n\nPreço:"))
    }

    @Test
    fun onlyPriceHasNoEmptyLines() {
        val c = AdCopyGenerator.generate(VehicleInfo(type = VehicleType.MOTORCYCLE, price = 5000), pt, ptBR)
        assertEquals("Moto à venda", c.title)
        assertEquals("Preço: R$ 5.000", c.body.replace(nbsp, " "))
        assertFalse(c.full.contains("\n\n\n"))
    }

    @Test
    fun emptyBodyFullIsJustTitle() {
        val c = AdCopyGenerator.generate(VehicleInfo(type = VehicleType.MOTORCYCLE), pt, ptBR)
        assertEquals("", c.body)
        assertEquals("Moto à venda", c.full)
    }

    @Test
    fun numbersFollowTextLocale() {
        val en = pt.copy(price = "Price: %1\$s", mileage = "Mileage: %1\$s")
        val c = AdCopyGenerator.generate(VehicleInfo(price = 18900, currency = "USD", mileage = 12000, mileageUnit = "mi"), en, Locale.US)
        assertTrue(c.body, c.body.contains("Price: $18,900"))
        assertTrue(c.body, c.body.contains("Mileage: 12,000 mi"))
    }

    @Test
    fun languages() {
        assertEquals("pt", AdLanguages.default(Locale.forLanguageTag("pt-PT")))
        assertEquals("en", AdLanguages.default(Locale.GERMANY))
        assertEquals(Locale.forLanguageTag("pt-PT"), AdLanguages.locale("pt", Locale.forLanguageTag("pt-PT")))
        assertEquals(Locale.forLanguageTag("pt-BR"), AdLanguages.locale("pt", Locale.US))
        assertEquals(Locale.forLanguageTag("es-419"), AdLanguages.locale("es", ptBR))
        assertEquals("Español", AdLanguages.displayName("es"))
        assertEquals("Português", AdLanguages.displayName("pt"))
    }
}
