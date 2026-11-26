package br.app.king.plateoff.feature.photos

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.R
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import br.app.king.plateoff.ui.theme.adCarChipColors
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.ui.text.style.TextOverflow
import br.app.king.plateoff.core.listing.PhotoAngle
import br.app.king.plateoff.core.listing.PhotoGuide
import br.app.king.plateoff.core.listing.VehicleType
import br.app.king.plateoff.core.image.MaskedThumbnail
import br.app.king.plateoff.core.listing.ListingPhoto
import br.app.king.plateoff.core.listing.ListingRepository

@Composable
fun photosViewModel(): PhotosViewModel {
    val context = LocalContext.current
    return viewModel { PhotosViewModel(context.applicationContext as Application, createSavedStateHandle()) }
}

/** Launcher do Photo Picker com seleção múltipla (o repositório aplica o limite de fotos). */
@Composable
fun rememberMultiPhotoPicker(onPicked: (List<android.net.Uri>) -> Unit) =
    rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(ListingRepository.MAX_PHOTOS), onPicked)

val ImageOnlyRequest get() = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotosScreen(onBack: () -> Unit, onOpenCamera: (PhotoAngle?) -> Unit, onOpenNotes: (String) -> Unit, onContinue: (() -> Unit)?) {
    val vm = photosViewModel()
    val listing by vm.listing.collectAsStateWithLifecycle()
    val working by vm.working.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberMultiPhotoPicker(vm::import)
    val failedMsg = stringResource(R.string.import_failed_some)
    val fullMsg = stringResource(R.string.photos_full, ListingRepository.MAX_PHOTOS)

    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        vm.events.collect { e ->
            snackbar.showSnackbar(if (e is PhotosEvent.LimitReached) fullMsg else failedMsg)
        }
    }
    val back = { vm.discardIfEmpty(); onBack() }
    BackHandler(onBack = back)

    val photos = listing?.photos.orEmpty()
    val full = photos.size >= ListingRepository.MAX_PHOTOS

    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = back) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
                Text(
                    stringResource(R.string.photos_title) + "  ${photos.size}/${ListingRepository.MAX_PHOTOS}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            // Guia de ângulos: cabeçalho + fotos (com o ângulo sugerido da posição) + espaços dos ângulos que faltam.
            val type = listing?.vehicle?.type ?: VehicleType.CAR
            val focus by vm.focus.collectAsStateWithLifecycle()
            val l = listing
            val captured = if (l != null) PhotoGuide.captured(l) else emptySet()
            val skipped = if (l != null) PhotoGuide.skipped(l) else emptySet()
            val recommended = PhotoGuide.recommended(type)
            // Ângulo no cartão: o escolhido no roteiro, senão a próxima recomendada pendente.
            val current = focus ?: l?.let { PhotoGuide.pending(it).firstOrNull() }
            val shoot: (PhotoAngle?) -> Unit = { a -> vm.focusOn(null); onOpenCamera(a) }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "type", span = { GridItemSpan(maxLineSpan) }) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VehicleType.entries.forEach { t ->
                            FilterChip(colors = adCarChipColors(), selected = t == type, onClick = { vm.setType(t) }, label = { Text(stringResource(t.typeLabelRes)) })
                        }
                    }
                }
                item(key = "guided", span = { GridItemSpan(maxLineSpan) }) {
                    GuidedCaptureCard(
                        type = type, current = current,
                        progress = l?.let { PhotoGuide.progress(it) } ?: 0, total = recommended.size,
                        currentCaptured = current != null && current in captured,
                        // Refazer funciona mesmo com 10 fotos (substitui); ângulo novo exige espaço.
                        enabled = !working && (!full || (current != null && current in captured)),
                        onShoot = shoot,
                        onSkip = { a -> vm.skip(a) },
                    )
                }
                item(key = "route", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        SectionLabel(stringResource(R.string.guide_route))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(recommended, key = { it.id }) { a ->
                                val photo = photos.firstOrNull { it.angle == a.id }
                                RouteItem(
                                    angle = a, type = type,
                                    state = when { photo != null -> RouteState.DONE; a in skipped -> RouteState.SKIPPED; else -> RouteState.PENDING },
                                    selected = a == current,
                                    onClick = { if (a in skipped) vm.unskip(a); vm.focusOn(a) },
                                ) { m -> if (photo != null) MaskedThumbnail(vm.repository.photoFile(vm.listingId, photo), photo.masks, m) }
                            }
                        }
                        Text(stringResource(R.string.guide_why), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    }
                }
                item(key = "optional", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        SectionLabel(stringResource(R.string.guide_optional))
                        OptionalAngles(PhotoGuide.optional(type), captured, enabled = !full && !working, onShoot = shoot)
                    }
                }
                if (photos.isNotEmpty()) {
                    item(key = "photos-title", span = { GridItemSpan(maxLineSpan) }) { SectionLabel(stringResource(R.string.guide_your_photos)) }
                }
                itemsIndexed(photos, key = { _, p -> p.id }) { index, photo ->
                    PhotoTile(vm, photo, index, photos.size, PhotoAngle.byId(photo.angle), onNotes = { onOpenNotes(photo.id) })
                }
                item(key = "limit", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(R.string.photos_limit, ListingRepository.MIN_PHOTOS, ListingRepository.MAX_PHOTOS), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
            val missing = ListingRepository.MIN_PHOTOS - photos.size
            if (missing > 0) {
                Text(
                    pluralStringResource(R.plurals.photos_need_more, missing, missing), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedButton(onClick = { onOpenCamera(null) }, enabled = !full && !working, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.camera), maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp))
                }
                OutlinedButton(onClick = { picker.launch(ImageOnlyRequest) }, enabled = !full && !working, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.gallery), maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp))
                }
                if (onContinue != null) {
                    Button(onClick = onContinue, enabled = photos.size >= ListingRepository.MIN_PHOTOS && !working, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.continue_action), maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        if (working) {
            Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp))
    }
}

@Composable
private fun PhotoTile(vm: PhotosViewModel, photo: ListingPhoto, index: Int, count: Int, angle: PhotoAngle?, onNotes: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp))) {
        MaskedThumbnail(vm.repository.photoFile(vm.listingId, photo), photo.masks, Modifier.fillMaxSize())
        if (photo.notes.isNotEmpty()) {
            val notesLabel = pluralStringResource(R.plurals.photo_notes_count, photo.notes.size, photo.notes.size)
            Row(
                Modifier.align(Alignment.BottomEnd).padding(bottom = 28.dp, end = 6.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                    .semantics(mergeDescendants = true) { contentDescription = notesLabel },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.EditNote, null, Modifier.size(14.dp), tint = Color.White)
                Text("${photo.notes.size}", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 2.dp))
            }
        }
        if (angle != null) {
            // Ângulo sugerido para esta posição (a ordem das fotos é a ordem do anúncio).
            Text(
                stringResource(angle.labelRes), color = Color.White, style = MaterialTheme.typography.labelSmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Text(
            if (index == 0) stringResource(R.string.cover) else "${index + 1}",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                .background(if (index == 0) MaterialTheme.colorScheme.primary else Color(0x99000000), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
        Box(Modifier.align(Alignment.TopEnd)) {
            IconButton(
                onClick = { menu = true },
                modifier = Modifier.padding(4.dp).size(36.dp),
                colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0x99000000)),
            ) {
                Icon(Icons.Outlined.MoreVert, stringResource(R.string.photo_options), tint = Color.White)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (index > 0) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.make_cover)) }, onClick = { menu = false; vm.setCover(photo.id) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_earlier)) }, onClick = { menu = false; vm.move(photo.id, index - 1) })
                }
                if (index < count - 1) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.move_later)) }, onClick = { menu = false; vm.move(photo.id, index + 1) })
                }
                DropdownMenuItem(text = { Text(stringResource(R.string.photo_notes_menu)) }, onClick = { menu = false; onNotes() })
                DropdownMenuItem(text = { Text(stringResource(R.string.delete_photo)) }, onClick = { menu = false; vm.remove(photo.id) })
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 8.dp, bottom = 8.dp))
