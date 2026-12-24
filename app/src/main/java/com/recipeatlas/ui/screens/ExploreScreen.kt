package com.recipeatlas.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.Catalog
import com.recipeatlas.data.RecipeCollection
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.RecipeSearch
import com.recipeatlas.domain.RecipeSummary
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.SearchRoute
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.RecipeCarousel
import com.recipeatlas.ui.common.SectionHeader
import com.recipeatlas.ui.common.SummaryArt
import com.recipeatlas.ui.common.contentWidth
import com.recipeatlas.ui.common.dietLabel
import com.recipeatlas.ui.common.flagEmoji
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val RegionOrder = listOf("Asia", "Middle East", "Europe", "Africa", "Americas", "Oceania")

@Composable
fun ExploreScreen(nav: Nav, settings: AppSettings) {
    val catalog by catalogState()
    val favs by favoritesState()
    val c = rememberContainer()
    val log by c.user.cookLog.collectAsState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))
    val favSet = remember(favs) { favs.toSet() }
    val today = remember { LocalDate.now() }
    var region by rememberSaveable { mutableStateOf("Asia") }
    // Built off the main thread and kept for the next visit, so switching back to this tab costs nothing.
    val built by produceState(ExploreRows.kept(cat, settings.diets, today), cat, settings.diets, today) {
        value = ExploreRows.kept(cat, settings.diets, today) ?: withContext(Dispatchers.Default) { ExploreRows.build(cat, settings.diets, today) }
    }
    val rows = built ?: return
    val recent = remember(log, cat) { log.map { it.recipeId }.distinct().mapNotNull { cat.byId[it] }.take(12) }

    LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars), contentPadding = PaddingValues(bottom = 24.dp)) {
        // Keys keep the scroll position when a row appears or goes; content types let rows reuse each other's views.
        fun header(key: String, content: @Composable () -> Unit) = item("h-$key", "header") { content() }
        fun carousel(key: String, list: List<RecipeSummary>) =
            item("c-$key", "carousel") { RecipeCarousel(list, cat::countryName, favSet, nav::recipe) }
        item("top") {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.explore_greeting), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                SearchBarButton { nav.search() }
                if (settings.diets.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    val names = settings.diets.map { stringResource(dietLabel(it)) }.joinToString(", ")
                    Text(stringResource(R.string.diet_filter_active, names), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
        if (rows.isEmpty) {
            item { EmptyState(stringResource(R.string.no_results), Modifier.height(240.dp)) }
            return@LazyColumn
        }
        rows.dishOfDay?.let { dod ->
            header("day") { SectionHeader(stringResource(R.string.dish_of_day)) }
            item("hero") { HeroCard(dod, cat) { nav.recipe(dod.id) } }
        }
        // One row per collection whose date window is open (e.g. Christmas, Winter), each under its own title.
        rows.seasonal.forEach { (col, picks) ->
            header(col.id) { SectionHeader(col.title, action = stringResource(R.string.see_all)) { nav.search(SearchRoute(collection = col.id)) } }
            carousel(col.id, picks)
        }
        if (rows.seasonal.isEmpty() && rows.inSeason.isNotEmpty()) {
            header("season") { SectionHeader(stringResource(R.string.in_season)) }
            carousel("season", rows.inSeason)
        }
        if (recent.isNotEmpty()) {
            header("recent") { SectionHeader(stringResource(R.string.recently_cooked), action = stringResource(R.string.see_all)) { nav.list("history") } }
            carousel("recent", recent)
        }
        if (rows.quick.isNotEmpty()) {
            header("quick") { SectionHeader(stringResource(R.string.quick_meals), action = stringResource(R.string.see_all)) { nav.search(SearchRoute(quick = true)) } }
            carousel("quick", rows.quick)
        }
        val cols = rows.collections
        if (cols.isNotEmpty()) {
            header("collections") { SectionHeader(stringResource(R.string.collections)) }
            item("collections") {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(cols, key = { it.id }) { col ->
                        val cover = col.recipeIds.firstNotNullOfOrNull { cat.byId[it] }
                        CollectionCard(col.title, col.recipeIds.size, cover) { nav.search(SearchRoute(collection = col.id)) }
                    }
                }
            }
        }
        header("cuisines") { SectionHeader(stringResource(R.string.cuisines)) }
        item("regions") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(RegionOrder) { r -> FilterChip(selected = r == region, onClick = { region = r }, label = { Text(stringResource(regionLabel(r))) }) }
            }
        }
        item("cuisines") { CuisineGrid(cat, region, rows.perCuisine) { nav.search(SearchRoute(cuisine = it)) } }
        val byCourse = rows.byCourse
        header("all") { SectionHeader(stringResource(R.string.all_recipes), action = stringResource(R.string.see_all)) { nav.search() } }
        item("courses") {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(com.recipeatlas.ui.common.Courses.filter { byCourse.containsKey(it) }) { course ->
                    FilterChip(selected = false, onClick = { nav.search(SearchRoute(course = course)) },
                        label = { Text("${stringResource(com.recipeatlas.ui.common.courseLabel(course))} · ${byCourse[course]?.size ?: 0}") })
                }
            }
        }
    }
}

@androidx.annotation.StringRes
fun regionLabel(r: String): Int = when (r) {
    "Asia" -> R.string.region_asia
    "Middle East" -> R.string.region_middle_east
    "Europe" -> R.string.region_europe
    "Africa" -> R.string.region_africa
    "Americas" -> R.string.region_americas
    else -> R.string.region_oceania
}

private fun List<RecipeSummary>.shuffledStable(seed: Long) = shuffled(kotlin.random.Random(seed))

/** Everything the Explore list derives from the catalog, computed in one pass. */
private class ExploreRows(
    private val builtFor: Triple<Catalog, Set<Diet>, LocalDate>,
    val dishOfDay: RecipeSummary?,
    val seasonal: List<Pair<RecipeCollection, List<RecipeSummary>>>,
    val inSeason: List<RecipeSummary>,
    val quick: List<RecipeSummary>,
    val collections: List<RecipeCollection>,
    val byCourse: Map<String, List<RecipeSummary>>,
    val perCuisine: Map<String, Int>,
) {
    val isEmpty get() = byCourse.isEmpty()

    companion object {
        @Volatile private var last: ExploreRows? = null

        /** The rows of the previous visit if nothing they depend on has changed. */
        fun kept(cat: Catalog, diets: Set<Diet>, today: LocalDate) =
            last?.takeIf { it.builtFor.first === cat && it.builtFor.second == diets && it.builtFor.third == today }

        fun build(cat: Catalog, diets: Set<Diet>, today: LocalDate): ExploreRows {
            val visible = cat.recipes.filterNot { it.isUser }.forDiet(diets)
            val day = today.toEpochDay()
            val visibleById = visible.associateBy { it.id }
            val seasonal = cat.collections.filter { inWindow(it.from, it.to, today, it.dates) }
                .map { col -> col to col.recipeIds.mapNotNull { visibleById[it] } }
                .filter { (_, rs) -> rs.isNotEmpty() }
                .map { (col, rs) -> col to rs.shuffledStable(day).take(15) }
            val seasonTags = currentSeasons(today)
            val inSeason = if (seasonal.isEmpty()) visible.filter { it.seasons.any { s -> s in seasonTags } }.shuffledStable(day).take(15) else emptyList()
            val quick = visible.filter { it.totalMin in 1..30 }.shuffledStable(day + 1).take(15)
            return ExploreRows(
                builtFor = Triple(cat, diets, today),
                dishOfDay = RecipeSearch.dishOfDay(visible, day),
                seasonal = seasonal,
                inSeason = inSeason,
                quick = quick,
                collections = cat.collections.filter { col -> col.recipeIds.any { it in visibleById } },
                byCourse = visible.groupBy { it.course },
                perCuisine = visible.groupingBy { it.cuisine }.eachCount(),
            ).also { last = it }
        }
    }
}

@Composable
private fun SearchBarButton(onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.search_hint), Modifier.weight(1f).padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Filled.Tune, stringResource(R.string.filters), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun HeroCard(r: RecipeSummary, cat: Catalog, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = MaterialTheme.shapes.large) {
        Box {
            val w = contentWidth() - 32.dp
            SummaryArt(r, w, w * 0.625f, Modifier.fillMaxWidth().aspectRatio(16f / 10f))
            Box(Modifier.fillMaxWidth().height(110.dp).align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)))))
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Text(r.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${flagEmoji(r.country)} ${cat.countryName(r.country)} · ${cat.cuisineName(r.cuisine)}", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}


@Composable
private fun CollectionCard(title: String, count: Int, cover: RecipeSummary?, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.width(220.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (cover != null) SummaryArt(cover, 56.dp, 56.dp, Modifier.size(56.dp).clip(MaterialTheme.shapes.small))
            Column(Modifier.padding(start = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Text(pluralStringResource(R.plurals.recipes_count, count, count), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
        }
    }
}

@Composable
private fun CuisineGrid(cat: Catalog, region: String, counts: Map<String, Int>, onOpen: (String) -> Unit) {
    val list = remember(cat, region, counts) {
        cat.cuisines.values.filter { cu -> cat.countries[cu.country]?.region == region && (counts[cu.id] ?: 0) > 0 }
            .sortedWith(compareBy({ cat.countryName(it.country) }, { it.name }))
    }
    Column(Modifier.animateContentSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { cu ->
                    Surface(
                        Modifier.weight(1f).clip(MaterialTheme.shapes.small).clickable { onOpen(cu.id) },
                        color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.small,
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(flagEmoji(cu.country), style = MaterialTheme.typography.titleLarge)
                            Column(Modifier.padding(start = 8.dp)) {
                                Text(cu.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text((counts[cu.id] ?: 0).let { n -> pluralStringResource(R.plurals.recipes_count, n, n) }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
