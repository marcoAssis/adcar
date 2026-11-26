package br.app.king.plateoff.core.template

import br.app.king.plateoff.core.listing.VehicleInfo
import br.app.king.plateoff.core.listing.VehicleType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class TemplateMathTest {
    @Test
    fun coverCropKeepsAspectAndCenters() {
        // 4000×3000 numa área quadrada: corta as laterais.
        assertArrayEquals(intArrayOf(500, 0, 3500, 3000), TemplateMath.coverCrop(4000, 3000, 100f, 100f))
        // 3000×4000 numa área 16:9: corta em cima e embaixo.
        val r = TemplateMath.coverCrop(3000, 4000, 1600f, 900f)
        assertEquals(0, r[0]); assertEquals(3000, r[2])
        assertEquals(1688, r[3] - r[1])
        assertEquals((4000 - 1688) / 2, r[1])
    }

    @Test
    fun onColorPicksReadableText() {
        assertEquals(0xFFFFFFFF.toInt(), TemplateMath.onColor(0xFF1F5BD8.toInt()))  // azul
        assertEquals(0xFF111111.toInt(), TemplateMath.onColor(0xFFF2C14E.toInt()))  // amarelo
        assertEquals(0xFF111111.toInt(), TemplateMath.onColor(0xFFFFFFFF.toInt()))
        for (c in TemplatePalette.accents) {
            assertTrue("contraste baixo em ${Integer.toHexString(c)}", TemplateMath.contrastRatio(c, TemplateMath.onColor(c)) >= 4.5)
        }
    }

    @Test
    fun accentAsTextIsAlwaysReadableOnWhite() {
        val white = 0xFFFFFFFF.toInt()
        for (c in TemplatePalette.accents) {
            val t = TemplateMath.readableOn(c, white)
            assertTrue("preço ilegível com ${Integer.toHexString(c)}", TemplateMath.contrastRatio(t, white) >= 4.5)
        }
        // Cores já legíveis não mudam.
        assertEquals(0xFF1F5BD8.toInt(), TemplateMath.readableOn(0xFF1F5BD8.toInt(), white))
        // Amarelo escurece (não vira preto puro de imediato).
        val y = TemplateMath.readableOn(0xFFF2C14E.toInt(), white)
        assertTrue(y != 0xFFF2C14E.toInt() && y != 0xFF000000.toInt())
    }

    @Test
    fun formatsParseWithDefault() {
        assertEquals(listOf(OutputFormat.STORY, OutputFormat.MARKETPLACE), OutputFormat.parse(listOf("STORY", "X", "MARKETPLACE", "STORY")))
        assertEquals(OutputFormat.DEFAULT, OutputFormat.parse(emptyList()))
    }

    @Test
    fun textIsFormattedForTemplates() {
        val labels = TemplateLabels("Moto", "Ano", "Km", "Cidade", "Contato")
        val pt = Locale.forLanguageTag("pt-BR")
        val t = TemplateText.from(
            VehicleInfo(type = VehicleType.MOTORCYCLE, make = "Honda", model = "CG 160", year = 2022, mileage = 12000, price = 18900, city = "Campinas"),
            labels, pt,
        )
        assertEquals("Honda CG 160 2022", t.title)
        assertEquals("R$ 18.900", t.price.replace(' ', ' '))
        assertEquals(listOf("2022", "12.000 km", "Campinas"), t.facts)
        assertNull(t.contact)
        assertEquals("Moto", TemplateText.from(VehicleInfo(type = VehicleType.MOTORCYCLE), labels, pt).title)
    }

    @Test
    fun storySafeAreaFollowsBrandKitInsets() {
        val s = SafeArea.of(1080f, 1920f, 54f)
        assertEquals(64f, s.left, 0.01f); assertEquals(1016f, s.right, 0.01f)
        assertEquals(240f, s.top, 0.01f); assertEquals(1620f, s.bottom, 0.01f)
        // Escala com a prévia (mesma proporção, menos pixels).
        val p = SafeArea.of(540f, 960f, 27f)
        assertEquals(120f, p.top, 0.01f); assertEquals(810f, p.bottom, 0.01f)
        // Outros formatos: só a margem do template.
        assertEquals(SafeArea(54f, 54f, 1026f, 1296f), SafeArea.of(1080f, 1350f, 54f))
        assertTrue(SafeArea.isStory(1080f, 1920f) && !SafeArea.isStory(1080f, 1350f))
    }
}
