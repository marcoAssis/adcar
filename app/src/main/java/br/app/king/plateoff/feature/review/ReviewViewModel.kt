package br.app.king.plateoff.feature.review

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.core.detection.DetectionMasks
import br.app.king.plateoff.core.detection.DetectionResult
import br.app.king.plateoff.core.detection.DetectionReview
import br.app.king.plateoff.core.detection.PhotoCheck
import br.app.king.plateoff.core.geometry.PlateMask
import br.app.king.plateoff.core.listing.PhotoAngle
import br.app.king.plateoff.core.detection.PlateDetector
import br.app.king.plateoff.core.detection.PlateDetectors
import br.app.king.plateoff.core.image.ImageLoader
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.listing.PhotoStatus
import br.app.king.plateoff.core.settings.AppSettings
import br.app.king.plateoff.core.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Progresso da detecção: [done] de [total] fotos pendentes analisadas. */
data class DetectionProgress(val done: Int, val total: Int)

/**
 * Revisão de placas do anúncio: roda o detector em todas as fotos ainda não analisadas (uma por vez, com o mesmo
 * tamanho de prévia do editor) e grava máscaras + status no rascunho.
 */
class ReviewViewModel(
    app: Application,
    savedState: SavedStateHandle,
    private val detectorFactory: (Application) -> PlateDetector = PlateDetectors::create,
) : AndroidViewModel(app) {

    companion object {
        const val ARG_ID = "listingId"
        private const val PREVIEW_MAX_SIDE = 2048
    }

    val listingId: String = requireNotNull(savedState[ARG_ID])
    val repository = ListingRepository(app)

    private val _listing = MutableStateFlow<Listing?>(null)
    val listing: StateFlow<Listing?> = _listing.asStateFlow()
    private val _progress = MutableStateFlow<DetectionProgress?>(null)
    val progress: StateFlow<DetectionProgress?> = _progress.asStateFlow()
    private var detection: Job? = null

    init {
        refresh()
        detectPending()
    }

    fun refresh() = viewModelScope.launch {
        _listing.value = withContext(Dispatchers.IO) { repository.get(listingId) }
    }

    /** Também chamado ao voltar para a tela (fotos novas podem ter entrado). */
    fun detectPending() {
        if (detection?.isActive == true) return
        detection = viewModelScope.launch {
            val pending = withContext(Dispatchers.IO) { repository.get(listingId) }?.photos
                ?.filter { it.status == PhotoStatus.PENDING }.orEmpty()
            if (pending.isEmpty()) return@launch
            val style = runCatching { SettingsStore(getApplication()).settings.first() }.getOrDefault(AppSettings()).defaultStyle
            _progress.value = DetectionProgress(0, pending.size)
            val detector = withContext(Dispatchers.Default) { detectorFactory(getApplication()) }
            try {
                pending.forEachIndexed { i, photo ->
                    withContext(Dispatchers.Default) {
                        val file = repository.photoFile(listingId, photo)
                        val loaded = runCatching { ImageLoader.load(file, PREVIEW_MAX_SIDE) }.getOrNull()
                        var check: PhotoCheck? = null
                        var suspects = emptyList<PlateMask>()
                        val (status, masks) = if (loaded == null) {
                            PhotoStatus.DETECTION_FAILED to emptyList()
                        } else {
                            val w = loaded.bitmap.width
                            val h = loaded.bitmap.height
                            val result = try { detector.detect(loaded.bitmap) } catch (e: Exception) { DetectionResult.Failure(e) }
                            loaded.bitmap.recycle()
                            when (result) {
                                is DetectionResult.Success -> {
                                    check = DetectionReview.check(result.plates, result.suspects, PhotoAngle.byId(photo.angle))
                                    suspects = DetectionMasks.from(result.suspects, w, h, style)
                                    val m = DetectionMasks.from(result.plates, w, h, style)
                                    (if (m.isEmpty()) PhotoStatus.NO_PLATES else PhotoStatus.PLATES_FOUND) to m
                                }
                                DetectionResult.ModelUnavailable -> PhotoStatus.DETECTION_UNAVAILABLE to emptyList()
                                is DetectionResult.Failure -> PhotoStatus.DETECTION_FAILED to emptyList()
                            }
                        }
                        // Só preenche se a foto ainda está pendente: nunca sobrescreve máscaras feitas pelo usuário.
                        repository.updatePhoto(listingId, photo.id) {
                            if (it.status != PhotoStatus.PENDING || it.reviewed) it else it.copy(status = status, masks = it.masks + masks, check = check, suspects = suspects)
                        }
                    }
                    _progress.value = DetectionProgress(i + 1, pending.size)
                    refresh()
                }
            } finally {
                detector.close()
                _progress.value = null
            }
        }
    }
}
