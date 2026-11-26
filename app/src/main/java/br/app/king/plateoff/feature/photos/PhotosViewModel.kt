package br.app.king.plateoff.feature.photos

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.core.listing.PhotoAngle
import br.app.king.plateoff.core.listing.VehicleType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface PhotosEvent {
    data object ImportFailedSome : PhotosEvent
    data object LimitReached : PhotosEvent
}

/** Fotos de um anúncio: importar, capturar, reordenar, excluir. Compartilhado pela tela de fotos e pela câmera do anúncio. */
class PhotosViewModel(app: Application, savedState: SavedStateHandle) : AndroidViewModel(app) {

    companion object {
        const val ARG_ID = "listingId"
        /** Ângulo-alvo ao abrir a câmera (opcional; vazio = próxima recomendada pendente ou foto livre). */
        const val ARG_ANGLE = "angle"
    }

    /** Ângulo pedido na abertura da câmera. */
    val initialAngle: PhotoAngle? = PhotoAngle.byId(savedState[ARG_ANGLE])

    /** Ângulo escolhido no roteiro (para fotografar fora de ordem, refazer ou retomar um pulado). */
    private val _focus = MutableStateFlow<PhotoAngle?>(null)
    val focus: StateFlow<PhotoAngle?> = _focus.asStateFlow()

    fun focusOn(angle: PhotoAngle?) { _focus.value = angle }

    val listingId: String = requireNotNull(savedState[ARG_ID])
    val repository = ListingRepository(app)

    private val _listing = MutableStateFlow<Listing?>(null)
    val listing: StateFlow<Listing?> = _listing.asStateFlow()
    private val _working = MutableStateFlow(false)
    val working: StateFlow<Boolean> = _working.asStateFlow()
    private val _events = Channel<PhotosEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        _listing.value = withContext(Dispatchers.IO) { repository.get(listingId) }
    }

    fun newCaptureFile(): File = repository.newPhotoFile(listingId)

    /** Foto da câmera, marcada com o ângulo do roteiro (refazer substitui a anterior do mesmo ângulo). */
    fun addCaptured(file: File, angle: PhotoAngle? = null) = viewModelScope.launch {
        val updated = withContext(Dispatchers.IO) { repository.addPhoto(listingId, file, angle?.id) }
        if (updated == null) _events.send(PhotosEvent.LimitReached) else _listing.value = updated
    }

    /** Pula um ângulo recomendado (pode ser retomado tocando nele no roteiro). */
    fun skip(angle: PhotoAngle) {
        if (_focus.value == angle) _focus.value = null
        mutate { repository.setSkipped(listingId, angle.id, true) }
    }

    fun unskip(angle: PhotoAngle) = mutate { repository.setSkipped(listingId, angle.id, false) }

    fun import(uris: List<Uri>) = viewModelScope.launch {
        if (uris.isEmpty()) return@launch
        _working.value = true
        var failed = 0
        var full = false
        withContext(Dispatchers.IO) {
            val resolver = getApplication<Application>().contentResolver
            for (uri in uris) {
                val result = runCatching { resolver.openInputStream(uri)?.use { repository.importPhoto(listingId, it) } }
                val listing = result.getOrNull()
                when {
                    result.isFailure -> failed++
                    listing == null -> { full = true; break }
                    // Arquivo que não é imagem legível (corrompido, formato não suportado): recusa já na entrada.
                    !isReadableImage(repository.photoFile(listingId, listing.photos.last())) -> {
                        repository.removePhoto(listingId, listing.photos.last().id)
                        failed++
                    }
                }
            }
        }
        refresh().join()
        _working.value = false
        if (full) _events.send(PhotosEvent.LimitReached) else if (failed > 0) _events.send(PhotosEvent.ImportFailedSome)
    }

    /** Tipo do veículo escolhido no guia de fotos (muda os ângulos sugeridos e já vale no cadastro). */
    fun setType(type: VehicleType) = mutate { repository.update(listingId) { it.copy(vehicle = it.vehicle.copy(type = type)) } }

    /** O usuário escolhe a capa (fica em 1º e o roteiro guiado não a desloca). */
    fun setCover(photoId: String) = mutate { repository.setCover(listingId, photoId) }

    fun remove(photoId: String) = mutate { repository.removePhoto(listingId, photoId) }

    fun move(photoId: String, toIndex: Int) = mutate { repository.movePhoto(listingId, photoId, toIndex) }

    /** Anúncio recém-criado e abandonado sem nada: não deixa rascunho vazio na lista. */
    fun discardIfEmpty() {
        val l = _listing.value ?: return
        if (l.photos.isEmpty() && l.vehicle.title.isBlank() && l.vehicle.price == null) {
            viewModelScope.launch(Dispatchers.IO) { repository.delete(listingId) }
        }
    }

    private fun mutate(block: () -> Listing?) = viewModelScope.launch {
        withContext(Dispatchers.IO) { block() }?.let { _listing.value = it }
    }

    private fun isReadableImage(file: File): Boolean {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(file.path, o)
        return o.outWidth > 0 && o.outHeight > 0
    }
}
