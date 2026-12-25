package com.recipeatlas.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.db.GroceryItemEntity
import com.recipeatlas.domain.GroceryMerger
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.aisleLabel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun GroceryScreen(nav: Nav) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val active by c.user.activeList.collectAsState(initial = null)
    val archived by c.user.archivedLists.collectAsState(initial = emptyList())
    val itemsFlow = remember(active?.id) { active?.id?.let { c.user.items(it) } ?: flowOf(emptyList()) }
    val items by itemsFlow.collectAsState(initial = emptyList())
    var newItem by rememberSaveable { mutableStateOf("") }
    var showArchive by rememberSaveable { mutableStateOf(false) }
    val defaultTitle = stringResource(R.string.grocery_list_title, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()))
    val aisleNames = GroceryMerger.AISLE_ORDER.associateWith { stringResource(aisleLabel(it)) }

    fun addFree() {
        val t = newItem.trim()
        if (t.isNotEmpty()) c.appScope.launch { c.user.addFreeItem(t, defaultTitle) }
        newItem = ""
    }

    Scaffold(topBar = {
        BackTopBar(active?.title ?: stringResource(R.string.grocery_title), nav.back) {
            if (items.isNotEmpty()) {
                IconButton(onClick = { shareList(ctx, active?.title ?: "", items, aisleNames) }) { Icon(Icons.Filled.Share, stringResource(R.string.share)) }
                IconButton(onClick = { active?.id?.let { id -> c.appScope.launch { c.user.clearChecked(id) } } }) { Icon(Icons.Filled.DeleteSweep, stringResource(R.string.grocery_clear_checked)) }
                IconButton(onClick = { active?.id?.let { id -> c.appScope.launch { c.user.archiveList(id) } } }) { Icon(Icons.Filled.Archive, stringResource(R.string.grocery_archive)) }
            }
        }
    }) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                OutlinedTextField(newItem, { newItem = it.take(200) }, Modifier.fillMaxWidth().padding(16.dp), singleLine = true,
                    placeholder = { Text(stringResource(R.string.grocery_add_item_hint)) },
                    trailingIcon = { IconButton(onClick = ::addFree) { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, stringResource(R.string.add)) } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { addFree() }))
            }
            if (items.isEmpty()) item { EmptyState(stringResource(R.string.grocery_empty)) }
            val grouped = items.groupBy { it.aisle }.toSortedMap(compareBy { GroceryMerger.aisleRank(it) })
            grouped.forEach { (aisle, list) ->
                item(key = "a$aisle") {
                    Text(aisleNames[aisle] ?: aisle, Modifier.animateItem().padding(start = 16.dp, top = 12.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(list.sortedWith(compareBy({ it.checked }, { it.position })), key = { it.id }) { item ->
                    Row(Modifier.animateItem().fillMaxWidth().clickable { c.appScope.launch { c.user.checkItem(item.id, !item.checked) } }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(item.checked, { v -> c.appScope.launch { c.user.checkItem(item.id, v) } })
                        Text(item.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                            textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                            color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                        Text(item.amount, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        IconButton(onClick = { c.appScope.launch { c.user.deleteItem(item.id) } }) { Icon(Icons.Filled.Close, stringResource(R.string.delete)) }
                    }
                }
            }
            if (archived.isNotEmpty()) {
                item {
                    Row(Modifier.fillMaxWidth().clickable { showArchive = !showArchive }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.grocery_archived) + " (${archived.size})", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        Icon(if (showArchive) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
                    }
                }
                if (showArchive) items(archived, key = { "arch${it.id}" }) { l ->
                    ArchivedList(l.id, l.title, onDelete = { c.appScope.launch { c.user.deleteList(l.id) } })
                }
            }
        }
    }
}

@Composable
private fun ArchivedList(id: Long, title: String, onDelete: () -> Unit) {
    val c = rememberContainer()
    var open by remember { mutableStateOf(false) }
    val flow = remember(id) { c.user.items(id) }
    val items by flow.collectAsState(initial = emptyList())
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { open = !open }) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text("${items.size}", style = MaterialTheme.typography.labelMedium)
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Close, stringResource(R.string.delete)) }
        }
        if (open) items.forEach { Text("• ${it.name} ${it.amount}", style = MaterialTheme.typography.bodySmall) }
    }
}

private fun shareList(ctx: android.content.Context, title: String, items: List<GroceryItemEntity>, aisles: Map<String, String>) {
    val text = buildString {
        appendLine(title)
        items.filterNot { it.checked }.groupBy { it.aisle }.toSortedMap(compareBy { GroceryMerger.aisleRank(it) }).forEach { (a, list) ->
            appendLine()
            appendLine(aisles[a] ?: a)
            list.forEach { appendLine("☐ ${it.name}" + if (it.amount.isNotBlank()) " — ${it.amount}" else "") }
        }
    }
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, title); putExtra(Intent.EXTRA_TEXT, text) }
    ctx.startActivity(Intent.createChooser(send, title))
}
