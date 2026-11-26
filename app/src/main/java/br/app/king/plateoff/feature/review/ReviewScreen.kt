package br.app.king.plateoff.feature.review

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.R
import br.app.king.plateoff.core.listing.ListingGoal
import br.app.king.plateoff.core.image.MaskedThumbnail
import br.app.king.plateoff.core.listing.ListingPhoto
import br.app.king.plateoff.core.listing.PhotoStatus
import br.app.king.plateoff.core.detection.PhotoCheck

@Composable
fun ReviewScreen(onBack: () -> Unit, onEditPhoto: (String) -> Unit, onContinue: ((ListingGoal) -> Unit)?) {
    val context = LocalContext.current
    val vm: ReviewViewModel = viewModel { ReviewViewModel(context.applicationContext as Application, createSavedStateHandle()) }
    val listing by vm.listing.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()

    LifecycleResumeEffect(Unit) {
        vm.refresh()
        vm.detectPending()
        onPauseOrDispose { }
    }

    val photos = listing?.photos.orEmpty()
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.review_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }
        progress?.let { p ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Text(stringResource(R.string.analyzing_progress, p.done, p.total), style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(progress = { if (p.total == 0) 0f else p.done / p.total.toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
        }
        val attention = photos.count { it.needsAttention }
        if (attention > 0 && progress == null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                    .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.medium).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(20.dp))
                Text(
                    pluralStringResource(R.plurals.review_attention, attention, attention),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
        Text(
            stringResource(R.string.review_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(photos, key = { _, p -> p.id }) { _, photo ->
                ReviewTile(vm, photo, onClick = { if (photo.status != PhotoStatus.PENDING) onEditPhoto(photo.id) })
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            Text(stringResource(R.string.review_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(horizontal = 4.dp))
            if (onContinue != null) {
                Button(onClick = { onContinue(listing?.goal ?: ListingGoal.FULL) }, enabled = progress == null && photos.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(stringResource(R.string.continue_action), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun ReviewTile(vm: ReviewViewModel, photo: ListingPhoto, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f)) {
            MaskedThumbnail(vm.repository.photoFile(vm.listingId, photo), photo.masks, Modifier.fillMaxSize(), maxSide = 512)
            if (photo.status == PhotoStatus.PENDING) {
                Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp), color = Color.White)
                }
            }
        }
        val needsAttention = photo.needsAttention
        val label = when {
            photo.status == PhotoStatus.PENDING -> stringResource(R.string.status_analyzing)
            needsAttention && photo.check == PhotoCheck.POSSIBLE_PLATE -> stringResource(R.string.status_check_possible)
            needsAttention && photo.check == PhotoCheck.NO_PLATE_EXTERIOR -> stringResource(R.string.status_check_none)
            needsAttention && photo.check == PhotoCheck.LOW_CONFIDENCE -> stringResource(R.string.status_check_low)
            photo.masks.isNotEmpty() -> pluralStringResource(R.plurals.masks_count, photo.masks.size, photo.masks.size)
            photo.status == PhotoStatus.DETECTION_UNAVAILABLE -> stringResource(R.string.status_manual)
            photo.status == PhotoStatus.DETECTION_FAILED -> stringResource(R.string.status_failed)
            else -> stringResource(R.string.status_none)
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                photo.reviewed -> Icon(Icons.Outlined.CheckCircle, stringResource(R.string.status_reviewed), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                needsAttention -> Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (needsAttention) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
    }
}
