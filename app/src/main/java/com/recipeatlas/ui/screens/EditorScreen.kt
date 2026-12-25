package com.recipeatlas.ui.screens

import android.widget.Toast
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.Catalog
import com.recipeatlas.data.UserRecipeDraft
import com.recipeatlas.data.content.PLine
import com.recipeatlas.data.content.PStep
import com.recipeatlas.domain.MeasureUnit
import com.recipeatlas.domain.TextNorm
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.art.DishArt
import com.recipeatlas.ui.common.Courses
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.courseLabel
import com.recipeatlas.ui.common.difficultyLabel
import com.recipeatlas.ui.common.flagEmoji
import com.recipeatlas.ui.common.spiceLabel
import com.recipeatlas.ui.common.unitLabel
import kotlinx.coroutines.launch

private val Vessels = listOf("plate", "bowl", "glass", "cup", "pot", "pan", "tray", "board", "skewer", "leaf", "basket", "jar")

/** Editable ingredient row. qty kept as text so half-typed numbers ("1.") survive. */
private class LineState(val id: String, qty: String, unit: String, note: String) {
    var qty by mutableStateOf(qty)
    var unit by mutableStateOf(unit)
    var note by mutableStateOf(note)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(nav: Nav, id: String?) {
    val c = rememberContainer()
    val ctx = LocalContext.current
    val res = LocalResources.current
    val catalog by catalogState()
    val cat = catalog ?: return EmptyState(stringResource(R.string.loading_content))

    var loaded by rememberSaveable { mutableStateOf(id == null) }
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf("IN") }
    var cuisine by rememberSaveable { mutableStateOf("") }
    var course by rememberSaveable { mutableStateOf("main") }
    var servings by rememberSaveable { mutableStateOf("4") }
    var prep by rememberSaveable { mutableStateOf("10") }
    var cook by rememberSaveable { mutableStateOf("20") }
    var difficulty by rememberSaveable { mutableIntStateOf(1) }
    var spice by rememberSaveable { mutableIntStateOf(1) }
    var tips by rememberSaveable { mutableStateOf("") }
    var vessel by rememberSaveable { mutableStateOf("plate") }
    val lines = remember { mutableStateListOf<LineState>() }
    val steps = remember { mutableStateListOf("") }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(id) {
        if (id == null || loaded) return@LaunchedEffect
        val r = c.content.recipeOnce(id) ?: return@LaunchedEffect
        title = r.title; description = r.description; country = r.country; cuisine = r.cuisine; course = r.course
        servings = "${r.servings}"; prep = "${r.prepMin}"; cook = "${r.cookMin}"; difficulty = r.difficulty; spice = r.spice
        tips = r.tips.joinToString("\n"); vessel = r.artVessel
        lines.clear(); lines += r.lines.map { LineState(it.ingredientId, it.qty?.let(::plain) ?: "", it.unit.key, it.note ?: "") }
        steps.clear(); steps += r.steps.map { it.text }.ifEmpty { listOf("") }
        loaded = true
    }
    if (cuisine.isEmpty() || cat.cuisines[cuisine]?.country != country) {
        cuisine = cat.cuisines.values.filter { it.country == country }.minByOrNull { it.name }?.id ?: ""
    }

    fun save() {
        error = when {
            title.isBlank() -> R.string.editor_missing_name
            lines.isEmpty() -> R.string.editor_missing_ingredients
            steps.none { it.isNotBlank() } -> R.string.editor_missing_steps
            else -> null
        }
        if (error != null) return
        val draft = UserRecipeDraft(
            id = id, title = title, country = country, cuisine = cuisine, course = course, description = description,
            servings = servings.toIntOrNull() ?: 4, prepMin = prep.toIntOrNull() ?: 0, cookMin = cook.toIntOrNull() ?: 0,
            difficulty = difficulty, spice = spice,
            lines = lines.map { PLine(it.id, it.qty.replace(',', '.').toDoubleOrNull(), it.unit, it.note.ifBlank { null }) },
            steps = steps.filter { it.isNotBlank() }.map { PStep(it.trim()) },
            tips = tips.lines().map { it.trim() }.filter { it.isNotEmpty() },
            vessel = vessel, colors = emptyList(),
        )
        c.appScope.launch {
            val newId = c.user.saveUserRecipe(draft)
            launch(kotlinx.coroutines.Dispatchers.Main) {
                Toast.makeText(ctx, res.getString(R.string.saved), Toast.LENGTH_SHORT).show()
                nav.back()
                if (id == null) nav.recipe(newId)
            }
        }
    }

    Scaffold(topBar = {
        BackTopBar(stringResource(R.string.editor_title), nav.back) {
            if (id != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
            IconButton(onClick = ::save) { Icon(Icons.Filled.Check, stringResource(R.string.save)) }
        }
    }) { pad ->
        if (!loaded) return@Scaffold
        Column(Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleSmall) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                DishArt(id ?: title.ifBlank { "new" }, vessel, emptyList(), course, Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)))
                OutlinedTextField(title, { title = it.take(120) }, Modifier.weight(1f).padding(start = 12.dp), label = { Text(stringResource(R.string.editor_name)) }, singleLine = true)
            }
            OutlinedTextField(description, { description = it.take(500) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.editor_description)) })
            Dropdown(stringResource(R.string.editor_country), "${flagEmoji(country)} ${cat.countryName(country)}",
                cat.countries.values.sortedBy { it.name }.map { it.code to "${flagEmoji(it.code)} ${it.name}" }) { country = it }
            val cuisines = cat.cuisines.values.filter { it.country == country }.sortedBy { it.name }
            if (cuisines.isNotEmpty()) Dropdown(stringResource(R.string.editor_cuisine), cat.cuisineName(cuisine), cuisines.map { it.id to it.name }) { cuisine = it }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Courses.forEach { k -> FilterChip(course == k, { course = k }, label = { Text(stringResource(courseLabel(k))) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(stringResource(R.string.servings), servings, Modifier.weight(1f)) { servings = it }
                NumberField(stringResource(R.string.editor_prep_min), prep, Modifier.weight(1f)) { prep = it }
                NumberField(stringResource(R.string.editor_cook_min), cook, Modifier.weight(1f)) { cook = it }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..3).forEach { d -> FilterChip(difficulty == d, { difficulty = d }, label = { Text(stringResource(difficultyLabel(d))) }) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..3).forEach { s -> FilterChip(spice == s, { spice = s }, label = { Text(stringResource(spiceLabel(s))) }) }
            }

            Text(stringResource(R.string.editor_ingredients), style = MaterialTheme.typography.titleMedium)
            lines.forEachIndexed { i, l ->
                Column(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(cat.ingredientName(l.id), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        IconButton(onClick = { lines.removeAt(i) }) { Icon(Icons.Filled.Close, stringResource(R.string.delete)) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(l.qty, { l.qty = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(7) }, Modifier.width(88.dp),
                            label = { Text(stringResource(R.string.editor_qty)) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        Dropdown(stringResource(R.string.editor_unit), unitText(l.unit), MeasureUnit.entries.map { it.key to it.key }, Modifier.weight(1f),
                            labelOf = { unitText(it) }) { l.unit = it }
                    }
                    OutlinedTextField(l.note, { l.note = it.take(120) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.editor_note)) }, singleLine = true)
                }
            }
            OutlinedButton(onClick = { picking = true }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.editor_add_ingredient)) }

            Text(stringResource(R.string.editor_steps), style = MaterialTheme.typography.titleMedium)
            steps.forEachIndexed { i, s ->
                Row(verticalAlignment = Alignment.Top) {
                    OutlinedTextField(s, { steps[i] = it.take(1000) }, Modifier.weight(1f), label = { Text(stringResource(R.string.editor_step_hint, i + 1)) })
                    if (steps.size > 1) IconButton(onClick = { steps.removeAt(i) }) { Icon(Icons.Filled.Close, stringResource(R.string.delete)) }
                }
            }
            OutlinedButton(onClick = { steps += "" }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.editor_add_step)) }

            OutlinedTextField(tips, { tips = it.take(2000) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.editor_tips)) }, minLines = 2)
            Text(stringResource(R.string.editor_look), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Vessels.forEach { v ->
                    DishArt(id ?: "new", v, emptyList(), course, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))
                        .border(3.dp, if (v == vessel) MaterialTheme.colorScheme.primary else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { vessel = v })
                }
            }
            Spacer(Modifier.height(48.dp))
        }
    }

    if (picking) {
        ModalBottomSheet(onDismissRequest = { picking = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            IngredientPicker(cat) { ingId ->
                picking = false
                val info = cat.ingredients[ingId]
                val unit = if (info?.gramsPer?.containsKey("piece") == true) "piece" else "g"
                lines += LineState(ingId, "", unit, "")
            }
        }
    }
    if (confirmDelete && id != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(stringResource(R.string.editor_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    c.appScope.launch { c.user.deleteUserRecipe(id) }
                    nav.back(); nav.back()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun unitText(key: String) = unitLabel(key)?.let { stringResource(it) } ?: key

private fun plain(d: Double) = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(it.filter(Char::isDigit).take(4)) }, modifier, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

@Composable
private fun Dropdown(
    label: String, current: String, options: List<Pair<String, String>>, modifier: Modifier = Modifier,
    labelOf: @Composable (String) -> String = { k -> options.first { it.first == k }.second },
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        OutlinedTextField(current, {}, Modifier.fillMaxWidth(), readOnly = true, label = { Text(label) }, singleLine = true,
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) })
        // Transparent layer on top so a tap anywhere opens the menu (a read-only field would swallow it).
        Box(Modifier.matchParentSize().clickable { open = true })
        DropdownMenu(open, { open = false }, Modifier.heightIn(max = 360.dp)) {
            options.forEach { (k, _) -> DropdownMenuItem(text = { Text(labelOf(k)) }, onClick = { open = false; onPick(k) }) }
        }
    }
}

@Composable
private fun IngredientPicker(cat: Catalog, onPick: (String) -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    val all = remember(cat) { cat.ingredients.values.sortedBy { it.name } }
    val shown = remember(q, all) {
        val n = TextNorm.norm(q)
        if (n.isBlank()) all else all.filter { i -> TextNorm.norm(i.name).contains(n) || i.aka.any { TextNorm.norm(it).contains(n) } }
    }
    Column(Modifier.fillMaxHeight(0.9f).navigationBarsPadding()) {
        Text(stringResource(R.string.editor_pick_ingredient), Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(q, { q = it.take(60) }, Modifier.fillMaxWidth().padding(16.dp), singleLine = true, leadingIcon = { Icon(Icons.Filled.Search, null) })
        LazyColumn {
            items(shown, key = { it.id }) { i ->
                ListItem(headlineContent = { Text(i.name) }, supportingContent = { if (i.aka.isNotEmpty()) Text(i.aka.joinToString(", ")) },
                    modifier = Modifier.clickable { onPick(i.id) })
            }
        }
    }
}
