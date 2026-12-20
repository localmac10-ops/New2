package com.recipeatlas.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.recipeatlas.R
import com.recipeatlas.domain.Diet
import com.recipeatlas.ui.art.DishArt
import com.recipeatlas.ui.common.HeadlineDiets
import com.recipeatlas.ui.common.dietLabel
import kotlinx.coroutines.launch

/** First launch: one screen, optional diet choice, no account. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen() {
    val c = rememberContainer()
    var picked by rememberSaveable { mutableStateOf(setOf<Diet>()) }

    fun finish(diets: Set<Diet>) = c.appScope.launch {
        c.settings.setDiets(diets)
        c.settings.setOnboarded(true)
    }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("bowl" to "main", "tray" to "main", "glass" to "drink").forEachIndexed { i, (vessel, course) ->
                DishArt("welcome-$i", vessel, emptyList(), course, Modifier.size(if (i == 1) 120.dp else 88.dp).clip(RoundedCornerShape(20.dp)))
            }
        }
        Text(stringResource(R.string.onboard_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(stringResource(R.string.onboard_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        // Language first: many people read their own language better than the phone's.
        Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
        val lang = AppCompatDelegate.getApplicationLocales().get(0)?.language ?: LocalConfiguration.current.locales[0].language
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
            AppLanguages.forEach { tag ->
                FilterChip(tag == lang, { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }, label = { Text(languageName(tag)) })
            }
        }
        Text(stringResource(R.string.lang_quality_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.onboard_diet), style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), modifier = Modifier.fillMaxWidth()) {
            HeadlineDiets.forEach { d ->
                FilterChip(d in picked, { picked = if (d in picked) picked - d else picked + d }, label = { Text(stringResource(dietLabel(d))) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { finish(picked) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.onboard_start)) }
        TextButton(onClick = { finish(emptySet()) }) { Text(stringResource(R.string.onboard_skip)) }
    }
}
