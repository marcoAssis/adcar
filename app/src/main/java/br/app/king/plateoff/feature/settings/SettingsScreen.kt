package br.app.king.plateoff.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import br.app.king.plateoff.R
import br.app.king.plateoff.core.detection.DetectorConfig
import br.app.king.plateoff.core.detection.LiteRtPlateDetector
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.settings.AppSettings
import br.app.king.plateoff.core.settings.ExportSize
import br.app.king.plateoff.core.settings.SettingsStore
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    val settings by store.settings.collectAsState(initial = AppSettings())
    val scope = rememberCoroutineScope()
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    val modelSha = remember {
        LiteRtPlateDetector.readAssetText(context, LiteRtPlateDetector.CONFIG_ASSET)?.let { DetectorConfig.parse(it).sha256?.take(12) }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Section(stringResource(R.string.settings_default_style))
            RadioGroup(
                options = listOf(
                    MaskStyle.SOLID to stringResource(R.string.style_solid),
                    MaskStyle.PIXELATE to stringResource(R.string.style_pixelate),
                    MaskStyle.BLUR to stringResource(R.string.style_blur),
                ),
                selected = settings.defaultStyle,
                onSelect = { scope.launch { store.setDefaultStyle(it) } },
            )
            HorizontalDivider()

            Section(stringResource(R.string.settings_export_size))
            RadioGroup(
                options = listOf(
                    ExportSize.COMPACT to stringResource(R.string.export_compact),
                    ExportSize.STANDARD to stringResource(R.string.export_standard),
                    ExportSize.ORIGINAL to stringResource(R.string.export_original),
                ),
                selected = settings.exportSize,
                onSelect = { scope.launch { store.setExportSize(it) } },
            )
            HorizontalDivider()

            Section(stringResource(R.string.settings_distance_unit))
            RadioGroup(
                options = listOf("km" to stringResource(R.string.unit_km), "mi" to stringResource(R.string.unit_mi)),
                selected = settings.distanceUnit,
                onSelect = { scope.launch { store.setDistanceUnit(it) } },
            )
            HorizontalDivider()

            Section(stringResource(R.string.settings_language))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // Android 13+: seletor de idioma por app do sistema (locales gerados no build).
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }) { Text(stringResource(R.string.settings_language_open)) }
            } else {
                Body(stringResource(R.string.settings_language_system, stringResource(R.string.app_name)))
            }
            HorizontalDivider()

            Section(stringResource(R.string.settings_privacy))
            Body(stringResource(R.string.privacy_body, stringResource(R.string.app_name)))
            Body(stringResource(R.string.privacy_assistive))
            HorizontalDivider()

            Section(stringResource(R.string.settings_about))
            Body(stringResource(R.string.about_version, version))
            Body(modelSha?.let { stringResource(R.string.about_model, it) } ?: stringResource(R.string.about_model_none))
            Text(stringResource(R.string.about_licenses), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
            Body(stringResource(R.string.licenses_body))
        }
    }
}

@Composable
private fun Section(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))

@Composable
private fun Body(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)

@Composable
private fun <T> RadioGroup(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Column(Modifier.selectableGroup()) {
        options.forEach { (value, label) ->
            Row(
                Modifier.fillMaxWidth()
                    .selectable(selected = value == selected, onClick = { onSelect(value) }, role = Role.RadioButton)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = value == selected, onClick = null)
                Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}
