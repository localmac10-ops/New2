package com.recipeatlas.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.Catalog
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.RecipeSearch
import com.recipeatlas.domain.RecipeSummary
import com.recipeatlas.domain.SearchFilters
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.SearchRoute
import com.recipeatlas.ui.common.Courses
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.RecipeRow
import com.recipeatlas.ui.common.courseLabel
import com.recipeatlas.ui.common.dietLabel
import com.recipeatlas.ui.common.difficultyLabel
import com.recipeatlas.ui.common.flagEmoji
import com.recipeatlas.ui.common.spiceLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private fun runSearch(cat: Catalog, query: String, f: FState, cuisine: String?, country: String?, collection: String?, tag: String?): List<RecipeSummary> {
    val col = collection?.let { id -> cat.collections.firstOrNull { it.id == id }?.recipeIds?.toSet() }
    val base = if (cuisine == null && country == null && col == null && tag == null) cat.recipes else cat.recipes.filter { r ->
        (cuisine == null || r.cuisine == cuisine) && (country == null || r.country == country) &&
            (col == null || r.id in col) && (tag == null || tag in r.tags)
    }
    return RecipeSearch.search(
        base, query,
        SearchFilters(Diet.fromMask(f.diets), f.courses, maxMinutes = f.maxMin, maxDifficulty = f.maxDiff, maxSpice = f.maxSpice),
    )
}

/** Filter state kept in saveable primitives. */
private data class FState(
    val diets: Int = 0,
    val courses: Set<String> = emptySet(),
    val maxMin: Int? = null,
    val maxDiff: Int? = null,
    val maxSpice: Int? = null,
) {
    fun count() = Integer.bitCount(diets) + courses.size + listOfNotNull(maxMin, maxDiff, maxSpice).size
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(nav: Nav, route: SearchRoute, settings: AppSettings) {
    val catalog by catalogState()
    val cat = catalog ?: return
    var query by rememberSaveable { mutableStateOf(route.query) }
    var dietMask by rememberSaveable { mutableIntStateOf(Diet.toMask(settings.diets)) }
    var courses by rememberSaveable { mutableStateOf(listOfNotNull(route.course)) }
    var maxMin by rememberSaveable { mutableIntStateOf(if (route.quick) 30 else -1) }
    var maxDiff by rememberSaveable { mutableIntStateOf(-1) }
    var maxSpice by rememberSaveable { mutableIntStateOf(-1) }
    var cuisine by rememberSaveable { mutableStateOf(route.cuisine) }
    var country by rememberSaveable { mutableStateOf(route.country) }
    var collection by rememberSaveable { mutableStateOf(route.collection) }
    var tag by rememberSaveable { mutableStateOf(route.tag) }
    var sheet by remember { mutableStateOf(false) }
    val favs by favoritesState()
    val focus = remember { FocusRequester() }
    val fstate = FState(dietMask, courses.toSet(), maxMin.takeIf { it > 0 }, maxDiff.takeIf { it > 0 }, maxSpice.takeIf { it >= 0 })

    // Typing is debounced and the search runs off the main thread; the previous results stay on screen until the new ones are ready.
    // Only the very first list is computed in place, so returning from a recipe keeps the scroll position.
    var results by remember { mutableStateOf(runSearch(cat, query, fstate, cuisine, country, collection, tag)) }
    LaunchedEffect(cat, query, fstate, cuisine, country, collection, tag) {
        if (query.isNotBlank()) delay(120)
        results = withContext(Dispatchers.Default) { runSearch(cat, query, fstate, cuisine, country, collection, tag) }
    }
    LaunchedEffect(Unit) { if (route == SearchRoute()) runCatching { focus.requestFocus() } }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            OutlinedTextField(
                value = query, onValueChange = { query = it.take(80) }, singleLine = true,
                placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, stringResource(R.string.clear)) } },
                modifier = Modifier.weight(1f).focusRequester(focus), shape = MaterialTheme.shapes.large,
            )
            IconButton(onClick = { sheet = true }) {
                BadgedBox(badge = { if (fstate.count() > 0) Badge { Text("${fstate.count()}") } }) { Icon(Icons.Filled.Tune, stringResource(R.string.filters)) }
            }
        }
        val fixed = listOfNotNull(
            cuisine?.let { cu -> "${flagEmoji(cat.cuisines[cu]?.country ?: "")} ${cat.cuisineName(cu)}" to { cuisine = null } },
            country?.let { co -> "${flagEmoji(co)} ${cat.countryName(co)}" to { country = null } },
            collection?.let { id -> (cat.collections.firstOrNull { it.id == id }?.title ?: id) to { collection = null } },
            tag?.let { t -> "#$t" to { tag = null } },
        )
        if (fixed.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(fixed) { (label, clear) ->
                    InputChip(selected = true, onClick = clear, label = { Text(label) }, trailingIcon = { Icon(Icons.Filled.Close, stringResource(R.string.clear)) })
                }
            }
        }
        Text(pluralStringResource(R.plurals.recipes_count, results.size, results.size), Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (results.isEmpty()) {
            EmptyState(stringResource(R.string.no_results))
        } else {
            val favSet = remember(favs) { favs.toSet() }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                items(results, key = { it.id }) { r ->
                    RecipeRow(r, cat.countryName(r.country), onClick = { nav.recipe(r.id) },
                        subtitle = if (r.id in favSet) "♥ " + cat.cuisineName(r.cuisine) else cat.cuisineName(r.cuisine))
                }
            }
        }
    }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding()) {
                Text(stringResource(R.string.filters), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                FilterGroup(stringResource(R.string.filter_diet)) {
                    Diet.entries.forEach { d ->
                        FilterChip(selected = dietMask and d.bit != 0, onClick = { dietMask = dietMask xor d.bit }, label = { Text(stringResource(dietLabel(d))) })
                    }
                }
                FilterGroup(stringResource(R.string.filter_course)) {
                    Courses.forEach { c ->
                        FilterChip(selected = c in courses, onClick = { courses = if (c in courses) courses - c else courses + c }, label = { Text(stringResource(courseLabel(c))) })
                    }
                }
                FilterGroup(stringResource(R.string.filter_time)) {
                    listOf(-1, 15, 30, 45, 60, 120).forEach { m ->
                        FilterChip(selected = maxMin == m, onClick = { maxMin = m },
                            label = { Text(if (m < 0) stringResource(R.string.filter_any) else stringResource(R.string.minutes_short, m)) })
                    }
                }
                FilterGroup(stringResource(R.string.filter_difficulty)) {
                    listOf(-1, 1, 2, 3).forEach { d ->
                        FilterChip(selected = maxDiff == d, onClick = { maxDiff = d },
                            label = { Text(if (d < 0) stringResource(R.string.filter_any) else stringResource(difficultyLabel(d))) })
                    }
                }
                FilterGroup(stringResource(R.string.filter_spice)) {
                    listOf(-1, 0, 1, 2, 3).forEach { s ->
                        FilterChip(selected = maxSpice == s, onClick = { maxSpice = s },
                            label = { Text(if (s < 0) stringResource(R.string.filter_any) else stringResource(spiceLabel(s))) })
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { dietMask = 0; courses = emptyList(); maxMin = -1; maxDiff = -1; maxSpice = -1 }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.clear)) }
                    Button(onClick = { sheet = false }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.apply)) }
                }
                DietInfo()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(title: String, content: @Composable () -> Unit) {
    Text(title, Modifier.padding(top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
fun DietInfo() {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text(stringResource(R.string.diet_info_title)) }
    AnimatedVisibility(open) {
        Text(stringResource(R.string.diet_info_body), Modifier.padding(bottom = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
