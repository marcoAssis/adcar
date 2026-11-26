package br.app.king.plateoff.feature.adtext

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.core.copy.AdCopy
import br.app.king.plateoff.core.copy.AdCopyResources
import br.app.king.plateoff.core.copy.AdLanguages
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.listing.VehicleInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AdTextState(
    val loading: Boolean = true,
    val language: String = "en",
    val title: String = "",
    val body: String = "",
    /** O que seria gerado agora a partir dos dados, no idioma escolhido. */
    val generated: AdCopy = AdCopy("", ""),
) {
    val edited get() = !loading && (title != generated.title || body != generated.body)
    val copy get() = AdCopy(title, body)
}

/**
 * Texto do anúncio: gerado dos dados do veículo no idioma escolhido, editável. Enquanto não editado, o texto
 * acompanha os dados (nada é gravado); só as edições do usuário ficam no rascunho.
 */
class AdTextViewModel(app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {

    companion object {
        const val ARG_ID = "listingId"
    }

    private val listingId: String = requireNotNull(savedState[ARG_ID])
    private val repository = ListingRepository(app)
    private var vehicle = VehicleInfo()

    private val _state = MutableStateFlow(AdTextState())
    val state: StateFlow<AdTextState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val listing = withContext(Dispatchers.IO) { repository.get(listingId) } ?: return@launch
            vehicle = listing.vehicle
            val language = AdCopyResources.language(getApplication(), listing)
            val generated = generate(language)
            _state.value = AdTextState(
                loading = false,
                language = language,
                title = listing.adTitle ?: generated.title,
                body = listing.adBody ?: generated.body,
                generated = generated,
            )
        }
        viewModelScope.launch {
            // Salvamento automático agrupando a digitação.
            _state.filter { !it.loading }.drop(1).debounce(400).collect { s -> withContext(Dispatchers.IO) { persist(s) } }
        }
    }

    fun editTitle(text: String) = _state.update { if (it.loading) it else it.copy(title = text) }

    fun editBody(text: String) = _state.update { if (it.loading) it else it.copy(body = text) }

    /** Troca o idioma e gera o texto de novo (a tela confirma antes, se houver edições). */
    fun setLanguage(language: String) {
        if (language !in AdLanguages.supported) return
        val generated = generate(language)
        _state.update { if (it.loading) it else it.copy(language = language, title = generated.title, body = generated.body, generated = generated) }
    }

    /** Descarta as edições e volta ao texto gerado dos dados. */
    fun restore() = setLanguage(_state.value.language)

    private fun persist(s: AdTextState) {
        repository.update(listingId) { it.withAdText(s) }
    }

    private fun Listing.withAdText(s: AdTextState) = copy(
        adLanguage = s.language,
        adTitle = s.title.takeIf { it != s.generated.title },
        adBody = s.body.takeIf { it != s.generated.body },
    )

    private fun generate(language: String): AdCopy = AdCopyResources.generate(getApplication(), vehicle, language)

    override fun onCleared() {
        // Última digitação pode estar dentro do debounce: gravação final síncrona (arquivo pequeno).
        val s = _state.value
        if (!s.loading) persist(s)
    }
}
