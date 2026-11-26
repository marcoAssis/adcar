package br.app.king.plateoff.feature.export

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.R
import br.app.king.plateoff.core.copy.AdCopy
import br.app.king.plateoff.core.copy.AdCopyResources
import br.app.king.plateoff.core.image.JpegWriter
import br.app.king.plateoff.core.image.NoteRenderer
import br.app.king.plateoff.core.listing.CoverMode
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.ListingGoal
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.settings.AppSettings
import br.app.king.plateoff.core.settings.ExportSizePolicy
import br.app.king.plateoff.core.settings.SettingsStore
import br.app.king.plateoff.core.storage.Exporter
import br.app.king.plateoff.core.storage.TempStore
import br.app.king.plateoff.core.template.CoverArt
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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date

/** Uma imagem do pacote já gravada no cache de exportação, com miniatura para a prévia. */
enum class ImageKind { TEMPLATE, COVER, PHOTO }

/** [photoId] só nas fotos do anúncio (para escolher a capa pela miniatura). */
data class PackageImage(val file: File, val kind: ImageKind, val label: String, val thumbnail: Bitmap, val photoId: String? = null) {
    val isTemplate get() = kind == ImageKind.TEMPLATE
}

data class ExportState(
    val loading: Boolean = true,
    /** Total de imagens a gerar (templates + fotos, se incluídas). */
    val total: Int = 0,
    val images: List<PackageImage> = emptyList(),
    val includePhotos: Boolean = true,
    val photoCount: Int = 0,
    val text: AdCopy = AdCopy("", ""),
    val busy: Boolean = false,
    val failed: Boolean = false,
    /** Arquivos já salvos na galeria nesta sessão: evita duplicar ao tocar de novo. */
    val savedFiles: Set<File> = emptySet(),
    /** Anúncio do atalho "Fotos para marketplace": só fotos limpas, sem artes nem texto. */
    val photosOnly: Boolean = false,
    /** Alguma foto tem destaques marcados (mostra a opção de incluí-los). */
    val hasNotes: Boolean = false,
    /** Desenhar os destaques nas fotos exportadas (padrão: sim, já que o usuário os criou). */
    val showNotes: Boolean = true,
    val coverMode: CoverMode = CoverMode.PHOTO,
    val coverArtInfo: Boolean = true,
    /** Ajuste automático de luz e cor (vale para fotos, capa e artes). */
    val autoEnhance: Boolean = true,
    /** Foto que é a capa (1ª do anúncio). */
    val coverPhotoId: String? = null,
    /** Fotos que não puderam ser lidas (arquivo corrompido) e ficaram fora do pacote. */
    val unreadablePhotos: Int = 0,
) {
    val alreadySaved get() = selected.isNotEmpty() && selected.all { it.file in savedFiles }
    val generating get() = loading || images.size < total
    /** O que vai para a galeria/compartilhamento: templates sempre; fotos se o usuário quiser. */
    val selected get() = images.filter { it.isTemplate || includePhotos || photosOnly }
    val ready get() = !generating && !failed && selected.isNotEmpty()
}

sealed interface ExportEvent {
    data class Saved(val count: Int) : ExportEvent
    data class Share(val intent: Intent) : ExportEvent
    data object Failed : ExportEvent
}

/**
 * Gera o pacote do anúncio: uma imagem por formato escolhido (template + cor) e as fotos do anúncio com as placas
 * ocultadas. Tudo passa por TemplatePhotos (máscaras aplicadas antes); a foto original nunca sai do app.
 */
class ExportViewModel(app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {

    companion object {
        const val ARG_ID = "listingId"
        private const val THUMB_WIDTH = 360
        private const val JPEG_QUALITY = 92
    }

    private val listingId: String = requireNotNull(savedState[ARG_ID])
    private val repository = ListingRepository(app)
    private val store = TempStore(app)
    private val settings = SettingsStore(app)

    private val _state = MutableStateFlow(ExportState())
    val state: StateFlow<ExportState> = _state.asStateFlow()

    private val _events = Channel<ExportEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var job: kotlinx.coroutines.Job? = null

    init { start() }

    private fun start() {
        job?.cancel()
        job = viewModelScope.launch {
            runCatching { generate() }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it.copy(failed = true) }
            }
        }
    }

    /** Capa: foto escolhida ou arte do AdCar. Gera o pacote de novo. */
    fun setCoverMode(mode: CoverMode) = changeListing { it.copy(coverMode = mode) }

    fun setCoverArtInfo(withInfo: Boolean) = changeListing { it.copy(coverArtInfo = withInfo) }

    fun setAutoEnhance(on: Boolean) {
        if (_state.value.autoEnhance == on) return
        _state.update { it.copy(autoEnhance = on) }
        changeListing { it.copy(autoEnhance = on) }
    }

    fun setCoverPhoto(photoId: String) {
        if (_state.value.coverPhotoId == photoId) return
        regenerate { repository.setCover(listingId, photoId) }
    }

    private fun changeListing(transform: (Listing) -> Listing) = regenerate { repository.update(listingId, transform = transform) }

    private fun regenerate(change: () -> Unit) {
        job?.cancel()
        _state.update { it.copy(images = emptyList(), savedFiles = emptySet(), loading = true, failed = false) }
        job = viewModelScope.launch {
            withContext(Dispatchers.IO) { change() }
            runCatching { generate() }.onFailure { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.update { it.copy(failed = true) }
            }
        }
    }

    /** Liga/desliga os destaques nas fotos e gera o pacote de novo (arquivos anteriores são descartados). */
    fun setShowNotes(show: Boolean) {
        if (_state.value.showNotes == show) return
        _state.update { it.copy(showNotes = show, images = emptyList(), savedFiles = emptySet(), loading = true, failed = false) }
        start()
    }

    private suspend fun generate() {
        val app = getApplication<Application>()
        val listing = withContext(Dispatchers.IO) { repository.get(listingId) } ?: error("anúncio sumiu")
        val photosOnly = listing.goal == ListingGoal.PHOTOS
        val formats = if (photosOnly) emptyList() else OutputFormat.parse(listing.formats)
        // Capa em arte: 1ª imagem do conjunto de fotos (o marketplace usa a 1ª como capa).
        val coverCount = if (listing.coverMode == CoverMode.ART && listing.photos.isNotEmpty()) 1 else 0
        _state.update {
            it.copy(
                loading = false, total = formats.size + coverCount + listing.photos.size, photoCount = listing.photos.size,
                coverMode = listing.coverMode, coverArtInfo = listing.coverArtInfo, autoEnhance = listing.autoEnhance, coverPhotoId = listing.cover?.id, unreadablePhotos = 0,
                hasNotes = listing.photos.any { p -> p.notes.isNotEmpty() },
                text = if (photosOnly) AdCopy("", "") else AdCopyResources.current(app, listing), photosOnly = photosOnly,
            )
        }
        val brand = app.getString(R.string.app_name)
        val now = Date()
        val dir = withContext(Dispatchers.IO) { store.freshPackageDir(listingId) }
        // 1) Artes do template nos formatos escolhidos; 2) capa em arte (opcional); 3) fotos com placas ocultas.
        if (formats.isNotEmpty() || coverCount > 0) renderTemplates(listing, formats, coverCount > 0, dir, brand, now, first = 1)
        exportPhotos(listing, dir, brand, now, first = formats.size + coverCount + 1)
    }

    private suspend fun renderTemplates(listing: Listing, formats: List<OutputFormat>, withCover: Boolean, dir: File, brand: String, now: Date, first: Int) {
        val app = getApplication<Application>()
        var index = first
        val template = Templates.byId(listing.templateId)
        // Garante a fonte da marca antes de renderizar (a carga no início do app pode não ter terminado).
        val photos = withContext(Dispatchers.IO) { TemplateFonts.init(app); TemplatePhotos.loadMasked(repository, listing) }
        val content = TemplateContent(
            TemplateText.from(listing.vehicle, TemplateResources.labels(app.resources, listing.vehicle.type)),
            photos,
            listing.accentColor ?: TemplatePalette.default,
        )
        for (format in formats) {
            val file = File(dir, Exporter.packageName(brand, now, index++, format.name))
            val image = withContext(Dispatchers.Default) {
                val bmp = TemplateRenderer.render(template, format, content)
                try {
                    JpegWriter.write(bmp, file, JPEG_QUALITY)
                    PackageImage(file, ImageKind.TEMPLATE, format.label, scaled(bmp))
                } finally { bmp.recycle() }
            }
            _state.update { it.copy(images = it.images + image) }
        }
        if (withCover) {
            val file = File(dir, Exporter.packageName(brand, now, index, "cover"))
            val image = withContext(Dispatchers.Default) {
                val bmp = TemplateRenderer.render(CoverArt.template(listing.coverArtInfo), CoverArt.format, content)
                try {
                    JpegWriter.write(bmp, file, JPEG_QUALITY)
                    PackageImage(file, ImageKind.COVER, app.getString(R.string.cover), scaled(bmp))
                } finally { bmp.recycle() }
            }
            _state.update { it.copy(images = it.images + image) }
        }
        photos.forEach { it.recycle() }
    }

    private suspend fun exportPhotos(listing: Listing, dir: File, brand: String, now: Date, first: Int) {
        var index = first
        // Fotos do anúncio, mascaradas, no tamanho de exportação configurado. Uma por vez (memória).
        val maxSide = photoMaxSide()
        for ((i, photo) in listing.photos.withIndex()) {
            val file = File(dir, Exporter.packageName(brand, now, index, "photo"))
            // Uma foto ilegível (arquivo corrompido) fica de fora; as outras seguem.
            val image = runCatching { withContext(Dispatchers.IO) {
                val bmp = TemplatePhotos.loadMasked(repository, listing, photo, maxSide)
                // Destaques por cima da foto já mascarada, só se o usuário quiser.
                if (_state.value.showNotes) NoteRenderer.draw(bmp, photo.notes)
                try {
                    JpegWriter.write(bmp, file, JPEG_QUALITY)
                    PackageImage(file, ImageKind.PHOTO, (i + 1).toString(), scaled(bmp), photoId = photo.id)
                } finally { bmp.recycle() }
            } }.getOrElse { e ->
                if (e is kotlinx.coroutines.CancellationException) throw e
                file.delete()
                null
            }
            if (image == null) {
                _state.update { it.copy(total = it.total - 1, unreadablePhotos = it.unreadablePhotos + 1) }
                continue
            }
            index++
            _state.update { it.copy(images = it.images + image) }
        }
    }

    private suspend fun photoMaxSide(): Int {
        val s = runCatching { settings.settings.first() }.getOrDefault(AppSettings())
        return ExportSizePolicy.maxSide(s.exportSize, Int.MAX_VALUE, Runtime.getRuntime().maxMemory())
    }

    private fun scaled(b: Bitmap): Bitmap {
        val w = THUMB_WIDTH.coerceAtMost(b.width)
        return Bitmap.createScaledBitmap(b, w, (b.height * w.toFloat() / b.width).toInt().coerceAtLeast(1), true)
    }

    /** Transforma o anúncio só de fotos em anúncio completo, reaproveitando as fotos e as máscaras já revisadas. */
    fun makeFullAd(onDone: () -> Unit) = viewModelScope.launch {
        withContext(Dispatchers.IO) { repository.update(listingId) { it.copy(goal = ListingGoal.FULL) } }
        onDone()
    }

    fun setIncludePhotos(include: Boolean) = _state.update { it.copy(includePhotos = include) }

    fun saveAll() {
        val s = _state.value
        if (!s.ready || s.busy || s.alreadySaved) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val app = getApplication<Application>()
            val pending = s.selected.filter { it.file !in s.savedFiles }
            val saved = mutableSetOf<File>()
            val result = runCatching { withContext(Dispatchers.IO) { pending.forEach { Exporter.saveToGallery(app, it.file); saved += it.file } } }
            _state.update { it.copy(busy = false, savedFiles = it.savedFiles + saved) }
            _events.send(if (result.isSuccess) ExportEvent.Saved(pending.size) else ExportEvent.Failed)
        }
    }

    fun shareAll() {
        val s = _state.value
        if (!s.ready || s.busy) return
        val app = getApplication<Application>()
        val intent = runCatching { Exporter.shareAllIntent(app, s.selected.map { it.file }, s.text.full.ifBlank { null }, app.getString(R.string.export_share_chooser)) }
        viewModelScope.launch { _events.send(intent.map { ExportEvent.Share(it) }.getOrDefault(ExportEvent.Failed)) }
    }
}
