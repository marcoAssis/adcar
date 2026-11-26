package br.app.king.plateoff.feature.photos

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.core.image.NoteRenderer
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.listing.NoteSuggestions
import br.app.king.plateoff.core.listing.PhotoAngle
import br.app.king.plateoff.core.listing.PhotoNote
import br.app.king.plateoff.core.template.TemplateFonts
import br.app.king.plateoff.core.template.TemplatePhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class PhotoNotesState(
    val loading: Boolean = true,
    /** Foto mascarada com os destaques desenhados pelo mesmo código da exportação (prévia fiel). */
    val preview: Bitmap? = null,
    val notes: List<PhotoNote> = emptyList(),
    val angle: PhotoAngle? = null,
    /** Textos sugeridos a partir dos dados do veículo já preenchidos. */
    val suggestions: List<String> = emptyList(),
    val failed: Boolean = false,
) {
    val canAdd get() = notes.size < PhotoNote.MAX_PER_PHOTO
}

class PhotoNotesViewModel(app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {

    companion object {
        const val ARG_LISTING = "listingId"
        const val ARG_PHOTO = "photoId"
        private const val PREVIEW_SIDE = 1600
    }

    private val listingId: String = requireNotNull(savedState[ARG_LISTING])
    private val photoId: String = requireNotNull(savedState[ARG_PHOTO])
    private val repository = ListingRepository(app)
    private var base: Bitmap? = null

    private val _state = MutableStateFlow(PhotoNotesState())
    val state: StateFlow<PhotoNotesState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    TemplateFonts.init(getApplication())
                    val listing = repository.get(listingId) ?: error("anúncio sumiu")
                    val index = listing.photos.indexOfFirst { it.id == photoId }
                    val photo = listing.photos.getOrNull(index) ?: error("foto sumiu")
                    val angle = PhotoAngle.byId(photo.angle)
                    base = TemplatePhotos.loadMasked(repository, listing, photo, PREVIEW_SIDE)
                    Triple(photo.notes, angle, NoteSuggestions.forPhoto(angle, listing.vehicle))
                }
            }
            result.onSuccess { (notes, angle, suggestions) ->
                _state.update { it.copy(loading = false, notes = notes, angle = angle, suggestions = suggestions) }
                render()
            }.onFailure { _state.update { it.copy(loading = false, failed = true) } }
        }
    }

    /** Cria ou atualiza o destaque; texto vazio apaga. */
    fun save(id: String?, x: Float, y: Float, text: String) {
        val t = text.trim().take(PhotoNote.MAX_LENGTH)
        val current = _state.value.notes
        val next = when {
            t.isEmpty() -> current.filterNot { it.id == id }
            id != null && current.any { it.id == id } -> current.map { if (it.id == id) it.copy(text = t) else it }
            current.size < PhotoNote.MAX_PER_PHOTO -> current + PhotoNote(UUID.randomUUID().toString(), x.coerceIn(0f, 1f), y.coerceIn(0f, 1f), t)
            else -> current
        }
        commit(next)
    }

    fun delete(id: String) = commit(_state.value.notes.filterNot { it.id == id })

    /** Destaque perto do ponto tocado (para editar em vez de criar outro em cima). [aspect] = largura/altura da foto. */
    fun noteNear(x: Float, y: Float, aspect: Float): PhotoNote? = _state.value.notes.minByOrNull { d2(it, x, y, aspect) }
        ?.takeIf { d2(it, x, y, aspect) < 0.06f * 0.06f }

    private fun d2(n: PhotoNote, x: Float, y: Float, aspect: Float): Float {
        // Distância em unidades do menor lado (normaliza a proporção da foto).
        val sx = if (aspect >= 1f) aspect else 1f
        val sy = if (aspect >= 1f) 1f else 1f / aspect
        val dx = (n.x - x) * sx; val dy = (n.y - y) * sy
        return dx * dx + dy * dy
    }

    private fun commit(notes: List<PhotoNote>) {
        _state.update { it.copy(notes = notes) }
        render()
        viewModelScope.launch(Dispatchers.IO) { repository.updatePhoto(listingId, photoId) { it.copy(notes = notes) } }
    }

    private fun render() {
        val b = base ?: return
        val notes = _state.value.notes
        viewModelScope.launch {
            val out = withContext(Dispatchers.Default) { b.copy(Bitmap.Config.ARGB_8888, true).also { NoteRenderer.draw(it, notes) } }
            _state.update { it.copy(preview = out) }
        }
    }
}
