package com.recipeatlas.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recipeatlas.AppContainer
import com.recipeatlas.R
import com.recipeatlas.container
import com.recipeatlas.data.Catalog
import com.recipeatlas.data.RecipeDetail
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.RecipeSummary
import com.recipeatlas.ui.Motion
import java.time.LocalDate
import java.time.MonthDay
import kotlinx.coroutines.flow.map

@Composable
fun rememberContainer(): AppContainer {
    val ctx = LocalContext.current
    return remember(ctx) { ctx.container }
}

@Composable
fun catalogState(): State<Catalog?> {
    val raw = rememberContainer().content.catalog.collectAsState()
    // A catalog seen mid-import has no recipes yet; treat it as still loading rather than "no results".
    return remember(raw) { derivedStateOf { raw.value?.takeIf { it.recipes.isNotEmpty() } } }
}

@Composable
fun favoritesState(): State<List<String>> = rememberContainer().user.favorites.collectAsState()

/** A recipe that has been looked up: [recipe] is null when it does not exist (any more). */
class LoadedRecipe(val recipe: RecipeDetail?)

/** Null only while the recipe is still being read, so screens can tell "loading" from "missing". */
@Composable
fun recipeState(id: String): State<LoadedRecipe?> {
    val content = rememberContainer().content
    val flow = remember(id) { content.recipe(id).map { LoadedRecipe(it) } }
    return flow.collectAsState(initial = remember(id) { content.recentRecipe(id)?.let(::LoadedRecipe) })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
        },
        actions = actions,
    )
}

fun List<RecipeSummary>.forDiet(diets: Set<Diet>) = if (diets.isEmpty()) this else filter { Diet.matches(it.dietMask, diets) }

/**
 * True when [today] falls inside the collection's window (inclusive).
 * [dates] ("YYYY-MM-DD..YYYY-MM-DD;...") pins moving festivals to real dates: if one of them starts or ends in
 * today's year, only the dated windows count. Otherwise the yearly MM-DD window applies; it may wrap the year end.
 */
fun inWindow(from: String?, to: String?, today: LocalDate = LocalDate.now(), dates: String? = null): Boolean {
    val dated = dates.orEmpty().split(';').mapNotNull { w ->
        val parts = w.split("..")
        runCatching { LocalDate.parse(parts[0]) to LocalDate.parse(parts[1]) }.getOrNull()
    }
    if (dated.any { (f, t) -> f.year == today.year || t.year == today.year }) {
        return dated.any { (f, t) -> !today.isBefore(f) && !today.isAfter(t) }
    }
    if (from == null || to == null) return false
    val f = runCatching { MonthDay.parse("--$from") }.getOrNull() ?: return false
    val t = runCatching { MonthDay.parse("--$to") }.getOrNull() ?: return false
    val d = MonthDay.from(today)
    return if (!f.isAfter(t)) !d.isBefore(f) && !d.isAfter(t) else !d.isBefore(f) || !d.isAfter(t)
}

/** Seasons that make sense for the current month (northern-hemisphere default plus Indian seasons). */
fun currentSeasons(today: LocalDate = LocalDate.now()): Set<String> = when (today.monthValue) {
    12, 1, 2 -> setOf("winter")
    3, 4, 5 -> setOf("spring", "summer")
    6, 7, 8 -> setOf("summer", "monsoon")
    else -> setOf("autumn", "monsoon")
}

/** Neutral track, no end dot: the default light-green track read as a full bar at 0%. */
@Composable
fun AtlasProgress(fraction: Float, modifier: Modifier = Modifier) {
    val shown = animateFloatAsState(fraction, tween(Motion.TOTAL_MS, easing = Motion.Easing), label = "progress")
    LinearProgressIndicator(
        progress = { shown.value },
        modifier = modifier,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}
