package br.app.king.plateoff.feature.details

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsStepTest {
    @Test
    fun onlyPriceBlocksAndInvalidYearBlocks() {
        val empty = DetailsForm()
        DetailsStep.entries.filter { it != DetailsStep.PRICE }.forEach { assertTrue(it.name, it.canAdvance(empty)) }
        assertFalse(DetailsStep.PRICE.canAdvance(empty))
        assertTrue(DetailsStep.PRICE.canAdvance(empty.copy(price = "18900")))
        assertFalse(DetailsStep.USAGE.canAdvance(empty.copy(year = "1800")))
        assertFalse("ano pela metade", DetailsStep.USAGE.canAdvance(empty.copy(year = "20")))
        assertTrue(DetailsStep.USAGE.canAdvance(empty.copy(year = "2021")))
        assertEquals(listOf(DetailsStep.PRICE), DetailsStep.entries.filter { it.required })
    }

    @Test
    fun filledDrivesSkipVersusNext() {
        val f = DetailsForm()
        assertTrue(DetailsStep.TYPE.filled(f))
        assertFalse(DetailsStep.MODEL.filled(f))
        assertTrue(DetailsStep.MODEL.filled(f.copy(model = "Onix")))
        assertFalse(DetailsStep.CONTACT.filled(f.copy(city = "  ")))
        assertTrue(DetailsStep.HIGHLIGHTS.filled(f.copy(highlights = listOf("Único dono"))))
        assertTrue(DetailsStep.CONTACT.isLast)
    }
}
