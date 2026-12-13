package com.recipeatlas.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.domain.TextNorm
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState

@Composable
fun SubstitutionsScreen(nav: Nav) {
    val catalog by catalogState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))
    var q by rememberSaveable { mutableStateOf("") }
    val entries = remember(cat) { cat.substitutions.entries.sortedBy { cat.ingredientName(it.key) } }
    val shown = remember(entries, q) {
        val t = TextNorm.norm(q)
        if (t.isEmpty()) entries else entries.filter { (id, _) ->
            val info = cat.ingredients[id]
            TextNorm.norm(cat.ingredientName(id)).contains(t) || info?.aka?.any { TextNorm.norm(it).contains(t) } == true
        }
    }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.substitution_guide), nav.back) }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                OutlinedTextField(q, { q = it.take(40) }, Modifier.fillMaxWidth().padding(16.dp), singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) }, placeholder = { Text(stringResource(R.string.substitution_search_hint)) })
            }
            if (shown.isEmpty()) item { EmptyState(stringResource(R.string.no_substitutes)) }
            items(shown, key = { it.key }) { (id, subs) ->
                Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(cat.ingredientName(id), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        subs.flatMap { it.options }.forEach { o ->
                            Row(Modifier.padding(top = 6.dp)) {
                                Icon(Icons.Filled.SwapHoriz, null, tint = MaterialTheme.colorScheme.secondary)
                                Text(o.text, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
