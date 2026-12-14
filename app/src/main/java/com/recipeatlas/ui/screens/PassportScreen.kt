package com.recipeatlas.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.BreakfastDining
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.OutdoorGrill
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RamenDining
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.db.CookLogEntity
import com.recipeatlas.domain.BadgeProgress
import com.recipeatlas.domain.CookEvent
import com.recipeatlas.domain.Passport
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.SectionHeader
import com.recipeatlas.ui.common.flagEmoji
import com.recipeatlas.ui.passport.MapPin
import com.recipeatlas.ui.passport.WorldMap
import java.time.LocalDate

private const val BADGES_PER_ROW = 4
private val RegionOrder = listOf("Asia", "Middle East", "Europe", "Africa", "Americas", "Oceania")

fun CookLogEntity.toEvent() = CookEvent(recipeId, country, cuisine, region, LocalDate.ofEpochDay(epochDay), dietMask, course)

@Composable
fun PassportScreen(nav: Nav) {
    val c = rememberContainer()
    val catalog by catalogState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))
    val log by c.user.cookLog.collectAsState(initial = emptyList())
    val favs by favoritesState()
    val quiz by c.user.quiz.collectAsState(initial = null)
    val stats = remember(log) { Passport.stats(log.map { it.toEvent() }, LocalDate.now()) }
    val badges = remember(cat.badges, stats, favs, quiz) {
        Passport.progress(cat.badges, stats, favs.size, quiz?.correct ?: 0).sortedWith(compareBy({ !it.earned }, { -it.fraction }))
    }
    val available = remember(cat) { cat.recipes.map { it.country }.toSet() }
    val pins = remember(cat) { cat.countries.values.filter { it.code in available }.map { MapPin(it.code, it.lat, it.lon) } }
    val stamps = remember(log) { log.groupBy { it.country }.map { (k, v) -> Triple(k, v.size, v.maxOf { it.epochDay }) }.sortedByDescending { it.third } }
    var openBadge by remember { mutableStateOf<BadgeProgress?>(null) }

    LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.passport_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = nav::quiz) { Icon(Icons.Filled.Quiz, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.quiz_start)) }
            }
        }
        item {
            Card(Modifier.padding(horizontal = 16.dp)) {
                WorldMap(stats.countries, available, pins, onCountry = nav::country)
            }
            Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(MaterialTheme.colorScheme.primary); Text(stringResource(R.string.stamp_collected), style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.width(12.dp))
                LegendDot(MaterialTheme.colorScheme.secondaryContainer); Text(stringResource(R.string.map_has_recipes), style = MaterialTheme.typography.labelSmall)
            }
        }
        item {
            Text(stringResource(R.string.passport_stats, stats.countries.size, stats.cuisines.size, stats.cooks),
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = {}, label = { Text(stringResource(R.string.passport_streak, stats.currentStreak)) },
                    leadingIcon = { Icon(Icons.Filled.LocalFireDepartment, null, Modifier.size(18.dp)) })
                AssistChip(onClick = {}, label = { Text(stringResource(R.string.passport_best_streak, stats.bestStreak)) })
            }
        }
        item {
            SectionHeader(stringResource(R.string.passport_regions))
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                RegionOrder.forEach { region ->
                    val total = cat.countries.values.count { it.region == region && it.code in available }
                    if (total > 0) {
                        val done = stats.countries.count { cat.countries[it]?.region == region }
                        Column {
                            Row {
                                Text(stringResource(regionLabel(region)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(R.string.badge_progress, done, total), style = MaterialTheme.typography.labelMedium)
                            }
                            LinearProgressIndicator(progress = { done.toFloat() / total }, Modifier.fillMaxWidth().padding(top = 4.dp))
                        }
                    }
                }
            }
        }
        item {
            SectionHeader(stringResource(R.string.badges) + " · ${badges.count { it.earned }}/${badges.size}")
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                badges.chunked(BADGES_PER_ROW).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { b -> BadgeTile(b, Modifier.weight(1f)) { openBadge = b } }
                        repeat(BADGES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        item { SectionHeader(stringResource(R.string.stamps)) }
        if (stamps.isEmpty()) item { EmptyState(stringResource(R.string.stamp_missing)) }
        items(stamps, key = { it.first }) { (code, count, lastDay) ->
            Row(Modifier.fillMaxWidth().clickable { nav.country(code) }.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(flagEmoji(code), style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(cat.countryName(code), style = MaterialTheme.typography.titleMedium)
                    Text(LocalDate.ofEpochDay(lastDay).toString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(pluralStringResource(R.plurals.cooked_times, count, count), style = MaterialTheme.typography.labelLarge)
            }
        }
    }

    openBadge?.let { b ->
        AlertDialog(
            onDismissRequest = { openBadge = null },
            icon = { Icon(badgeIcon(b.badge.icon), null) },
            title = { Text(b.badge.title) },
            text = {
                Column {
                    Text(b.badge.description)
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { b.fraction }, Modifier.fillMaxWidth())
                    Text(if (b.earned) stringResource(R.string.badge_earned) else stringResource(R.string.badge_progress, b.current, b.badge.rule.n),
                        Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelLarge)
                }
            },
            confirmButton = { TextButton(onClick = { openBadge = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color) {
    Surface(Modifier.size(10.dp), shape = CircleShape, color = color) {}
    Spacer(Modifier.width(4.dp))
}

@Composable
private fun BadgeTile(b: BadgeProgress, modifier: Modifier, onClick: () -> Unit) {
    val earned = b.earned
    Card(
        onClick = onClick, modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = if (earned) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.fillMaxWidth().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(if (earned) badgeIcon(b.badge.icon) else Icons.Filled.Lock, null, Modifier.size(28.dp),
                tint = if (earned) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.outline)
            Text(b.badge.title, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            if (!earned) LinearProgressIndicator(progress = { b.fraction }, Modifier.fillMaxWidth().padding(top = 4.dp))
        }
    }
}

/** Content packs name icons by Material symbol name; unknown names fall back to a trophy. */
fun badgeIcon(name: String): ImageVector = when (name) {
    "bakery_dining" -> Icons.Filled.BakeryDining
    "bookmarks" -> Icons.Filled.Bookmarks
    "breakfast_dining" -> Icons.Filled.BreakfastDining
    "cake" -> Icons.Filled.Cake
    "eco" -> Icons.Outlined.Eco
    "explore" -> Icons.Filled.Explore
    "favorite" -> Icons.Filled.Favorite
    "flight" -> Icons.Filled.Flight
    "flight_takeoff" -> Icons.Filled.FlightTakeoff
    "local_fire_department" -> Icons.Filled.LocalFireDepartment
    "lunch_dining" -> Icons.Filled.LunchDining
    "map" -> Icons.Filled.Map
    "military_tech" -> Icons.Filled.MilitaryTech
    "outdoor_grill" -> Icons.Filled.OutdoorGrill
    "public" -> Icons.Filled.Public
    "quiz" -> Icons.Filled.Quiz
    "ramen_dining" -> Icons.Filled.RamenDining
    "restaurant" -> Icons.Filled.Restaurant
    "restaurant_menu" -> Icons.Filled.RestaurantMenu
    "school" -> Icons.Filled.School
    "self_improvement" -> Icons.Filled.SelfImprovement
    "soup_kitchen" -> Icons.Filled.SoupKitchen
    "spa" -> Icons.Filled.Spa
    "star" -> Icons.Filled.Star
    "travel_explore" -> Icons.Filled.TravelExplore
    "whatshot" -> Icons.Filled.Whatshot
    "workspace_premium" -> Icons.Filled.WorkspacePremium
    else -> Icons.Filled.EmojiEvents
}
