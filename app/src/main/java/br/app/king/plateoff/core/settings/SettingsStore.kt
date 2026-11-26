package br.app.king.plateoff.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.listing.VehicleInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    val defaultStyle: MaskStyle = MaskStyle.SOLID,
    val exportSize: ExportSize = ExportSize.STANDARD,
    /** "km" ou "mi"; padrão pelo país do aparelho. */
    val distanceUnit: String = VehicleInput.defaultDistanceUnit(),
    /** Últimos usados num anúncio: pré-preenchem o próximo (lojista anuncia vários veículos). */
    val lastCity: String = "",
    val lastState: String = "",
    val lastContact: String = "",
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Preferências simples e locais (DataStore). Nada aqui sai do aparelho. */
class SettingsStore(context: Context) {
    private val store = context.applicationContext.dataStore

    val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            defaultStyle = p[STYLE]?.let { runCatching { MaskStyle.valueOf(it) }.getOrNull() } ?: MaskStyle.SOLID,
            exportSize = p[EXPORT_SIZE]?.let { runCatching { ExportSize.valueOf(it) }.getOrNull() } ?: ExportSize.STANDARD,
            distanceUnit = p[DISTANCE_UNIT]?.takeIf { it == "km" || it == "mi" } ?: VehicleInput.defaultDistanceUnit(),
            lastCity = p[LAST_CITY].orEmpty(),
            lastState = p[LAST_STATE].orEmpty(),
            lastContact = p[LAST_CONTACT].orEmpty(),
        )
    }

    suspend fun setDefaultStyle(style: MaskStyle) = store.edit { it[STYLE] = style.name }

    suspend fun setExportSize(size: ExportSize) = store.edit { it[EXPORT_SIZE] = size.name }

    suspend fun setDistanceUnit(unit: String) = store.edit { it[DISTANCE_UNIT] = unit }

    suspend fun rememberContact(city: String, state: String, contact: String) = store.edit {
        if (city.isNotBlank()) it[LAST_CITY] = city.trim()
        if (state.isNotBlank() || city.isNotBlank()) it[LAST_STATE] = state.trim()
        if (contact.isNotBlank()) it[LAST_CONTACT] = contact.trim()
    }

    private companion object {
        val STYLE = stringPreferencesKey("default_style")
        val EXPORT_SIZE = stringPreferencesKey("export_size")
        val DISTANCE_UNIT = stringPreferencesKey("distance_unit")
        val LAST_CITY = stringPreferencesKey("last_city")
        val LAST_STATE = stringPreferencesKey("last_state")
        val LAST_CONTACT = stringPreferencesKey("last_contact")
    }
}
