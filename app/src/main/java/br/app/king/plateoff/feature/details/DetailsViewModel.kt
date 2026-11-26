package br.app.king.plateoff.feature.details

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.core.listing.BrazilLocations
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.listing.VehicleInfo
import br.app.king.plateoff.core.listing.VehicleInput
import br.app.king.plateoff.core.listing.VehicleType
import br.app.king.plateoff.core.settings.AppSettings
import br.app.king.plateoff.core.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Estado do formulário: números como dígitos (o que o usuário digitou), convertidos só ao gravar. */
data class DetailsForm(
    val type: VehicleType = VehicleType.CAR,
    val make: String = "",
    val model: String = "",
    val version: String = "",
    val year: String = "",
    val mileage: String = "",
    val mileageUnit: String = "km",
    val price: String = "",
    val currency: String = "BRL",
    val city: String = "",
    val state: String = "",
    val contact: String = "",
    val highlights: List<String> = emptyList(),
    val notes: String = "",
) {
    val priceValid get() = (price.toLongOrNull() ?: 0L) > 0L
    val yearError get() = year.length == 4 && VehicleInput.parseYear(year) == null

    fun toVehicle() = VehicleInfo(
        type = type,
        make = make.trim(),
        model = model.trim(),
        version = version.trim(),
        year = VehicleInput.parseYear(year),
        mileage = mileage.toIntOrNull(),
        mileageUnit = mileageUnit,
        price = price.toLongOrNull()?.takeIf { it > 0 },
        currency = currency,
        city = city.trim(),
        state = state.trim(),
        contact = contact.trim(),
        highlights = highlights.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        notes = notes.trim(),
    )

    companion object {
        fun from(v: VehicleInfo) = DetailsForm(
            type = v.type, make = v.make, model = v.model, version = v.version,
            year = v.year?.toString().orEmpty(), mileage = v.mileage?.toString().orEmpty(), mileageUnit = v.mileageUnit,
            price = v.price?.toString().orEmpty(), currency = v.currency, city = v.city, state = v.state, contact = v.contact,
            highlights = v.highlights, notes = v.notes,
        )
    }
}

/**
 * Passos do cadastro do veículo, um assunto por tela (revelação progressiva). Só o preço é obrigatório; os outros
 * podem ser pulados. A ordem segue o que o comprador procura primeiro: tipo → modelo → ano/km → preço → destaques → local.
 */
enum class DetailsStep {
    TYPE, MODEL, USAGE, PRICE, HIGHLIGHTS, CONTACT;

    /** O passo tem algo preenchido (o tipo sempre tem). Usado para "Próximo" × "Pular" e para o progresso. */
    fun filled(f: DetailsForm): Boolean = when (this) {
        TYPE -> true
        MODEL -> f.make.isNotBlank() || f.model.isNotBlank() || f.version.isNotBlank()
        USAGE -> f.year.isNotBlank() || f.mileage.isNotBlank()
        PRICE -> f.priceValid
        HIGHLIGHTS -> f.highlights.isNotEmpty()
        CONTACT -> f.city.isNotBlank() || f.state.isNotBlank() || f.contact.isNotBlank() || f.notes.isNotBlank()
    }

    /** Pode avançar: preço exige valor; ano digitado precisa ser válido. */
    fun canAdvance(f: DetailsForm): Boolean = when (this) {
        PRICE -> f.priceValid
        USAGE -> !f.yearError && (f.year.isEmpty() || f.year.length == 4)
        else -> true
    }

    val required get() = this == PRICE
    val isLast get() = this == entries.last()
}

class DetailsViewModel(app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {

    companion object {
        const val ARG_ID = "listingId"
    }

    private val listingId: String = requireNotNull(savedState[ARG_ID])
    private val savedState = savedState

    /** Passo atual, sobrevive a rotação e morte do processo. */
    private val _step = MutableStateFlow(DetailsStep.entries.getOrElse(savedState["step"] ?: 0) { DetailsStep.TYPE })
    val step: StateFlow<DetailsStep> = _step.asStateFlow()

    /** Estados e municípios do Brasil (assets, offline), carregados em segundo plano. */
    private val _brazil = MutableStateFlow<BrazilLocations?>(null)
    val brazil: StateFlow<BrazilLocations?> = _brazil.asStateFlow()

    /** Troca o estado; a cidade só fica se existir no novo estado. */
    fun setState(code: String) = update { f ->
        val br = _brazil.value
        f.copy(state = code, city = if (br == null || br.isKnown(code, f.city)) f.city else "")
    }

    fun goTo(step: DetailsStep) {
        _step.value = step
        savedState["step"] = step.ordinal
    }
    private val repository = ListingRepository(app)
    private val settings = SettingsStore(app)

    private val _form = MutableStateFlow<DetailsForm?>(null)
    val form: StateFlow<DetailsForm?> = _form.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) { _brazil.value = runCatching { BrazilLocations.get(app) }.getOrNull() }
        viewModelScope.launch {
            val listing = withContext(Dispatchers.IO) { repository.get(listingId) } ?: return@launch
            val s = runCatching { settings.settings.first() }.getOrDefault(AppSettings())
            var f = DetailsForm.from(listing.vehicle)
            // Pré-preenche com o último anúncio e a unidade configurada (só onde ainda está vazio).
            if (f.city.isBlank() && f.state.isBlank()) f = f.copy(city = s.lastCity, state = s.lastState)
            if (f.contact.isBlank()) f = f.copy(contact = s.lastContact)
            if (listing.vehicle.mileage == null) f = f.copy(mileageUnit = s.distanceUnit)
            _form.value = f
            if (f != DetailsForm.from(listing.vehicle)) persist(f)
        }
        viewModelScope.launch {
            // Salvamento automático agrupando a digitação.
            _form.filterNotNull().drop(1).debounce(400).collect { persist(it) }
        }
    }

    fun update(transform: (DetailsForm) -> DetailsForm) {
        _form.value = _form.value?.let(transform)
    }

    fun toggleHighlight(text: String) = update { f ->
        val t = text.trim()
        if (t.isEmpty()) f
        else if (f.highlights.any { it.equals(t, ignoreCase = true) }) f.copy(highlights = f.highlights.filterNot { it.equals(t, ignoreCase = true) })
        else f.copy(highlights = f.highlights + t)
    }

    private suspend fun persist(f: DetailsForm) {
        withContext(Dispatchers.IO) { repository.update(listingId) { it.copy(vehicle = f.toVehicle()) } }
        runCatching { settings.rememberContact(f.city, f.state, f.contact) }
    }

    override fun onCleared() {
        // Última digitação pode estar dentro do debounce: gravação final síncrona (arquivo pequeno).
        _form.value?.let { f -> repository.update(listingId) { it.copy(vehicle = f.toVehicle()) } }
    }
}
