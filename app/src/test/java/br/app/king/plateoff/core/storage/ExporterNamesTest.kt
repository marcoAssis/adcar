package br.app.king.plateoff.core.storage

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.Locale

class ExporterNamesTest {
    private val date: Date = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 26, 7, 54, 0) }.time

    @Test
    fun packageNamesKeepOrderAndHaveNoUserText() {
        assertEquals("AdCar_20261126_075400_01_feed_portrait.jpg", Exporter.packageName("AdCar", date, 1, "FEED_PORTRAIT"))
        assertEquals("AdCar_20261126_075400_12_photo.jpg", Exporter.packageName("AdCar", date, 12, "photo"))
        // Marca com espaço/acentos e tag estranha não geram caminho inválido.
        assertEquals("AdCar_20261126_075400_03_x.jpg", Exporter.packageName("Ad Car!", date, 3, "../x"))
    }

    @Test
    fun indexIsAsciiEvenInArabicLocale() {
        val old = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"))
            assertEquals("AdCar_20261126_075400_02_story.jpg", Exporter.packageName("AdCar", date, 2, "STORY"))
        } finally { Locale.setDefault(old) }
    }
}
