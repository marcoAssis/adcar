package br.app.king.plateoff.feature.editor

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.core.detection.DetectionMasks
import br.app.king.plateoff.core.detection.DetectionResult
import br.app.king.plateoff.core.detection.DetectionReview
import br.app.king.plateoff.core.detection.PhotoCheck
import br.app.king.plateoff.core.detection.PlateDetector
import br.app.king.plateoff.core.detection.PlateDetectors
import br.app.king.plateoff.core.geometry.MaskCodec
import br.app.king.plateoff.core.geometry.MaskGeometry
import br.app.king.plateoff.core.geometry.MaskSource
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.geometry.PlateMask
import br.app.king.plateoff.core.image.ImageLoader
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.listing.PhotoStatus
import br.app.king.plateoff.core.image.JpegWriter
import br.app.king.plateoff.core.image.MaskRenderer
import br.app.king.plateoff.core.settings.AppSettings
import br.app.king.plateoff.core.settings.ExportSizePolicy
import br.app.king.plateoff.core.settings.SettingsStore
import br.app.king.plateoff.core.storage.Exporter
import br.app.king.plateoff.core.storage.TempStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface DetectionStatus {
    data object Running : DetectionStatus
    data object Unavailable : DetectionStatus
    data object Failed : DetectionStatus
    data class Found(val count: Int) : DetectionStatus
    data object Restored : DetectionStatus
}

data class EditorUiState(
    val loadFailed: Boolean = false,
    val original: Bitmap? = null,
    val rendered: Bitmap? = null,
    val masks: List<PlateMask> = emptyList(),
    val selectedId: String? = null,
    val defaultStyle: MaskStyle = MaskStyle.SOLID,
    val detection: DetectionStatus = DetectionStatus.Running,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val exporting: Boolean = false,
    /** Máscaras do último salvar/compartilhar bem-sucedido; null = nada exportado ainda. */
    val exportedMasks: List<PlateMask>? = null,
    /** Editando uma foto de anúncio: máscaras salvas automaticamente no rascunho, sem exportar daqui. */
    val listingMode: Boolean = false,
    /** A detecção pediu conferência ([DetectionReview]). */
    val check: PhotoCheck? = null,
    /** Possíveis placas não ocultadas automaticamente; "Ocultar" as transforma em máscaras. */
    val suspects: List<PlateMask> = emptyList(),
) {
    val selected get() = masks.firstOrNull { it.id == selectedId }

    /** Sair agora perderia trabalho: a foto (temporária) ou alterações feitas depois da última exportação. */
    val hasUnexportedWork get() = !listingMode && exportedMasks != masks
}

sealed interface EditorEvent {
    data class Saved(val reducedToPx: Int?) : EditorEvent
    data class Share(val intent: Intent, val reducedToPx: Int?) : EditorEvent
    data object ExportFailed : EditorEvent
}

enum class ExportAction { SAVE, SHARE }

class EditorViewModel(
    app: Application,
    private val savedState: SavedStateHandle,
    private val detectorFactory: (Application) -> PlateDetector = PlateDetectors::create,
) : AndroidViewModel(app) {

    companion object {
        const val ARG_PATH = "path"
        const val ARG_LISTING = "listingId"
        const val ARG_PHOTO = "photoId"
        private const val KEY_MASKS = "masks"
        private const val KEY_DETECTED = "detected"
        private const val PREVIEW_MAX_SIDE = 2048
        private const val JPEG_QUALITY = 92
        private const val UNDO_LIMIT = 50
    }

    private val tempStore = TempStore(app)
    private val settingsStore = SettingsStore(app)
    private var settings = AppSettings()
    private var sourceLongestSide = 0
    // Modo rápido: foto avulsa no cache (path). Modo anúncio: foto de um rascunho (listingId + photoId).
    private val listingId: String? = savedState[ARG_LISTING]
    private val photoId: String? = savedState[ARG_PHOTO]
    private val listings = ListingRepository(app)
    private var source: File? = savedState.get<String>(ARG_PATH)?.let(::File)
    private val pendingPersist = MutableStateFlow<List<PlateMask>?>(null)

    private val _state = MutableStateFlow(
        EditorUiState(masks = MaskCodec.decode(savedState[KEY_MASKS]), listingMode = listingId != null),
    )
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private val undo = ArrayDeque<List<PlateMask>>()
    private val redo = ArrayDeque<List<PlateMask>>()
    private var gestureSnapshot: List<PlateMask>? = null
    @Volatile private var detector: PlateDetector? = null

    init {
        viewModelScope.launch { load() }
        if (listingId != null) viewModelScope.launch {
            // Grava as máscaras no rascunho sem travar a UI; agrupa mudanças contínuas (arrastar) numa escrita.
            pendingPersist.filterNotNull().debounce(300).collect { masks -> withContext(Dispatchers.IO) { persist(masks, reviewed = false) } }
        }
        viewModelScope.launch {
            // Prévia renderizada com o mesmo código da exportação; collectLatest descarta renders obsoletos.
            _state.map { it.original to it.masks }.distinctUntilChanged().collectLatest { (original, masks) ->
                if (original == null) return@collectLatest
                val rendered = withContext(Dispatchers.Default) { MaskRenderer.render(original, masks) }
                _state.update { it.copy(rendered = rendered) }
            }
        }
    }

    private suspend fun load() {
        settings = runCatching { settingsStore.settings.first() }.getOrDefault(AppSettings())
        _state.update { it.copy(defaultStyle = settings.defaultStyle) }
        if (listingId != null) {
            val photo = withContext(Dispatchers.IO) { listings.get(listingId)?.photos?.firstOrNull { it.id == photoId } }
            if (photo == null) {
                _state.update { it.copy(loadFailed = true) }
                return
            }
            source = listings.photoFile(listingId, photo)
            if (savedState.get<String>(KEY_MASKS) == null) setMasks(photo.masks, recordUndo = false)
            // A detecção do anúncio roda na tela de revisão; aqui só o aviso quando ela não ajudou.
            savedState[KEY_DETECTED] = true
            val status = when (photo.status) {
                PhotoStatus.DETECTION_UNAVAILABLE -> DetectionStatus.Unavailable
                PhotoStatus.DETECTION_FAILED -> DetectionStatus.Failed
                else -> DetectionStatus.Restored
            }
            // Conferência pedida: aparece até a foto ser conferida; possíveis placas, enquanto não forem decididas.
            _state.update {
                it.copy(detection = status, suspects = photo.suspects, check = photo.check?.takeIf { _ -> !photo.reviewed || photo.suspects.isNotEmpty() })
            }
        }
        val file = source ?: run { _state.update { it.copy(loadFailed = true) }; return }
        val loaded = runCatching { withContext(Dispatchers.IO) { ImageLoader.load(file, PREVIEW_MAX_SIDE) } }.getOrNull()
        if (loaded == null) {
            _state.update { it.copy(loadFailed = true) }
            return
        }
        val bitmap = loaded.bitmap
        sourceLongestSide = loaded.sourceLongestSide
        _state.update { it.copy(original = bitmap) }

        if (savedState.get<Boolean>(KEY_DETECTED) == true) {
            _state.update { it.copy(detection = DetectionStatus.Restored) }
            return
        }
        val result = withContext(Dispatchers.Default) {
            try {
                // Carrega o modelo fora da main thread, só quando há detecção a fazer.
                val d = detector ?: detectorFactory(getApplication()).also { detector = it }
                d.detect(bitmap)
            } catch (e: Exception) {
                DetectionResult.Failure(e)
            }
        }
        savedState[KEY_DETECTED] = true
        when (result) {
            is DetectionResult.Success -> {
                val masks = DetectionMasks.from(result.plates, bitmap.width, bitmap.height, _state.value.defaultStyle)
                setMasks(_state.value.masks + masks, recordUndo = false)
                val suspects = DetectionMasks.from(result.suspects, bitmap.width, bitmap.height, _state.value.defaultStyle)
                _state.update {
                    it.copy(detection = DetectionStatus.Found(masks.size), suspects = suspects, check = DetectionReview.check(result.plates, result.suspects, null))
                }
            }
            DetectionResult.ModelUnavailable -> _state.update { it.copy(detection = DetectionStatus.Unavailable) }
            is DetectionResult.Failure -> _state.update { it.copy(detection = DetectionStatus.Failed) }
        }
    }

    fun select(id: String?) = _state.update { it.copy(selectedId = id) }

    /** Oculta as possíveis placas (vira máscara comum, editável e desfazível). */
    fun hideSuspects() {
        val s = _state.value.suspects
        if (s.isEmpty()) return
        setMasks(_state.value.masks + s)
        _state.update { it.copy(suspects = emptyList(), check = null) }
        val id = listingId ?: return
        val pid = photoId ?: return
        viewModelScope.launch(Dispatchers.IO) { listings.updatePhoto(id, pid) { it.copy(suspects = emptyList(), check = null) } }
    }

    fun addMask() {
        val img = _state.value.original ?: return
        // Proporção típica de placa (~4:1 em pixels), centralizada.
        val wNorm = 0.3f
        val hNorm = wNorm * img.width / 4f / img.height
        val mask = PlateMask(newId(), 0.5f, 0.5f, wNorm, hNorm, style = _state.value.defaultStyle, source = MaskSource.MANUAL)
        setMasks(_state.value.masks + mask)
        select(mask.id)
    }

    fun deleteSelected() {
        val id = _state.value.selectedId ?: return
        setMasks(_state.value.masks.filterNot { it.id == id })
        select(null)
    }

    /** Estilo da máscara selecionada; sem seleção, todas as máscaras e as próximas. */
    fun setStyle(style: MaskStyle) {
        val s = _state.value
        val id = s.selectedId
        setMasks(s.masks.map { if (id == null || it.id == id) it.copy(style = style) else it })
        if (id == null) _state.update { it.copy(defaultStyle = style) }
    }

    fun beginGesture() {
        gestureSnapshot = _state.value.masks
    }

    /** Para controles sem evento de início (Slider): abre o passo de desfazer na primeira mudança. */
    fun beginGestureOnce() {
        if (gestureSnapshot == null) beginGesture()
    }

    /** Atualização contínua durante arraste/slider; o passo de desfazer é registrado em [endGesture]. */
    fun updateLive(mask: PlateMask) {
        setMasks(_state.value.masks.map { if (it.id == mask.id) mask else it }, recordUndo = false)
    }

    fun endGesture() {
        val before = gestureSnapshot ?: return
        gestureSnapshot = null
        if (before != _state.value.masks) pushUndo(before)
    }

    fun undo() {
        val previous = undo.removeLastOrNull() ?: return
        redo.addLast(_state.value.masks)
        applyHistory(previous)
    }

    fun redo() {
        val next = redo.removeLastOrNull() ?: return
        undo.addLast(_state.value.masks)
        applyHistory(next)
    }

    fun export(action: ExportAction) {
        if (_state.value.exporting) return
        val masks = _state.value.masks
        _state.update { it.copy(exporting = true) }
        viewModelScope.launch {
            try {
                val (file, reducedTo) = withContext(Dispatchers.IO) {
                    val maxSide = ExportSizePolicy.maxSide(
                        settings.exportSize,
                        sourceLongestSide.takeIf { it > 0 } ?: ExportSizePolicy.STANDARD_SIDE,
                        Runtime.getRuntime().maxMemory(),
                    )
                    val full = ImageLoader.load(requireNotNull(source), maxSide)
                    val out = MaskRenderer.render(full.bitmap, masks)
                    full.bitmap.recycle()
                    val target = tempStore.newExportFile(Exporter.neutralName(getApplication<Application>().getString(br.app.king.plateoff.R.string.app_name)))
                    JpegWriter.write(out, target, JPEG_QUALITY)
                    val side = maxOf(out.width, out.height)
                    out.recycle()
                    target to (if (full.reduced) side else null)
                }
                val app = getApplication<Application>()
                when (action) {
                    ExportAction.SAVE -> {
                        withContext(Dispatchers.IO) { Exporter.saveToGallery(app, file) }
                        file.delete()
                        _state.update { it.copy(exportedMasks = masks) }
                        _events.send(EditorEvent.Saved(reducedTo))
                    }
                    ExportAction.SHARE -> {
                        val title = app.getString(br.app.king.plateoff.R.string.share_chooser)
                        _state.update { it.copy(exportedMasks = masks) }
                        _events.send(EditorEvent.Share(Exporter.shareIntent(app, file, title), reducedTo))
                    }
                }
            } catch (_: Exception) {
                _events.send(EditorEvent.ExportFailed)
            } finally {
                _state.update { it.copy(exporting = false) }
            }
        }
    }

    private fun applyHistory(masks: List<PlateMask>) {
        setMasks(masks, recordUndo = false)
        _state.update { s -> s.copy(selectedId = s.selectedId?.takeIf { id -> masks.any { it.id == id } }) }
    }

    private fun setMasks(masks: List<PlateMask>, recordUndo: Boolean = true) {
        val before = _state.value.masks
        if (recordUndo && before != masks) pushUndo(before)
        savedState[KEY_MASKS] = MaskCodec.encode(masks)
        if (listingId != null) pendingPersist.value = masks
        _state.update { it.copy(masks = masks, canUndo = undo.isNotEmpty(), canRedo = redo.isNotEmpty()) }
    }

    private fun pushUndo(before: List<PlateMask>) {
        undo.addLast(before)
        if (undo.size > UNDO_LIMIT) undo.removeFirst()
        redo.clear()
        _state.update { it.copy(canUndo = true, canRedo = false) }
    }

    private fun newId() = UUID.randomUUID().toString().take(8)

    private fun persist(masks: List<PlateMask>, reviewed: Boolean) {
        val id = listingId ?: return
        val pid = photoId ?: return
        listings.updatePhoto(id, pid) {
            // Conferida = o usuário viu as possíveis placas e decidiu (as não ocultadas não eram placa).
            if (reviewed) it.copy(masks = masks, reviewed = true, suspects = emptyList(), check = null)
            else it.copy(masks = masks)
        }
    }

    override fun onCleared() {
        if (listingId != null) {
            // Gravação final síncrona (arquivo pequeno): a última mudança não pode se perder no debounce.
            // Abrir e sair do editor conta como foto conferida.
            if (!_state.value.loadFailed) persist(_state.value.masks, reviewed = true)
        } else {
            // Modo rápido: a captura temporária não é mais necessária.
            source?.let(tempStore::delete)
        }
        detector?.close()
    }
}
