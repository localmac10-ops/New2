package com.recipeatlas.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.Alignment
import com.recipeatlas.R
import com.recipeatlas.data.db.CookLogEntity
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.RecipeCarousel
import com.recipeatlas.ui.common.RecipeRow
import com.recipeatlas.ui.common.SectionHeader
import com.recipeatlas.ui.common.flagEmoji
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun MeScreen(nav: Nav) {
    val c = rememberContainer()
    val catalog by catalogState()
    val favs by favoritesState()
    val log by c.user.cookLog.collectAsState(initial = emptyList())
    val cat = catalog
    val favRecipes = remember(cat, favs) { cat?.let { k -> favs.mapNotNull { k.byId[it] } } ?: emptyList() }
    val mine = remember(cat) { cat?.recipes?.filter { it.isUser } ?: emptyList() }

    LazyColumn(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(stringResource(R.string.me_title), Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (favRecipes.isNotEmpty() && cat != null) {
            item {
                SectionHeader(stringResource(R.string.favorites), action = stringResource(R.string.see_all), onAction = { nav.list("favorites") })
                RecipeCarousel(favRecipes.take(12), cat::countryName, favs.toSet(), nav::recipe)
            }
        }
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Entry(Icons.Filled.Favorite, stringResource(R.string.favorites), "${favs.size}") { nav.list("favorites") }
                Entry(Icons.Filled.History, stringResource(R.string.history), "${log.size}") { nav.list("history") }
                Entry(Icons.AutoMirrored.Filled.MenuBook, stringResource(R.string.my_recipes), "${mine.size}") { nav.list("mine") }
                Entry(Icons.Filled.ShoppingCart, stringResource(R.string.grocery_title)) { nav.grocery() }
                Entry(Icons.Filled.SwapHoriz, stringResource(R.string.substitution_guide)) { nav.substitutions() }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Entry(Icons.Filled.Settings, stringResource(R.string.settings)) { nav.settings() }
                Entry(Icons.Filled.SystemUpdate, stringResource(R.string.updates)) { nav.updates() }
                Entry(Icons.Filled.Backup, stringResource(R.string.backup)) { nav.backup() }
                Entry(Icons.Filled.Info, stringResource(R.string.about)) { nav.about() }
            }
        }
    }
}

@Composable
private fun Entry(icon: ImageVector, title: String, trailing: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        trailingContent = trailing?.let { { Text(it, style = MaterialTheme.typography.labelLarge) } },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** kind: favorites | history | mine */
@Composable
fun ListScreen(nav: Nav, kind: String) {
    val c = rememberContainer()
    val catalog by catalogState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))
    val favs by favoritesState()
    val title = stringResource(when (kind) { "history" -> R.string.history; "mine" -> R.string.my_recipes; else -> R.string.favorites })
    Scaffold(
        topBar = { BackTopBar(title, nav.back) },
        floatingActionButton = {
            if (kind == "mine") ExtendedFloatingActionButton(onClick = { nav.editor(null) }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.new_recipe)) })
        },
    ) { pad ->
        when (kind) {
            "history" -> History(Modifier.padding(pad), nav)
            else -> {
                val list = if (kind == "mine") cat.recipes.filter { it.isUser }.sortedBy { it.title } else favs.mapNotNull { cat.byId[it] }
                LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 88.dp)) {
                    if (list.isEmpty()) item { EmptyState(stringResource(if (kind == "mine") R.string.my_recipes_empty else R.string.favorites_empty)) }
                    items(list, key = { it.id }) { r -> RecipeRow(r, cat.countryName(r.country), onClick = { nav.recipe(r.id) }) }
                }
            }
        }
    }
}

@Composable
private fun History(modifier: Modifier, nav: Nav) {
    val c = rememberContainer()
    val catalog by catalogState()
    val log by c.user.cookLog.collectAsState(initial = emptyList())
    var confirm by remember { mutableStateOf<CookLogEntity?>(null) }
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    LazyColumn(modifier.fillMaxSize()) {
        if (log.isEmpty()) item { EmptyState(stringResource(R.string.history_empty)) }
        items(log, key = { it.id }) { e ->
            val exists = catalog?.byId?.containsKey(e.recipeId) == true
            ListItem(
                headlineContent = { Text(e.title) },
                overlineContent = { Text(LocalDate.ofEpochDay(e.epochDay).format(fmt)) },
                supportingContent = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${flagEmoji(e.country)} ${catalog?.countryName(e.country) ?: e.country}")
                            e.rating?.let { n -> repeat(n) { Icon(Icons.Filled.Star, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.tertiary) } }
                        }
                        if (!e.note.isNullOrBlank()) Text(e.note, style = MaterialTheme.typography.bodySmall)
                    }
                },
                trailingContent = { IconButton(onClick = { confirm = e }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) } },
                modifier = if (exists) Modifier.clickable { nav.recipe(e.recipeId) } else Modifier,
            )
        }
    }
    confirm?.let { e ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            text = { Text(stringResource(R.string.history_delete_confirm, e.title)) },
            confirmButton = { TextButton(onClick = { confirm = null; c.appScope.launch { c.user.deleteCook(e.id) } }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
