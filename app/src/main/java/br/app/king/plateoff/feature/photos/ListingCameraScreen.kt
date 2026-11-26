package br.app.king.plateoff.feature.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.app.king.plateoff.R
import br.app.king.plateoff.core.listing.PhotoGuide
import br.app.king.plateoff.core.listing.PhotoAngle
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import br.app.king.plateoff.core.listing.ListingRepository
import br.app.king.plateoff.feature.camera.CameraView
import br.app.king.plateoff.feature.camera.ScrimColor

/** Câmera do anúncio: várias fotos seguidas, gravadas direto na pasta privada do anúncio. */
@Composable
fun ListingCameraScreen(onDone: () -> Unit) {
    val vm = photosViewModel()
    val listing by vm.listing.collectAsStateWithLifecycle()
    val working by vm.working.collectAsStateWithLifecycle()
    val message = remember { mutableStateOf<Int?>(null) }
    val picker = rememberMultiPhotoPicker(vm::import)
    val count = listing?.photos?.size ?: 0
    val full = count >= ListingRepository.MAX_PHOTOS
    // Ângulo-alvo: o pedido ao abrir; sem pedido, a próxima recomendada pendente.
    var target by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.Saver<PhotoAngle?, String>({ it?.id ?: "" }, { PhotoAngle.byId(it) })) {
        mutableStateOf(vm.initialAngle)
    }
    var resolved by rememberSaveable { mutableStateOf(vm.initialAngle != null) }
    LaunchedEffect(listing) {
        val l = listing
        if (!resolved && l != null) { target = PhotoGuide.pending(l).firstOrNull(); resolved = true }
    }

    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            message.value = if (e is PhotosEvent.LimitReached) R.string.photos_full_short else R.string.import_failed_some
        }
    }
    LaunchedEffect(full) { if (full) message.value = R.string.photos_full_short }

    CameraView(
        newCaptureFile = vm::newCaptureFile,
        onCaptured = { file ->
            val shot = target
            vm.addCaptured(file, shot)
            // Avança para a próxima recomendada pendente (ou foto livre, se acabaram ou se era um ângulo extra).
            target = listing?.let { l -> if (shot == null || shot in PhotoGuide.recommended(l.vehicle.type)) PhotoGuide.nextAfter(l, shot) else null }
        },
        onGallery = { picker.launch(ImageOnlyRequest) },
        message = message,
        working = working || full,
        topStart = {
            IconButton(onClick = onDone, modifier = Modifier.background(ScrimColor, CircleShape)) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White)
            }
        },
        topHint = {
            val l = listing
            if (l != null && !full) {
                val type = l.vehicle.type
                val recommended = PhotoGuide.recommended(type)
                val isRecommended = target in recommended && target !in PhotoGuide.captured(l)
                CameraGuideHint(
                    type, target,
                    progressText = if (target in recommended) stringResource(R.string.guide_progress, PhotoGuide.progress(l), recommended.size) else null,
                    onSkip = if (isRecommended) ({ val t = target!!; vm.skip(t); target = PhotoGuide.nextAfter(l, t) }) else null,
                )
            }
        },
        bottomEnd = {
            TextButton(onClick = onDone, modifier = Modifier.background(ScrimColor, RoundedCornerShape(50))) {
                Text(stringResource(R.string.done_count, count), color = Color.White)
            }
        },
    )
}
