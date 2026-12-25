package com.recipeatlas.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.Catalog
import com.recipeatlas.data.db.PlanEntryEntity
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.domain.RecipeSearch
import com.recipeatlas.domain.RecipeSummary
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.RecipeRow
import com.recipeatlas.ui.common.SummaryArt
import com.recipeatlas.ui.common.rememberAmountFormatter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val PlanSlots = listOf("breakfast", "lunch", "dinner", "snack")
private const val DEFAULT_PLAN_SERVINGS = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(nav: Nav, settings: AppSettings) {
    val c = rememberContainer()
    val catalog by catalogState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }
    val monday = remember(weekOffset) { LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(weekOffset.toLong()) }
    val planFlow = remember(monday) { c.user.plan(monday.toEpochDay(), monday.toEpochDay() + 6) }
    val plan by planFlow.collectAsState(initial = emptyList())
    val pantry by c.user.pantry.collectAsState()
    var picking by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var skipPantry by rememberSaveable { mutableStateOf(true) }
    val fmt = rememberAmountFormatter()
    val listTitle = stringResource(R.string.grocery_list_title, monday.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEEE d MMM") }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.planner_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = nav::grocery) { Icon(Icons.Filled.ShoppingCart, stringResource(R.string.grocery_title)) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { weekOffset-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.prev_week)) }
            Text(
                when (weekOffset) { 0 -> stringResource(R.string.this_week); 1 -> stringResource(R.string.next_week); else -> monday.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) },
                Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            IconButton(onClick = { weekOffset++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_week)) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
            (0L..6L).forEach { i ->
                val day = monday.plusDays(i)
                val entries = plan.filter { it.epochDay == day.toEpochDay() }
                item(key = "d$i") {
                    Text(day.format(dayFmt), Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall,
                        color = if (day == LocalDate.now()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)
                }
                item(key = "s$i") {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PlanSlots.forEach { slot ->
                            SlotRow(slot, entries.filter { it.slot == slot }, cat,
                                onAdd = { picking = day.toEpochDay() to slot },
                                onOpen = nav::recipe,
                                onServings = { e, s -> c.appScope.launch { c.user.setPlanServings(e.id, s) } },
                                onRemove = { e -> c.appScope.launch { c.user.removePlan(e.id) } })
                        }
                    }
                }
            }
        }
        if (plan.isNotEmpty()) {
            Surface(tonalElevation = 3.dp) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { skipPantry = !skipPantry }) {
                        Checkbox(skipPantry, { skipPantry = it })
                        Text(stringResource(R.string.plan_skip_pantry), style = MaterialTheme.typography.bodyMedium)
                    }
                    Button(onClick = {
                        val wanted = plan.groupBy { it.recipeId }.mapValues { (_, v) -> v.sumOf { it.servings } }
                        val skip = if (skipPantry) groceryskip(cat, pantry, settings) else emptySet()
                        c.appScope.launch { c.user.addToGrocery(wanted, cat.ingredients, skip, listTitle, fmt::format) }
                        nav.grocery()
                    }, Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.ShoppingCart, null); Spacer(Modifier.size(8.dp)); Text(stringResource(R.string.plan_week_to_grocery))
                    }
                }
            }
        }
    }

    picking?.let { (day, slot) ->
        ModalBottomSheet(onDismissRequest = { picking = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            RecipePicker(cat, settings) { id ->
                picking = null
                c.appScope.launch { c.user.addToPlan(day, slot, id, DEFAULT_PLAN_SERVINGS) }
            }
        }
    }
}

@Composable
private fun SlotRow(
    slot: String, entries: List<PlanEntryEntity>, cat: Catalog,
    onAdd: () -> Unit, onOpen: (String) -> Unit, onServings: (PlanEntryEntity, Int) -> Unit, onRemove: (PlanEntryEntity) -> Unit,
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.animateContentSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(slotLabel(slot)), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onAdd) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Text(stringResource(R.string.plan_empty_slot)) }
            }
            entries.forEach { e ->
                val r = cat.byId[e.recipeId]
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (r != null) SummaryArt(r, 40.dp, 40.dp, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)))
                    Text(r?.title ?: stringResource(R.string.recipe_missing), Modifier.weight(1f).padding(horizontal = 8.dp).clickable { if (r != null) onOpen(r.id) },
                        style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { if (e.servings > 1) onServings(e, e.servings - 1) }, Modifier.size(32.dp)) { Icon(Icons.Filled.Remove, null, Modifier.size(18.dp)) }
                    Text("${e.servings}", style = MaterialTheme.typography.labelLarge)
                    IconButton(onClick = { onServings(e, e.servings + 1) }, Modifier.size(32.dp)) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)) }
                    IconButton(onClick = { onRemove(e) }, Modifier.size(32.dp)) { Icon(Icons.Filled.Close, stringResource(R.string.delete), Modifier.size(18.dp)) }
                }
            }
        }
    }
}

@Composable
fun RecipePicker(cat: Catalog, settings: AppSettings, onPick: (String) -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val favs by favoritesState()
    // Off the main thread, so typing stays fluid; the previous list stays until the new one is ready.
    val list by produceState(emptyList<RecipeSummary>(), cat, q, favs, settings.diets) {
        value = withContext(Dispatchers.Default) {
            val base = cat.recipes.forDiet(settings.diets)
            val favSet = favs.toSet()
            (if (q.isBlank()) base.sortedByDescending { it.id in favSet } else RecipeSearch.search(base, q)).take(200)
        }
    }
    Column(Modifier.fillMaxHeight(0.9f).navigationBarsPadding()) {
        OutlinedTextField(q, { q = it.take(60) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
            leadingIcon = { Icon(Icons.Filled.Search, null) }, placeholder = { Text(stringResource(R.string.search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) })
        Spacer(Modifier.height(8.dp))
        LazyColumn {
            items(list, key = { it.id }) { r -> RecipeRow(r, cat.countryName(r.country), onClick = { onPick(r.id) }) }
        }
    }
}
