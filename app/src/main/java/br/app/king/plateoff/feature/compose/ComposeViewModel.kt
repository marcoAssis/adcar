package br.app.king.plateoff.feature.compose

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.template.OutputFormat
import br.app.king.plateoff.core.template.TemplateContent
import br.app.king.plateoff.core.template.TemplateFonts
import br.app.king.plateoff.core.template.TemplatePalette
import br.app.king.plateoff.core.template.TemplatePhotos
import br.app.king.plateoff.core.template.TemplateRenderer
import br.app.king.plateoff.core.template.TemplateResources
import br.app.king.plateoff.core.template.TemplateText
import br.app.king.plateoff.core.template.Templates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ComposeState(
    val loading: Boolean = true,
    val templateId: String = Templates.all.first().id,
    val accent: Int = TemplatePalette.default,
    val formats: List<OutputFormat> = OutputFormat.DEFAULT,
    val previewFormat: OutputFormat = OutputFormat.DEFAULT.first(),
    val preview: Bitmap? = null,
    val thumbnails: Map<String, Bitmap> = emptyMap(),
)

/** Escolha de template, cor e formatos com prévia real (fotos mascaradas + dados do anúncio). */
class ComposeViewModel(app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {

    companion object {
        const val ARG_ID = "listingId"
        private const val PREVIEW_WIDTH = 900
        private const val THUMB_WIDTH = 270
    }

    private val listingId: String = requireNotNull(savedState[ARG_ID])
    private val repository = ListingRepository(app)
    private var content: TemplateContent? = null

    private val _state = MutableStateFlow(ComposeState())
    val state: StateFlow<ComposeState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val listing = withContext(Dispatchers.IO) { repository.get(listingId) } ?: return@launch
            val photos = withContext(Dispatchers.IO) { TemplateFonts.init(app); TemplatePhotos.loadMasked(repository, listing) }
            content = TemplateContent(TemplateText.from(listing.vehicle, TemplateResources.labels(app.resources, listing.vehicle.type)), photos, TemplatePalette.default)
            val formats = OutputFormat.parse(listing.formats)
            _state.update {
                it.copy(
                    loading = false,
                    templateId = Templates.byId(listing.templateId).id,
                    accent = listing.accentColor ?: TemplatePalette.default,
                    formats = formats,
                    previewFormat = formats.first(),
                )
            }
        }
        viewModelScope.launch {
            _state.map { Triple(it.loading, it.templateId, it.accent to it.previewFormat) }.distinctUntilChanged().collectLatest { (loading, id, rest) ->
                if (loading) return@collectLatest
                val c = content?.withAccent(rest.first) ?: return@collectLatest
                val bmp = withContext(Dispatchers.Default) { TemplateRenderer.render(Templates.byId(id), rest.second, c, PREVIEW_WIDTH) }
                _state.update { it.copy(preview = bmp) }
            }
        }
        viewModelScope.launch {
            _state.map { Triple(it.loading, it.accent, it.previewFormat) }.distinctUntilChanged().collectLatest { (loading, accent, format) ->
                if (loading) return@collectLatest
                val c = content?.withAccent(accent) ?: return@collectLatest
                val thumbs = withContext(Dispatchers.Default) {
                    Templates.all.associate { it.id to TemplateRenderer.render(it, format, c, THUMB_WIDTH) }
                }
                _state.update { it.copy(thumbnails = thumbs) }
            }
        }
    }

    fun selectTemplate(id: String) = change { it.copy(templateId = id) }

    fun selectAccent(color: Int) = change { it.copy(accent = color) }

    fun showFormat(f: OutputFormat) = _state.update { it.copy(previewFormat = f) }

    /** Liga/desliga um formato; sempre resta pelo menos um. */
    fun toggleFormat(f: OutputFormat) = change { s ->
        val next = if (f in s.formats) s.formats - f else (s.formats + f)
        if (next.isEmpty()) s
        else {
            val ordered = OutputFormat.entries.filter { it in next }
            s.copy(formats = ordered, previewFormat = if (f in next && f !in s.formats) f else if (s.previewFormat in ordered) s.previewFormat else ordered.first())
        }
    }

    private fun change(transform: (ComposeState) -> ComposeState) {
        _state.update(transform)
        val s = _state.value
        viewModelScope.launch(Dispatchers.IO) {
            repository.update(listingId) { it.copy(templateId = s.templateId, accentColor = s.accent, formats = s.formats.map { f -> f.name }) }
        }
    }

    private fun TemplateContent.withAccent(accent: Int) = TemplateContent(text, photos, accent)
}
