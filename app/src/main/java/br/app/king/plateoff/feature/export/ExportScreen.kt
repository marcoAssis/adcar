package br.app.king.plateoff.feature.export

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.R
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import br.app.king.plateoff.core.listing.CoverMode
import br.app.king.plateoff.core.storage.Exporter
import br.app.king.plateoff.feature.adtext.copyText

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportScreen(onBack: () -> Unit, onEditText: () -> Unit, onMakeFullAd: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val vm: ExportViewModel = viewModel { ExportViewModel(context.applicationContext as Application, createSavedStateHandle()) }
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    val failedMsg = stringResource(R.string.export_package_failed)
    val copiedMsg = stringResource(R.string.adtext_copied)
    val permissionMsg = stringResource(R.string.storage_permission_needed)
    val res = context.resources
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is ExportEvent.Saved -> snackbar.showSnackbar(res.getQuantityString(R.plurals.export_saved, e.count, e.count))
                is ExportEvent.Share -> context.startActivity(e.intent)
                ExportEvent.Failed -> snackbar.showSnackbar(failedMsg)
            }
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.saveAll()
    }
    fun save() {
        if (Exporter.needsLegacyPermission() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else vm.saveAll()
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
                Text(
                    stringResource(R.string.export_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDone) { Text(stringResource(R.string.export_done), maxLines = 1, softWrap = false) }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                if (state.failed) {
                    Text(failedMsg, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
                } else if (state.generating) {
                    Text(
                        stringResource(R.string.export_generating, state.images.size, state.total.coerceAtLeast(1)),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground,
                    )
                    LinearProgressIndicator(
                        progress = { if (state.total == 0) 0f else state.images.size / state.total.toFloat() },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                }

                if (state.unreadablePhotos > 0) {
                    Text(
                        pluralStringResource(R.plurals.export_unreadable, state.unreadablePhotos, state.unreadablePhotos),
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                CoverSection(state, vm)

                SectionTitle(stringResource(R.string.export_images))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.images.forEach { img ->
                        val included = img.isTemplate || state.includePhotos
                        Column(Modifier.width(96.dp).alpha(if (included) 1f else 0.35f), horizontalAlignment = Alignment.CenterHorizontally) {
                            val bmp = remember(img.thumbnail) { img.thumbnail.asImageBitmap() }
                            Image(
                                bmp, contentDescription = img.label, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(96.dp).clip(RoundedCornerShape(6.dp))
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
                            )
                            Text(img.label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onBackground)
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp)
                        .toggleable(value = state.autoEnhance, role = Role.Switch, enabled = !state.generating, onValueChange = vm::setAutoEnhance),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(stringResource(R.string.export_auto_enhance), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(stringResource(R.string.export_auto_enhance_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.autoEnhance, onCheckedChange = null, enabled = !state.generating)
                }
                if (state.hasNotes) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp)
                            .toggleable(value = state.showNotes, role = Role.Switch, enabled = !state.generating, onValueChange = vm::setShowNotes),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.export_show_notes), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).padding(end = 12.dp),
                        )
                        Switch(checked = state.showNotes, onCheckedChange = null, enabled = !state.generating)
                    }
                }
                if (state.photoCount > 0 && !state.photosOnly) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp)
                            .toggleable(value = state.includePhotos, role = Role.Switch, onValueChange = vm::setIncludePhotos),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            pluralStringResource(R.plurals.export_include_photos, state.photoCount, state.photoCount),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).padding(end = 12.dp),
                        )
                        Switch(checked = state.includePhotos, onCheckedChange = null)
                    }
                }

                if (state.photosOnly) {
                    // Fotos para marketplace: sem arte nem texto; dá para virar anúncio completo com as mesmas fotos.
                    Text(
                        stringResource(R.string.export_photos_only_note), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp),
                    )
                    TextButton(onClick = { vm.makeFullAd(onMakeFullAd) }, modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(stringResource(R.string.export_make_full_ad))
                    }
                } else {
                    SectionTitle(stringResource(R.string.adtext_title))
                    Card(Modifier.fillMaxWidth()) {
                        Text(
                            state.text.full, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { copyText(context, state.text.full, copiedMsg) }) {
                            Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp))
                            Text(stringResource(R.string.adtext_copy_all), modifier = Modifier.padding(start = 8.dp))
                        }
                        TextButton(onClick = onEditText) { Text(stringResource(R.string.export_edit_text)) }
                    }
                    Text(
                        stringResource(R.string.export_share_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val count = state.selected.size
                Button(
                    onClick = {
                        // Muitos apps ignoram o texto que vai junto: deixa copiado para colar na descrição.
                        if (!state.photosOnly) copyText(context, state.text.full, copiedMsg)
                        vm.shareAll()
                    },
                    enabled = state.ready && !state.busy, modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                    Text(pluralStringResource(R.plurals.export_share_all, count, count), modifier = Modifier.padding(start = 8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                OutlinedButton(onClick = ::save, enabled = state.ready && !state.busy && !state.alreadySaved, modifier = Modifier.fillMaxWidth()) {
                    Icon(if (state.alreadySaved) Icons.Outlined.Check else Icons.Outlined.Download, null, Modifier.size(18.dp))
                    Text(stringResource(if (state.alreadySaved) R.string.export_saved_all else R.string.export_save_all), modifier = Modifier.padding(start = 8.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 120.dp))
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))

/** Capa do pacote: foto escolhida (padrão) ou arte do AdCar com fotos e, se quiser, preço e dados. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CoverSection(state: ExportState, vm: ExportViewModel) {
    if (state.photoCount == 0) return
    SectionTitle(stringResource(R.string.cover_section))
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf(CoverMode.PHOTO to R.string.cover_photo, CoverMode.ART to R.string.cover_art).forEachIndexed { i, (mode, label) ->
            SegmentedButton(
                selected = state.coverMode == mode,
                onClick = { vm.setCoverMode(mode) },
                enabled = !state.generating,
                shape = SegmentedButtonDefaults.itemShape(i, 2),
                // Seleção em cobalto (Brand Kit), não o menta padrão do Material.
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) { Text(stringResource(label), maxLines = 1) }
        }
    }
    if (state.coverMode == CoverMode.PHOTO) {
        Text(stringResource(R.string.cover_photo_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.images.filter { it.kind == ImageKind.PHOTO }, key = { it.file.path }) { img ->
                val isCover = img.photoId == state.coverPhotoId
                val coverLabel = stringResource(R.string.cover)
                Box(
                    Modifier.size(84.dp).clip(RoundedCornerShape(10.dp))
                        .border(if (isCover) 3.dp else 1.dp, if (isCover) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                        .selectable(selected = isCover, enabled = !state.generating, role = Role.RadioButton, onClick = { img.photoId?.let(vm::setCoverPhoto) }),
                ) {
                    val bmp = remember(img.thumbnail) { img.thumbnail.asImageBitmap() }
                    Image(bmp, contentDescription = if (isCover) coverLabel else img.label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    if (isCover) {
                        Text(
                            coverLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.align(Alignment.TopStart).padding(4.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    } else {
        val art = state.images.firstOrNull { it.kind == ImageKind.COVER }
        Box(
            Modifier.fillMaxWidth().padding(top = 8.dp).aspectRatio(4f / 3f).clip(RoundedCornerShape(10.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (art == null) CircularProgressIndicator()
            else Image(remember(art.thumbnail) { art.thumbnail.asImageBitmap() }, contentDescription = stringResource(R.string.cover_art), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp)
                .toggleable(value = state.coverArtInfo, role = Role.Switch, enabled = !state.generating, onValueChange = vm::setCoverArtInfo),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.cover_art_info), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f).padding(end = 12.dp))
            Switch(checked = state.coverArtInfo, onCheckedChange = null, enabled = !state.generating)
        }
        Text(stringResource(R.string.cover_art_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
