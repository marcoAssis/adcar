package br.app.king.plateoff

import android.content.res.Configuration
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * Garante que as traduções chegam ao APK instalado. Já houve regressão: `localeFilters += "pt"` descartava
 * `values-pt-rBR` e o app aparecia em inglês para usuários brasileiros.
 */
@RunWith(AndroidJUnit4::class)
class LocaleResourcesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun stringIn(locale: Locale, id: Int): String {
        val config = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(config).getString(id)
    }

    @Test
    fun launchLanguagesArePackaged() {
        assertEquals("Salvar", stringIn(Locale.forLanguageTag("pt-BR"), R.string.save))
        assertEquals("Salvar", stringIn(Locale.forLanguageTag("pt-PT"), R.string.save))
        assertEquals("Guardar", stringIn(Locale.forLanguageTag("es-MX"), R.string.save))
        assertEquals("Save", stringIn(Locale.forLanguageTag("en-US"), R.string.save))
        // Idioma fora do lançamento cai no inglês (fallback completo).
        assertEquals("Save", stringIn(Locale.forLanguageTag("de-DE"), R.string.save))
    }
}
