package com.recipeatlas.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.Catalog
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.domain.GroceryMerger
import com.recipeatlas.domain.PantryCandidate
import com.recipeatlas.domain.PantryMatch
import com.recipeatlas.domain.PantryMatcher
import com.recipeatlas.domain.TextNorm
import com.recipeatlas.ui.Motion
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.RecipeRow
import com.recipeatlas.ui.common.aisleLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PantryScreen(nav: Nav, settings: AppSettings) {
    val c = rememberContainer()
    val catalog by catalogState()
    val pantry by c.user.pantry.collectAsState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))
    var tab by rememberSaveable { mutableIntStateOf(if (pantry.isEmpty()) 1 else 0) }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.pantry_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.pantry_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = nav::substitutions) { Icon(Icons.AutoMirrored.Filled.MenuBook, stringResource(R.string.substitution_guide)) }
        }
        PrimaryTabRow(selectedTabIndex = tab) {
            Tab(tab == 0, { tab = 0 }, text = { Text(stringResource(R.string.pantry_matches)) })
            Tab(tab == 1, { tab = 1 }, text = { Text(stringResource(R.string.pantry_my_items) + " (${pantry.size})") })
        }
        val have = remember(pantry) { pantry.toSet() }
        Crossfade(tab, animationSpec = tween(Motion.TOTAL_MS / 2), label = "tab") { t -> if (t == 0) Matches(nav, cat, have, settings)
        else PantryItems(cat, pantry.toSet(), settings,
            onToggle = { id, has -> c.appScope.launch { c.user.setPantry(id, has) } },
            onClear = { c.appScope.launch { c.user.clearPantry() } },
            onStaples = { v -> c.appScope.launch { c.settings.setAssumeStaples(v) } }) }
    }
}

@Composable
private fun Matches(nav: Nav, cat: Catalog, pantry: Set<String>, settings: AppSettings) {
    var maxMissing by rememberSaveable { mutableIntStateOf(2) }
    var leftover by rememberSaveable { mutableStateOf<String?>(null) }
    if (pantry.isEmpty()) return EmptyState(stringResource(R.string.pantry_empty))
    // Ranked off the main thread; the previous matches stay on screen until the new ones are ready.
    val ranked by produceState<List<PantryMatch>?>(null, cat, pantry, settings.assumeStaples, leftover, maxMissing, settings.diets) {
        value = withContext(Dispatchers.Default) {
            val have = pantry + if (settings.assumeStaples) cat.ingredients.values.filter { it.staple }.map { it.id } else emptyList()
            val candidates = cat.recipes.forDiet(settings.diets).map { PantryCandidate(it.id, it.ingredientIds) }
            PantryMatcher.rank(candidates, have, setOfNotNull(leftover), cat.substitutionSets, maxMissing)
        }
    }
    val results = ranked ?: return
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(stringResource(R.string.pantry_leftover), Modifier.padding(start = 16.dp, top = 12.dp), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.pantry_leftover_hint), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(pantry.sortedBy { cat.ingredientName(it) }) { id ->
                    FilterChip(selected = leftover == id, onClick = { leftover = if (leftover == id) null else id }, label = { Text(cat.ingredientName(id)) })
                }
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0, 1, 2, 3)) { n ->
                    FilterChip(selected = maxMissing == n, onClick = { maxMissing = n },
                        label = { Text(if (n == 0) stringResource(R.string.pantry_cook_now) else stringResource(R.string.pantry_max_missing, n)) })
                }
            }
        }
        if (results.isEmpty()) item { EmptyState(stringResource(R.string.pantry_no_match)) }
        items(results, key = { it.recipeId }) { m ->
            val r = cat.byId[m.recipeId] ?: return@items
            val sub = when {
                m.missing.isEmpty() -> stringResource(R.string.pantry_cook_now)
                else -> buildString {
                    val miss = m.missing.filterNot { it in m.substitutable }
                    if (miss.isNotEmpty()) append(stringResource(R.string.pantry_missing_list, miss.joinToString { cat.ingredientName(it) }))
                    if (m.substitutable.isNotEmpty()) {
                        if (isNotEmpty()) append("\n")
                        append(stringResource(R.string.pantry_swap_list, m.substitutable.joinToString { cat.ingredientName(it) }))
                    }
                }
            }
            RecipeRow(r, cat.countryName(r.country), onClick = { nav.recipe(r.id) }, modifier = Modifier.animateItem(), subtitle = sub)
        }
    }
}

@Composable
private fun PantryItems(cat: Catalog, pantry: Set<String>, settings: AppSettings, onToggle: (String, Boolean) -> Unit, onClear: () -> Unit, onStaples: (Boolean) -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val all = remember(cat) { cat.ingredients.values.sortedBy { it.name } }
    // Names are normalised once, on the first letter typed, not again for every letter.
    val searchable by remember(all) { lazy(LazyThreadSafetyMode.NONE) { all.associate { i -> i.id to (listOf(i.name) + i.aka).map(TextNorm::norm) } } }
    val filtered = remember(all, q) {
        val t = TextNorm.norm(q)
        if (t.isEmpty()) all else all.filter { i -> searchable.getValue(i.id).any { it.contains(t) } || i.id.contains(t.replace(' ', '_')) }
    }
    val grouped = remember(filtered) { filtered.groupBy { it.aisle }.toSortedMap(compareBy { GroceryMerger.aisleRank(it) }) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth().padding(16.dp), singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Filled.Close, stringResource(R.string.clear)) } },
                placeholder = { Text(stringResource(R.string.pantry_search_hint)) })
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.pantry_assume_staples), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(settings.assumeStaples, onStaples)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(pluralStringResource(R.plurals.pantry_you_have, pantry.size, pantry.size), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                if (pantry.isNotEmpty()) TextButton(onClick = onClear) { Text(stringResource(R.string.pantry_clear)) }
            }
            if (pantry.isNotEmpty()) {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pantry.sortedBy { cat.ingredientName(it) }) { id ->
                        AssistChip(onClick = { onToggle(id, false) }, label = { Text(cat.ingredientName(id)) }, trailingIcon = { Icon(Icons.Filled.Close, stringResource(R.string.delete)) })
                    }
                }
            }
        }
        grouped.forEach { (aisle, list) ->
            item(key = "h$aisle") { Text(stringResource(aisleLabel(aisle)), Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
            items(list, key = { it.id }) { i ->
                val has = i.id in pantry
                Row(Modifier.fillMaxWidth().clickable { onToggle(i.id, !has) }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(has, { onToggle(i.id, it) })
                    Column(Modifier.weight(1f)) {
                        Text(i.name, style = MaterialTheme.typography.bodyLarge)
                        if (i.aka.isNotEmpty()) Text(i.aka.take(3).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (i.staple && settings.assumeStaples) Text("✓", color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(end = 12.dp))
                }
            }
        }
    }
}
