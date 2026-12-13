package com.recipeatlas.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.RecipeRow
import com.recipeatlas.ui.common.flagEmoji

@Composable
fun CountryScreen(nav: Nav, code: String) {
    val c = rememberContainer()
    val catalog by catalogState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))
    val country = cat.countries[code]
    val log by c.user.cookLog.collectAsState(initial = emptyList())
    val cooked = remember(log, code) { log.count { it.country == code } }
    val recipes = remember(cat, code) { cat.recipes.filter { it.country == code }.sortedBy { it.title } }
    val cuisines = remember(cat, code) { cat.cuisines.values.filter { it.country == code }.sortedBy { it.name } }
    var cuisine by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = if (cuisine == null) recipes else recipes.filter { it.cuisine == cuisine }

    Scaffold(topBar = { BackTopBar("${flagEmoji(code)}  ${cat.countryName(code)}", nav.back) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Card(
                    Modifier.fillMaxWidth().padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (cooked > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(flagEmoji(code), style = MaterialTheme.typography.displaySmall)
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            if (country != null) Text(stringResource(regionLabel(country.region)), style = MaterialTheme.typography.labelLarge)
                            Text(
                                if (cooked > 0) stringResource(R.string.stamp_collected) + " · " + pluralStringResource(R.plurals.cooked_times, cooked, cooked)
                                else stringResource(R.string.stamp_missing),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (cooked > 0) Icon(Icons.Filled.Verified, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (!country?.story.isNullOrBlank()) item {
                Text(country!!.story, Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodyLarge)
            }
            if (cuisines.size > 1) item {
                LazyRow(Modifier.padding(top = 12.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(cuisine == null, { cuisine = null }, label = { Text(stringResource(R.string.all)) }) }
                    items(cuisines, key = { it.id }) { k ->
                        FilterChip(cuisine == k.id, { cuisine = if (cuisine == k.id) null else k.id }, label = { Text(k.name) })
                    }
                }
            }
            cuisine?.let { id -> cat.cuisines[id]?.description?.takeIf { it.isNotBlank() } }?.let { d ->
                item { Text(d, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            if (shown.isEmpty()) item { EmptyState(stringResource(R.string.country_no_recipes)) }
            items(shown, key = { it.id }) { r -> RecipeRow(r, cat.countryName(r.country), onClick = { nav.recipe(r.id) }) }
        }
    }
}
