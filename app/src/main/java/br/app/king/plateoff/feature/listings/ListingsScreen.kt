package br.app.king.plateoff.feature.listings

import android.text.format.DateUtils
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.ui.graphics.vector.ImageVector
import br.app.king.plateoff.core.listing.ListingGoal
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.R
import br.app.king.plateoff.core.image.MaskedThumbnail
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.ListingFormat

@Composable
fun ListingsScreen(
    onOpenListing: (String) -> Unit,
    onQuickBlur: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val vm: ListingsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf<Listing?>(null) }

    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        // Assinatura da marca (vetor do Brand Kit, não texto digitado) + configurações.
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(if (isSystemInDarkTheme()) R.drawable.adcar_logo_dark else R.drawable.adcar_logo_light),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = Modifier.width(124.dp),
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) }
        }
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "create") { CreateCard(onClick = { vm.create(ListingGoal.FULL, onOpenListing) }) }
                item(key = "shortcuts") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                        ShortcutCard(Icons.Outlined.Smartphone, stringResource(R.string.shortcut_story), stringResource(R.string.shortcut_story_body), Modifier.weight(1f).fillMaxHeight()) {
                            vm.create(ListingGoal.STORY, onOpenListing)
                        }
                        ShortcutCard(Icons.Outlined.PhotoLibrary, stringResource(R.string.shortcut_photos), stringResource(R.string.shortcut_photos_body), Modifier.weight(1f).fillMaxHeight()) {
                            vm.create(ListingGoal.PHOTOS, onOpenListing)
                        }
                    }
                }
                item(key = "quick") { QuickBlurCard(onQuickBlur) }
                item(key = "header") {
                    Text(
                        stringResource(R.string.listings_title), style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 12.dp),
                    )
                }
                if (state.listings.isEmpty()) {
                    item(key = "empty") {
                        Text(stringResource(R.string.listings_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(state.listings, key = { it.id }) { listing ->
                    ListingCard(listing, vm, onClick = { onOpenListing(listing.id) }, onDelete = { confirmDelete = listing })
                }
            }
        }
    }

    confirmDelete?.let { listing ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.delete_listing_title)) },
            text = { Text(stringResource(R.string.delete_listing_body)) },
            confirmButton = { TextButton(onClick = { vm.delete(listing.id); confirmDelete = null }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Ação principal da home: cobalto, ocupa a largura; o resto da tela é secundário (não parece um feed de classificados). */
@Composable
private fun CreateCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.create_listing), style = MaterialTheme.typography.headlineSmall)
                Text(stringResource(R.string.create_listing_body), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
            }
            Box(
                Modifier.padding(start = 12.dp).size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onPrimary),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Add, null, tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

/** Atalho real: cria o anúncio já com o objetivo (Story = só 9:16; Fotos = só fotos limpas). */
@Composable
private fun ShortcutCard(icon: ImageVector, title: String, body: String, modifier: Modifier, onClick: () -> Unit) {
    Card(onClick = onClick, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 10.dp))
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun QuickBlurCard(onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.BlurOn, null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.quick_blur), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(start = 12.dp))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ListingCard(listing: Listing, vm: ListingsViewModel, onClick: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Card(onClick = onClick, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            val cover = listing.cover
            val thumbModifier = Modifier.size(84.dp).clip(RoundedCornerShape(12.dp))
            if (cover != null) MaskedThumbnail(vm.repository.photoFile(listing.id, cover), cover.masks, thumbModifier)
            else Box(thumbModifier.then(Modifier.padding(0.dp))) { MaskedPlaceholder() }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    listing.vehicle.title.ifBlank { stringResource(R.string.listing_untitled) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                listing.vehicle.price?.let {
                    Text(ListingFormat.price(it, listing.vehicle.currency), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    when (listing.goal) {
                        ListingGoal.STORY -> stringResource(R.string.shortcut_story) + " · "
                        ListingGoal.PHOTOS -> stringResource(R.string.shortcut_photos) + " · "
                        ListingGoal.FULL -> ""
                    } + pluralStringResource(R.plurals.photo_count, listing.photos.size, listing.photos.size) + " · " +
                        if (System.currentTimeMillis() - listing.updatedAt < DateUtils.MINUTE_IN_MILLIS) stringResource(R.string.just_now)
                        else DateUtils.getRelativeTimeSpanString(listing.updatedAt).toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.listing_options)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete_listing)) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

@Composable
private fun MaskedPlaceholder() {
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)).padding(0.dp)) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) { drawRect(androidx.compose.ui.graphics.Color.Gray.copy(alpha = 0.2f)) }
    }
}
