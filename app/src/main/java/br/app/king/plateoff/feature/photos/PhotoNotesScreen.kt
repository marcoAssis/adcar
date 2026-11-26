package br.app.king.plateoff.feature.photos

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.R
import br.app.king.plateoff.core.listing.PhotoAngle
import br.app.king.plateoff.core.listing.PhotoNote

private val PhotoAngle?.exampleRes get() = when (this) {
    PhotoAngle.ENGINE -> R.string.note_example_engine
    PhotoAngle.DASHBOARD -> R.string.note_example_dashboard
    PhotoAngle.DETAILS -> R.string.note_example_details
    PhotoAngle.FRONT_SEATS, PhotoAngle.REAR_SEATS -> R.string.note_example_interior
    PhotoAngle.TRUNK -> R.string.note_example_trunk
    PhotoAngle.CARGO -> R.string.note_example_cargo
    else -> R.string.note_example_default
}

/** Edição em andamento: destaque existente ([id]) ou novo no ponto ([x], [y]). */
private data class NoteDraft(val id: String?, val x: Float, val y: Float, val text: String)

/**
 * Destaques opcionais na foto: tocar num ponto e escrever a especificação (com sugestões do que já foi preenchido).
 * A prévia usa o mesmo desenho da exportação.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoNotesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val vm: PhotoNotesViewModel = viewModel { PhotoNotesViewModel(context.applicationContext as Application, createSavedStateHandle()) }
    val state by vm.state.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf<NoteDraft?>(null) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.notes_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }
        val preview = state.preview
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).onSizeChanged { box = it },
            contentAlignment = Alignment.Center,
        ) {
            when {
                state.failed -> Text(stringResource(R.string.export_package_failed), color = MaterialTheme.colorScheme.error)
                preview == null -> CircularProgressIndicator()
                else -> {
                    val image = remember(preview) { preview.asImageBitmap() }
                    Image(
                        image, contentDescription = stringResource(R.string.notes_help), contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().pointerInput(preview, state.notes.size) {
                            detectTapGestures { tap ->
                                // Converte o toque para coordenadas da foto (ContentScale.Fit: centralizada, sem corte).
                                val iw = preview.width.toFloat(); val ih = preview.height.toFloat()
                                val scale = minOf(box.width / iw, box.height / ih)
                                val ox = (box.width - iw * scale) / 2f; val oy = (box.height - ih * scale) / 2f
                                val x = (tap.x - ox) / (iw * scale); val y = (tap.y - oy) / (ih * scale)
                                if (x !in 0f..1f || y !in 0f..1f) return@detectTapGestures
                                val near = vm.noteNear(x, y, iw / ih)
                                draft = when {
                                    near != null -> NoteDraft(near.id, near.x, near.y, near.text)
                                    state.canAdd -> NoteDraft(null, x, y, "")
                                    else -> null
                                }
                            }
                        },
                    )
                }
            }
        }
        Column(Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.notes_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer),
                shape = MaterialTheme.shapes.medium,
            ) { Text(stringResource(R.string.notes_why), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp)) }
            if (state.notes.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.notes.forEach { n ->
                        InputChip(selected = false, onClick = { draft = NoteDraft(n.id, n.x, n.y, n.text) }, label = { Text(n.text, maxLines = 1) })
                    }
                }
            }
            Text(
                stringResource(R.string.notes_limit, PhotoNote.MAX_PER_PHOTO), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.done)) }
        }
    }

    draft?.let { d ->
        var text by rememberSaveable(d.id, d.x, d.y) { mutableStateOf(d.text) }
        AlertDialog(
            onDismissRequest = { draft = null },
            title = { Text(stringResource(R.string.notes_edit_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it.take(PhotoNote.MAX_LENGTH) },
                        label = { Text(stringResource(R.string.notes_field)) },
                        placeholder = { Text(stringResource(R.string.notes_example, stringResource(state.angle.exampleRes))) },
                        supportingText = { Text("${text.length}/${PhotoNote.MAX_LENGTH}") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.suggestions.isNotEmpty()) {
                        Text(stringResource(R.string.notes_suggestions), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.suggestions.forEach { s -> SuggestionChip(onClick = { text = s }, label = { Text(s, maxLines = 1) }) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.save(d.id, d.x, d.y, text); draft = null }, enabled = text.isNotBlank()) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                Row {
                    if (d.id != null) TextButton(onClick = { vm.delete(d.id); draft = null }) { Text(stringResource(R.string.delete)) }
                    TextButton(onClick = { draft = null }) { Text(stringResource(R.string.cancel)) }
                }
            },
        )
    }
}
