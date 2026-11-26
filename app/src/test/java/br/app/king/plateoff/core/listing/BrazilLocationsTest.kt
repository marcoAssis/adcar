package br.app.king.plateoff.core.listing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BrazilLocationsTest {
    private val sample = BrazilLocations.parse(
        "MG|Minas Gerais\nSP|São Paulo\n",
        "MG|Belo Horizonte\nMG|Belo Oriente\nMG|Monte Belo\nSP|São José dos Campos\nSP|São Paulo\n",
    )

    @Test
    fun searchIgnoresAccentsAndRanksPrefixFirst() {
        assertEquals(listOf("Belo Horizonte", "Belo Oriente", "Monte Belo"), sample.search("MG", "belo"))
        assertEquals(listOf("São José dos Campos"), sample.search("sp", "sao jose"))
        assertEquals(2, sample.search("SP", "").size)
        assertTrue(sample.search("RJ", "rio").isEmpty())
    }

    @Test
    fun canonicalNameAndKnownCity() {
        assertEquals("São Paulo", sample.canonical("SP", "sao paulo "))
        assertTrue(sample.isKnown("MG", "BELO HORIZONTE"))
        assertFalse(sample.isKnown("SP", "Belo Horizonte"))
        assertNull(sample.canonical("MG", "Barão Geraldo"))
        assertEquals("Minas Gerais", sample.state("mg")?.name)
    }

    /** O arquivo embutido no app: 27 UFs e todos os municípios do IBGE, cada um num estado válido. */
    @Test
    fun bundledAssetsAreComplete() {
        val dir = listOf("src/main/assets/br", "app/src/main/assets/br").map(::File).first { it.isDirectory }
        val br = BrazilLocations.parse(File(dir, "estados.txt").readText(), File(dir, "municipios.txt").readText())
        assertEquals(27, br.states.size)
        val total = br.states.sumOf { br.cities(it.code).size }
        assertTrue("municípios: $total", total in 5560..5600)
        assertEquals(listOf("Brasília"), br.cities("DF"))
        assertTrue(br.isKnown("MG", "Belo Horizonte"))
        assertTrue(br.isKnown("SP", "São Paulo"))
    }
}
