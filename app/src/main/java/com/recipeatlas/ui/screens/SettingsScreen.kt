package com.recipeatlas.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.recipeatlas.R
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.data.prefs.ThemeMode
import com.recipeatlas.domain.Currency
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.UnitSystem
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.dietLabel
import kotlinx.coroutines.launch
import java.util.Locale

/** Languages the UI ships in (keep in sync with res/xml/locales_config.xml). Names are shown in their own script. */
val AppLanguages = listOf("en", "hi", "bn", "mr", "ta", "te", "gu", "kn", "ml", "pa", "es", "fr", "ar")

fun languageName(tag: String): String = Locale.forLanguageTag(tag).let { it.getDisplayName(it) }.replaceFirstChar { it.titlecase(Locale.forLanguageTag(tag)) }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(nav: Nav, settings: AppSettings) {
    val c = rememberContainer()
    val s = c.settings
    var langDialog by remember { mutableStateOf(false) }
    val currentLang = AppCompatDelegate.getApplicationLocales().get(0)?.language

    Scaffold(topBar = { BackTopBar(stringResource(R.string.settings), nav.back) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_language)) },
                supportingContent = { Text(currentLang?.let(::languageName) ?: stringResource(R.string.settings_language_system)) },
                modifier = Modifier.clickable { langDialog = true },
            )
            HorizontalDivider()

            Header(R.string.settings_diet)
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Diet.entries.forEach { d ->
                    FilterChip(
                        selected = d in settings.diets,
                        onClick = { c.appScope.launch { s.setDiets(if (d in settings.diets) settings.diets - d else settings.diets + d) } },
                        label = { Text(stringResource(dietLabel(d))) },
                    )
                }
            }

            Header(R.string.settings_units)
            Segmented(UnitSystem.entries, settings.unitSystem, {
                stringResource(when (it) { UnitSystem.ORIGINAL -> R.string.units_original; UnitSystem.METRIC -> R.string.units_metric; UnitSystem.US -> R.string.units_us })
            }) { c.appScope.launch { s.setUnits(it) } }

            Header(R.string.settings_currency)
            Segmented(Currency.entries, settings.currency, { it.name }) { c.appScope.launch { s.setCurrency(it) } }

            Header(R.string.settings_theme)
            Segmented(ThemeMode.entries, settings.theme, {
                stringResource(when (it) { ThemeMode.SYSTEM -> R.string.theme_system; ThemeMode.LIGHT -> R.string.theme_light; ThemeMode.DARK -> R.string.theme_dark })
            }) { c.appScope.launch { s.setTheme(it) } }

            HorizontalDivider(Modifier.padding(top = 16.dp))
            SwitchRow(R.string.settings_keep_screen_on, settings.keepScreenOn) { c.appScope.launch { s.setKeepScreenOn(it) } }
            Header(R.string.settings_tts_rate)
            var rate by remember(settings.ttsRate) { mutableFloatStateOf(settings.ttsRate) }
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Slider(rate, { rate = it }, Modifier.weight(1f), valueRange = 0.5f..2f, steps = 5,
                    onValueChangeFinished = { c.appScope.launch { s.setTtsRate(rate) } })
                Text("×%.2f".format(rate), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.labelLarge)
            }
            SwitchRow(R.string.pantry_assume_staples, settings.assumeStaples) { c.appScope.launch { s.setAssumeStaples(it) } }
            HorizontalDivider()
            SwitchRow(R.string.settings_auto_update, settings.autoUpdate) { c.appScope.launch { s.setAutoUpdate(it) } }
            if (settings.autoUpdate) SwitchRow(R.string.settings_wifi_only, settings.wifiOnly) { c.appScope.launch { s.setWifiOnly(it) } }
        }
    }

    if (langDialog) {
        AlertDialog(
            onDismissRequest = { langDialog = false },
            title = { Text(stringResource(R.string.settings_language)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    LangRow(stringResource(R.string.settings_language_system), currentLang == null) {
                        langDialog = false
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                    }
                    AppLanguages.forEach { tag ->
                        LangRow(languageName(tag), currentLang == tag) {
                            langDialog = false
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
                        }
                    }
                    Text(stringResource(R.string.lang_quality_note), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { langDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun LangRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, null)
        Text(label, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun Header(res: Int) {
    Text(stringResource(res), Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        options.forEachIndexed { i, o ->
            SegmentedButton(o == selected, { onSelect(o) }, SegmentedButtonDefaults.itemShape(i, options.size)) { Text(label(o)) }
        }
    }
}

@Composable
private fun SwitchRow(res: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(res)) },
        trailingContent = { Switch(checked, null) },
        modifier = Modifier.clickable { onChange(!checked) },
    )
}
