package com.recipeatlas.ui.screens

import android.Manifest
import android.os.Build
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.Catalog
import com.recipeatlas.data.RecipeDetail
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.StepMatch
import com.recipeatlas.domain.TimerDetector
import com.recipeatlas.timers.KitchenTimer
import com.recipeatlas.timers.KitchenTimers
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.AmountFormatter
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.rememberAmountFormatter
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CookScreen(nav: Nav, id: String, servings: Int, settings: AppSettings) {
    val c = rememberContainer()
    val loaded by recipeState(id)
    val catalog by catalogState()
    val r = loaded?.recipe
    val cat = catalog
    if (r == null || cat == null || r.steps.isEmpty()) {
        Column(Modifier.statusBarsPadding()) {
            IconButton(onClick = nav.back) { Icon(Icons.Filled.Close, stringResource(R.string.close)) }
            if (loaded != null) EmptyState(stringResource(if (cat == null) R.string.loading_content else R.string.recipe_missing))
        }
        return
    }
    val ctx = LocalContext.current
    val res = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val view = LocalView.current
    val fmt = rememberAmountFormatter()
    val pager = rememberPagerState { r.steps.size }
    val scope = rememberCoroutineScope()
    val timers by c.timers.timers.collectAsState()
    val now = c.timers.now.collectAsState()
    var speaking by rememberSaveable { mutableStateOf(false) }
    var finishDialog by remember { mutableStateOf(false) }
    var customTimer by remember { mutableStateOf(false) }

    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    // Read-aloud with on-device text-to-speech.
    val ttsHolder = remember { arrayOfNulls<TextToSpeech>(1) }
    var ttsReady by remember { mutableStateOf(false) }
    val unavailable = stringResource(R.string.tts_unavailable)
    DisposableEffect(Unit) {
        val tts = TextToSpeech(ctx) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
        ttsHolder[0] = tts
        onDispose { tts.stop(); tts.shutdown() }
    }
    LaunchedEffect(ttsReady, speaking, pager.currentPage, settings.ttsRate, locale) {
        val tts = ttsHolder[0] ?: return@LaunchedEffect
        if (!speaking) { tts.stop(); return@LaunchedEffect }
        if (!ttsReady) return@LaunchedEffect
        val lang = tts.setLanguage(locale)
        if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) tts.setLanguage(Locale.ENGLISH)
        tts.setSpeechRate(settings.ttsRate)
        tts.speak(r.steps[pager.currentPage].text, TextToSpeech.QUEUE_FLUSH, null, "step${pager.currentPage}")
    }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun startTimer(label: String, sec: Int) {
        if (Build.VERSION.SDK_INT >= 33 && !KitchenTimers.notificationsAllowed(ctx)) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        c.timers.start(label, sec)
    }

    val names = remember(cat) { ingredientNames(cat) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = nav.back) { Icon(Icons.Filled.Close, stringResource(R.string.close)) }
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(stringResource(R.string.step_x_of_y, pager.currentPage + 1, r.steps.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = {
                if (!ttsReady && !speaking) Toast.makeText(ctx, unavailable, Toast.LENGTH_SHORT).show()
                speaking = !speaking
            }) {
                Icon(if (speaking) Icons.AutoMirrored.Filled.VolumeUp else Icons.Filled.VolumeOff, stringResource(if (speaking) R.string.stop_reading else R.string.read_aloud))
            }
            IconButton(onClick = { customTimer = true }) { Icon(Icons.Filled.Timer, stringResource(R.string.custom_timer)) }
        }
        AtlasProgress((pager.currentPage + 1f) / r.steps.size, Modifier.fillMaxWidth())
        TimerBar(timers, now::value, onAdd = c.timers::addMinute, onCancel = c.timers::cancel)

        BoxWithConstraints(Modifier.weight(1f)) {
            val wide = maxWidth > 600.dp
            Row(Modifier.fillMaxSize()) {
                if (wide) {
                    LazyColumn(Modifier.width(300.dp).fillMaxHeight().padding(8.dp)) {
                        item { Text(stringResource(R.string.ingredients), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(8.dp)) }
                        items(r.lines) { l ->
                            Text("${lineText(l, r.servings, servings, settings.unitSystem, cat, fmt)}  ${cat.ingredientName(l.ingredientId)}", Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
                HorizontalPager(pager, Modifier.weight(1f).fillMaxHeight()) { page ->
                    StepPage(r, page, servings, settings, cat, fmt, names) { label, sec -> startTimer(label, sec) }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }, enabled = pager.currentPage > 0, modifier = Modifier.weight(1f).height(56.dp)) {
                Text(stringResource(R.string.previous))
            }
            val last = pager.currentPage == r.steps.size - 1
            Button(onClick = { if (last) finishDialog = true else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, modifier = Modifier.weight(1f).height(56.dp)) {
                Text(stringResource(if (last) R.string.finish else R.string.next), style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    if (finishDialog) CookedDialog(r, onDismiss = { finishDialog = false }) { rating, note ->
        finishDialog = false
        c.appScope.launch {
            val logId = c.user.logCook(r, cat.countries[r.country]?.region, Diet.toMask(r.diets))
            if (rating != null || note != null) c.user.rateCook(logId, rating, note)
        }
        Toast.makeText(ctx, res.getString(R.string.cooked_stamp, cat.countryName(r.country)), Toast.LENGTH_LONG).show()
        nav.back()
    }
    if (customTimer) CustomTimerDialog(onDismiss = { customTimer = false }) { min ->
        customTimer = false
        startTimer(r.title, min * 60)
    }
}

fun ingredientNames(cat: Catalog): Map<String, List<String>> =
    cat.ingredients.mapValues { (id, info) -> (listOf(info.name, id.replace('_', ' ')) + info.aka).distinct() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepPage(
    r: RecipeDetail, page: Int, servings: Int, settings: AppSettings, cat: Catalog, fmt: AmountFormatter,
    names: Map<String, List<String>>, onTimer: (String, Int) -> Unit,
) {
    val step = r.steps[page]
    val used = remember(step, r.lines) { StepMatch.ingredientsIn(step.text, r.lines, names) }
    val detected = remember(step) { TimerDetector.detect(step.text) }
    val timerOptions = buildList {
        step.timerSec?.let { add(it) }
        detected.forEach { if (it.seconds !in this) add(it.seconds) }
    }
    val label = stringResource(R.string.timer_label_step, page + 1)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Text(step.text, style = MaterialTheme.typography.headlineSmall, lineHeight = MaterialTheme.typography.headlineSmall.lineHeight)
        if (timerOptions.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                timerOptions.forEach { sec ->
                    AssistChip(onClick = { onTimer("${r.title} · $label", sec) },
                        label = { Text(stringResource(R.string.start_timer, TimerDetector.format(sec))) },
                        leadingIcon = { Icon(Icons.Filled.Timer, null, Modifier.size(18.dp)) })
                }
            }
        }
        if (used.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(stringResource(R.string.for_this_step), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    used.forEach { l ->
                        Text(
                            "• ${lineText(l, r.servings, servings, settings.unitSystem, cat, fmt)}  ${cat.ingredientName(l.ingredientId)}",
                            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimerBar(timers: List<KitchenTimer>, now: () -> Long, onAdd: (Int) -> Unit, onCancel: (Int) -> Unit) {
    AnimatedVisibility(timers.isNotEmpty()) { LazyRow(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
        items(timers, key = { it.id }) { t ->
            // The clock ticks four times a second: only a changed second redraws, and only this chip's label.
            val left by remember(t) { derivedStateOf { t.remainingSec(now()) } }
            InputChip(
                selected = t.done,
                onClick = { onAdd(t.id) },
                label = {
                    Column {
                        Text(t.label.substringAfterLast(" · "), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        Text(if (t.done) stringResource(R.string.timer_finished) else TimerDetector.format(left), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                },
                leadingIcon = { Text(stringResource(R.string.add_minute), style = MaterialTheme.typography.labelSmall) },
                trailingIcon = {
                    IconButton(onClick = { onCancel(t.id) }, Modifier.size(24.dp)) { Icon(Icons.Filled.Close, stringResource(R.string.cancel_timer), Modifier.size(16.dp)) }
                },
            )
        }
    } }
}

@Composable
private fun CustomTimerDialog(onDismiss: () -> Unit, onStart: (Int) -> Unit) {
    var text by remember { mutableStateOf("10") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_timer)) },
        text = {
            OutlinedTextField(text, { v -> text = v.filter { it.isDigit() }.take(3) }, label = { Text(stringResource(R.string.timer_minutes)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
        },
        confirmButton = { TextButton(onClick = { text.toIntOrNull()?.takeIf { it in 1..999 }?.let(onStart) }) { Text(stringResource(R.string.done)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
