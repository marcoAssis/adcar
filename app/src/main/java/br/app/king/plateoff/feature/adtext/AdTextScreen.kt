package br.app.king.plateoff.feature.adtext

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.app.king.plateoff.R
import br.app.king.plateoff.ui.theme.adCarChipColors
import br.app.king.plateoff.core.copy.AdLanguages

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdTextScreen(onBack: () -> Unit, onContinue: (() -> Unit)?) {
    val context = LocalContext.current
    val vm: AdTextViewModel = viewModel { AdTextViewModel(context.applicationContext as Application, createSavedStateHandle()) }
    val state by vm.state.collectAsStateWithLifecycle()
    // Ação pendente de confirmação quando há edições: trocar idioma (código) ou regenerar ("").
    var confirm by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.adtext_title), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }
        if (state.loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.adtext_language), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(top = 4.dp, bottom = 4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AdLanguages.supported.forEach { lang ->
                        FilterChip(
                            colors = adCarChipColors(),
                            selected = lang == state.language,
                            onClick = {
                                if (lang == state.language) return@FilterChip
                                if (state.edited) confirm = lang else vm.setLanguage(lang)
                            },
                            label = { Text(AdLanguages.displayName(lang)) },
                        )
                    }
                }
                Text(stringResource(R.string.adtext_language_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                val copiedMsg = stringResource(R.string.adtext_copied)
                OutlinedTextField(
                    value = state.title,
                    onValueChange = vm::editTitle,
                    label = { Text(stringResource(R.string.adtext_field_title)) },
                    trailingIcon = {
                        IconButton(onClick = { copyText(context, state.title, copiedMsg) }) { Icon(Icons.Outlined.ContentCopy, stringResource(R.string.adtext_copy_title)) }
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                OutlinedTextField(
                    value = state.body,
                    onValueChange = vm::editBody,
                    label = { Text(stringResource(R.string.adtext_field_body)) },
                    trailingIcon = {
                        IconButton(onClick = { copyText(context, state.body, copiedMsg) }) { Icon(Icons.Outlined.ContentCopy, stringResource(R.string.adtext_copy_body)) }
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                if (state.edited) {
                    Text(stringResource(R.string.adtext_edited), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                    TextButton(onClick = { confirm = "" }) {
                        Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
                        Text(stringResource(R.string.adtext_restore), modifier = Modifier.padding(start = 8.dp))
                    }
                }
                OutlinedButton(
                    onClick = { copyText(context, state.copy.full, copiedMsg) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.adtext_copy_all), modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
        if (onContinue != null) {
            Button(onClick = onContinue, enabled = !state.loading, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.continue_action), maxLines = 1, softWrap = false)
            }
        }
    }

    confirm?.let { pending ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(stringResource(R.string.adtext_replace_title)) },
            text = { Text(stringResource(R.string.adtext_replace_body)) },
            confirmButton = {
                TextButton(onClick = {
                    if (pending.isEmpty()) vm.restore() else vm.setLanguage(pending)
                    confirm = null
                }) { Text(stringResource(R.string.adtext_replace_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Copia para a área de transferência. Android 13+ já mostra a confirmação do sistema; antes disso, um aviso curto. */
internal fun copyText(context: Context, text: String, copiedMessage: String) {
    if (text.isBlank()) return
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.adtext_title), text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
}
