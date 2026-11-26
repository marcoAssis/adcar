package br.app.king.plateoff.feature.compose

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.R
import br.app.king.plateoff.ui.theme.adCarChipColors
import br.app.king.plateoff.core.template.OutputFormat
import br.app.king.plateoff.core.template.TemplateMath
import br.app.king.plateoff.core.template.TemplatePalette
import br.app.king.plateoff.core.template.Templates

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComposeScreen(onBack: () -> Unit, onContinue: (() -> Unit)?) {
    val context = LocalContext.current
    val vm: ComposeViewModel = viewModel { ComposeViewModel(context.applicationContext as Application, createSavedStateHandle()) }
    val state by vm.state.collectAsStateWithLifecycle()

    BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val controlsMax = maxHeight * 0.45f
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
                Text(stringResource(R.string.compose_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            }
            // Prévia grande no formato em foco.
            Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                val preview = state.preview
                if (state.loading || preview == null) {
                    CircularProgressIndicator()
                } else {
                    val image = remember(preview) { preview.asImageBitmap() }
                    Image(
                        image,
                        contentDescription = stringResource(Templates.byId(state.templateId).nameRes) + " · " + state.previewFormat.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.aspectRatio(state.previewFormat.aspect, matchHeightConstraintsFirst = state.previewFormat.aspect < 1f)
                            .clip(RoundedCornerShape(8.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                    )
                }
            }
            if (state.formats.size > 1) {
                FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    state.formats.forEach { f ->
                        FilterChip(colors = adCarChipColors(), selected = f == state.previewFormat, onClick = { vm.showFormat(f) }, label = { Text(f.label) })
                    }
                }
            }
            Column(Modifier.fillMaxWidth().heightIn(max = controlsMax).verticalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
                SectionTitle(stringResource(R.string.template))
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(Templates.all, key = { it.id }) { t ->
                        val selected = t.id == state.templateId
                        val name = stringResource(t.nameRes)
                        Column(
                            Modifier.width(92.dp).clip(RoundedCornerShape(10.dp)).clickable { vm.selectTemplate(t.id) }
                                .semantics { this.selected = selected; role = Role.RadioButton; contentDescription = name },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(state.previewFormat.aspect.coerceIn(0.5f, 1.4f)).clip(RoundedCornerShape(8.dp))
                                    .border(BorderStroke(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                state.thumbnails[t.id]?.let { b ->
                                    Image(remember(b) { b.asImageBitmap() }, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                            Text(name, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                SectionTitle(stringResource(R.string.color))
                FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TemplatePalette.accents.forEachIndexed { i, c ->
                        val selected = c == state.accent
                        val label = stringResource(R.string.color_option, i + 1)
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(Color(c))
                                .border(if (selected) 3.dp else 0.dp, MaterialTheme.colorScheme.onBackground, CircleShape)
                                .clickable { vm.selectAccent(c) }
                                .semantics { this.selected = selected; role = Role.RadioButton; contentDescription = label },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) Icon(Icons.Outlined.Check, null, tint = Color(TemplateMath.onColor(c)))
                        }
                    }
                }
                SectionTitle(stringResource(R.string.formats))
                FlowRow(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutputFormat.entries.forEach { f ->
                        FilterChip(colors = adCarChipColors(), selected = f in state.formats, onClick = { vm.toggleFormat(f) }, label = { Text(f.label) })
                    }
                }
            }
            if (onContinue != null) {
                Button(onClick = onContinue, enabled = !state.loading, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(R.string.continue_action), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) =
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp))
