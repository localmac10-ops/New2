package com.recipeatlas.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.Catalog
import com.recipeatlas.data.RecipeDetail
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.domain.Currency
import com.recipeatlas.domain.Measure
import com.recipeatlas.domain.RecipeLine
import com.recipeatlas.domain.UnitSystem
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.SearchRoute
import com.recipeatlas.ui.common.AmountFormatter
import com.recipeatlas.ui.common.EmptyState
import com.recipeatlas.ui.common.Pill
import com.recipeatlas.ui.common.RecipeImage
import com.recipeatlas.ui.common.SummaryArt
import com.recipeatlas.ui.common.contentWidth
import com.recipeatlas.ui.common.courseLabel
import com.recipeatlas.ui.common.dietLabel
import com.recipeatlas.ui.common.difficultyLabel
import com.recipeatlas.ui.common.flagEmoji
import com.recipeatlas.ui.common.formatCost
import com.recipeatlas.ui.common.formatMinutes
import com.recipeatlas.ui.common.headlineDiets
import com.recipeatlas.ui.common.rememberAmountFormatter
import com.recipeatlas.ui.common.spiceLabel
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeScreen(nav: Nav, id: String, settings: AppSettings) {
    val c = rememberContainer()
    val loaded by recipeState(id)
    val catalog by catalogState()
    val favs by favoritesState()
    val pantry by c.user.pantry.collectAsState()
    val cat = catalog
    val r = loaded?.recipe
    // What the lists already know is shown at once, in the same place, while the full recipe is read.
    val known = cat?.byId?.get(id)
    if (r == null && loaded == null && known != null) {
        Column {
            SummaryArt(known, contentWidth(), contentWidth() * 0.75f, Modifier.fillMaxWidth().aspectRatio(4f / 3f), known.title)
            Text(known.title, Modifier.padding(16.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        return
    }
    if (r == null || cat == null) {
        Column(Modifier.statusBarsPadding()) {
            IconButton(onClick = nav.back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            if (loaded != null) EmptyState(stringResource(if (cat == null) R.string.loading_content else R.string.recipe_missing))
        }
        return
    }
    var servings by rememberSaveable(id) { mutableIntStateOf(r.servings) }
    var units by rememberSaveable { mutableStateOf(settings.unitSystem) }
    var checked by rememberSaveable(id) { mutableStateOf(setOf<Int>()) }
    var subFor by remember { mutableStateOf<String?>(null) }
    var planDialog by remember { mutableStateOf(false) }
    var cookedDialog by remember { mutableStateOf(false) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val fmt = rememberAmountFormatter()
    val ctx = LocalContext.current
    val res = LocalResources.current
    val isFav = r.id in favs
    val groups = remember(r) { r.lines.withIndex().groupBy { it.value.group } }
    val groceryTitle = stringResource(R.string.grocery_list_title, LocalDate.now().toString())

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                Box {
                    RecipeImage(r.id, r.imagePath, r.artVessel, r.artColors, r.course, contentWidth(), contentWidth() * 0.75f, Modifier.fillMaxWidth().aspectRatio(4f / 3f), r.title)
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), nav.back)
                        Row {
                            if (r.isUser) RoundIcon(Icons.Filled.Edit, stringResource(R.string.edit)) { nav.editor(r.id) }
                            RoundIcon(Icons.Filled.Share, stringResource(R.string.share)) { share(ctx, r, cat, fmt, servings, units) }
                            RoundIcon(if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                stringResource(if (isFav) R.string.favorite_remove else R.string.favorite_add)) {
                                c.appScope.launch { c.user.setFavorite(r.id, !isFav) }
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(16.dp)) {
                    Text(r.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${flagEmoji(r.country)} ${cat.countryName(r.country)} · ${cat.cuisineName(r.cuisine)} · ${stringResource(courseLabel(r.course))}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { nav.search(SearchRoute(cuisine = r.cuisine)) },
                    )
                    if (r.isUser) Text(stringResource(R.string.your_recipe), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(8.dp))
                    if (r.description.isNotBlank()) Text(r.description, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        headlineDiets(r.diets).forEach { Pill(stringResource(dietLabel(it))) }
                    }
                    if (r.allergens.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        AllergenBanner(r.allergens.map { allergenName(it) }.joinToString(", "))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Stat(stringResource(R.string.prep), formatMinutes(r.prepMin))
                        Stat(stringResource(R.string.cook), formatMinutes(r.cookMin))
                        Stat(stringResource(R.string.filter_difficulty), stringResource(difficultyLabel(r.difficulty)))
                        Stat(stringResource(R.string.filter_spice), stringResource(spiceLabel(r.spice)))
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { planDialog = true }, Modifier.weight(1f)) {
                        Icon(Icons.Filled.CalendarMonth, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.add_to_plan), maxLines = 1)
                    }
                    FilledTonalButton(onClick = {
                        c.appScope.launch {
                            val n = c.user.addToGrocery(mapOf(r.id to servings), cat.ingredients, groceryskip(cat, pantry, settings), groceryTitle, fmt::format)
                            snack.showSnackbar(res.getQuantityString(R.plurals.added_to_grocery, n, n))
                        }
                    }, Modifier.weight(1f)) {
                        Icon(Icons.Filled.ShoppingCart, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.add_to_grocery), maxLines = 1)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ingredients), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { if (servings > 1) servings-- }) { Icon(Icons.Filled.Remove, null) }
                    Text(pluralStringResource(R.plurals.servings_n, servings, servings), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { if (servings < 50) servings++ }) { Icon(Icons.Filled.Add, null) }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    UnitSystem.entries.forEachIndexed { i, u ->
                        SegmentedButton(selected = units == u, onClick = { units = u }, shape = SegmentedButtonDefaults.itemShape(i, UnitSystem.entries.size)) {
                            Text(stringResource(when (u) { UnitSystem.ORIGINAL -> R.string.units_original; UnitSystem.METRIC -> R.string.units_metric; UnitSystem.US -> R.string.units_us }))
                        }
                    }
                }
            }
            groups.forEach { (group, lines) ->
                if (group != null) item { Text(group, Modifier.padding(start = 16.dp, top = 12.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                lines.forEach { (idx, line) ->
                    item(key = "ing$idx", contentType = "ingredient") {
                        IngredientRow(
                            line = line, name = cat.ingredientName(line.ingredientId),
                            amount = lineText(line, r.servings, servings, units, cat, fmt),
                            checked = idx in checked,
                            hasSubs = cat.substitutions[line.ingredientId]?.isNotEmpty() == true,
                            onCheck = { checked = if (idx in checked) checked - idx else checked + idx },
                            onSubs = { subFor = line.ingredientId },
                        )
                    }
                }
            }
            item {
                Button(onClick = { nav.cook(r.id, servings) }, Modifier.fillMaxWidth().padding(16.dp).height(52.dp)) {
                    Icon(Icons.Filled.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.start_cooking), style = MaterialTheme.typography.titleMedium)
                }
            }
            item { SectionTitle(stringResource(R.string.method)) }
            r.steps.forEachIndexed { i, s ->
                item(key = "step$i", contentType = "step") {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                            StepNumber(i + 1)
                        }
                        Text(s.text, Modifier.padding(start = 12.dp).weight(1f), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (r.tips.isNotEmpty()) {
                item { SectionTitle(stringResource(R.string.tips)) }
                r.tips.forEach { t -> item { Text("• $t", Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodyMedium) } }
            }
            if (r.story.isNotBlank()) {
                item { SectionTitle(stringResource(R.string.story)) }
                item {
                    Card(Modifier.padding(horizontal = 16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                        Text(r.story, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }
            item { NutritionCard(r, settings.currency) }
            item { AllergenCard(r, cat) }
            item {
                OutlinedButton(onClick = { cookedDialog = true }, Modifier.fillMaxWidth().padding(16.dp)) {
                    Icon(Icons.Filled.Verified, null); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.mark_cooked))
                }
            }
            if (!r.isUser) item {
                TextButton(onClick = { reportProblem(ctx, r) }, Modifier.padding(horizontal = 8.dp)) {
                    Icon(Icons.Outlined.WarningAmber, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.report_problem))
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    subFor?.let { ing ->
        ModalBottomSheet(onDismissRequest = { subFor = null }) {
            Column(Modifier.padding(16.dp).navigationBarsPadding()) {
                Text("${stringResource(R.string.substitutes)}: ${cat.ingredientName(ing)}", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                val subs = cat.substitutions[ing].orEmpty().flatMap { it.options }
                if (subs.isEmpty()) Text(stringResource(R.string.no_substitutes))
                subs.forEach { o ->
                    Row(Modifier.padding(vertical = 6.dp)) {
                        Icon(Icons.Filled.SwapHoriz, null, tint = MaterialTheme.colorScheme.secondary)
                        Text(o.text, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (planDialog) PlanDialog(onDismiss = { planDialog = false }) { day, slot ->
        planDialog = false
        c.appScope.launch { c.user.addToPlan(day, slot, r.id, servings) }
    }
    if (cookedDialog) CookedDialog(r, onDismiss = { cookedDialog = false }) { rating, note ->
        cookedDialog = false
        c.appScope.launch {
            val logId = c.user.logCook(r, cat.countries[r.country]?.region, com.recipeatlas.domain.Diet.toMask(r.diets))
            if (rating != null || !note.isNullOrBlank()) c.user.rateCook(logId, rating, note)
        }
        scope.launch { snack.showSnackbar(res.getString(R.string.cooked_stamp, cat.countryName(r.country))) }
    }
}

fun lineText(line: RecipeLine, baseServings: Int, servings: Int, units: UnitSystem, cat: Catalog, fmt: AmountFormatter): String {
    val info = cat.ingredients[line.ingredientId]
    val q = Measure.scale(line.qty, baseServings, servings)
    return fmt.format(Measure.convert(info, q, line.unit, units), info)
}

@Composable
private fun IngredientRow(line: RecipeLine, name: String, amount: String, checked: Boolean, hasSubs: Boolean, onCheck: () -> Unit, onSubs: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onCheck).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = { onCheck() })
        Column(Modifier.weight(1f)) {
            Text(
                name + if (line.optional) " (${stringResource(R.string.optional)})" else "",
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (checked) TextDecoration.LineThrough else null,
                color = if (checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (!line.note.isNullOrBlank()) Text(line.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(amount, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        if (hasSubs) IconButton(onClick = onSubs) { Icon(Icons.Filled.SwapHoriz, stringResource(R.string.substitutes), tint = MaterialTheme.colorScheme.secondary) }
        else Spacer(Modifier.width(48.dp))
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    FilledIconButton(onClick = onClick, shape = CircleShape, colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), contentColor = MaterialTheme.colorScheme.onSurface)) {
        AnimatedContent(icon, transitionSpec = { (scaleIn(initialScale = 0.6f) + fadeIn()) togetherWith fadeOut() }, label = "icon") { Icon(it, desc) }
    }
}

@Composable
fun StepNumber(n: Int) {
    androidx.compose.material3.Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(28.dp)) {
        Box(contentAlignment = Alignment.Center) { Text("$n", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer) }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun NutritionCard(r: RecipeDetail, currency: Currency) {
    SectionTitle(stringResource(R.string.nutrition))
    Card(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            val n = r.perServing
            Text(stringResource(R.string.kcal_value, n.kcal.roundToInt()), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(stringResource(R.string.protein), stringResource(R.string.grams_value, one(n.protein)))
                Stat(stringResource(R.string.carbs), stringResource(R.string.grams_value, one(n.carbs)))
                Stat(stringResource(R.string.fat), stringResource(R.string.grams_value, one(n.fat)))
                Stat(stringResource(R.string.fiber), stringResource(R.string.grams_value, one(n.fiber)))
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(stringResource(R.string.sugar), stringResource(R.string.grams_value, one(n.sugar)))
                Stat(stringResource(R.string.sodium), stringResource(R.string.mg_value, n.sodiumMg.roundToInt()))
                val cost = if (currency == Currency.INR) r.costInr else r.costUsd
                Stat(stringResource(R.string.cost_per_serving), formatCost(cost, currency))
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text(stringResource(R.string.nutrition_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.cost_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun one(v: Double) = "%.1f".format(v)

@OptIn(ExperimentalLayoutApi::class)
/** Shown at the top of a recipe so an allergy is not buried at the bottom of the page. */
@Composable
private fun AllergenBanner(names: String) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.WarningAmber, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
            Text(stringResource(R.string.allergen_banner, names), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@Composable
private fun AllergenCard(r: RecipeDetail, cat: Catalog) {
    SectionTitle(stringResource(R.string.allergens))
    Column(Modifier.padding(horizontal = 16.dp)) {
        if (r.allergens.isEmpty()) {
            Text(stringResource(R.string.no_allergens), style = MaterialTheme.typography.bodyMedium)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                r.allergens.forEach { a -> AssistChip(onClick = {}, label = { Text(allergenName(a)) }, leadingIcon = { Icon(Icons.Outlined.WarningAmber, null, Modifier.size(18.dp)) }) }
            }
        }
        val optional = r.lines.filter { it.optional }.mapNotNull { cat.ingredients[it.ingredientId] }.flatMap { it.allergens }.toSet() - r.allergens.toSet()
        if (optional.isNotEmpty()) {
            val names = optional.map { allergenName(it) }.joinToString(", ")
            Text(stringResource(R.string.allergens_optional, names), style = MaterialTheme.typography.bodySmall)
        }
        Text(stringResource(R.string.allergen_note), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun allergenName(a: String): String = stringResource(
    when (a) {
        "gluten" -> R.string.allergen_gluten
        "dairy" -> R.string.allergen_dairy
        "egg" -> R.string.allergen_egg
        "peanut" -> R.string.allergen_peanut
        "tree_nut" -> R.string.allergen_tree_nut
        "soy" -> R.string.allergen_soy
        "fish" -> R.string.allergen_fish
        "shellfish" -> R.string.allergen_shellfish
        "sesame" -> R.string.allergen_sesame
        "mustard" -> R.string.allergen_mustard
        "celery" -> R.string.allergen_celery
        "sulphite" -> R.string.allergen_sulphite
        "lupin" -> R.string.allergen_lupin
        else -> R.string.allergen_mollusc
    },
)

private val Slots = listOf("breakfast", "lunch", "dinner", "snack")

@androidx.annotation.StringRes
fun slotLabel(s: String) = when (s) {
    "breakfast" -> R.string.slot_breakfast
    "lunch" -> R.string.slot_lunch
    "snack" -> R.string.slot_snack
    else -> R.string.slot_dinner
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanDialog(onDismiss: () -> Unit, onPick: (epochDay: Long, slot: String) -> Unit) {
    val today = remember { LocalDate.now() }
    var day by remember { mutableLongStateOf(today.toEpochDay()) }
    var slot by remember { mutableStateOf("dinner") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_to_plan)) },
        text = {
            Column {
                Text(stringResource(R.string.plan_pick_day), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (0L..13L).forEach { i ->
                        val d = today.plusDays(i)
                        androidx.compose.material3.FilterChip(selected = day == d.toEpochDay(), onClick = { day = d.toEpochDay() },
                            label = { Text(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, LocalConfiguration.current.locales[0]) + " " + d.dayOfMonth) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.plan_pick_slot), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Slots.forEach { s -> androidx.compose.material3.FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(stringResource(slotLabel(s))) }) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(day, slot) }) { Text(stringResource(R.string.add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
fun CookedDialog(r: RecipeDetail, onDismiss: () -> Unit, onConfirm: (Int?, String?) -> Unit) {
    var rating by remember { mutableStateOf<Int?>(null) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.cooked_question)) },
        text = {
            Column {
                Text(r.title, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.rate_dish), style = MaterialTheme.typography.titleSmall)
                Row {
                    (1..5).forEach { i ->
                        IconButton(onClick = { rating = i }) {
                            Text(if ((rating ?: 0) >= i) "★" else "☆", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
                androidx.compose.material3.OutlinedTextField(note, { note = it.take(500) }, placeholder = { Text(stringResource(R.string.notes_hint)) }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(rating, note.ifBlank { null }) }) { Text(stringResource(R.string.mark_cooked)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Opens a prefilled issue page; if no browser can open it, falls back to the share sheet with the same text. */
private fun reportProblem(ctx: android.content.Context, r: RecipeDetail) {
    val title = "Recipe problem: ${r.title} (${r.id})"
    val body = "Recipe id: ${r.id}\nPack: ${r.packId}\nApp: ${com.recipeatlas.BuildConfig.VERSION_NAME}\n\nWhat is wrong (step number, ingredient, amount, time)?\n"
    val url = android.net.Uri.parse(com.recipeatlas.BuildConfig.REPORT_URL).buildUpon()
        .appendQueryParameter("title", title).appendQueryParameter("body", body).build()
    val opened = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!opened) {
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, title); putExtra(Intent.EXTRA_TEXT, "$title\n\n$body") }
        runCatching { ctx.startActivity(Intent.createChooser(send, title)) }
    }
}

private fun share(ctx: android.content.Context, r: RecipeDetail, cat: Catalog, fmt: AmountFormatter, servings: Int, units: UnitSystem) {
    val text = buildString {
        appendLine(r.title)
        appendLine("${cat.countryName(r.country)} · ${cat.cuisineName(r.cuisine)}")
        appendLine()
        appendLine("${ctx.getString(R.string.ingredients)} (${ctx.resources.getQuantityString(R.plurals.servings_n, servings, servings)})")
        r.lines.forEach { l ->
            appendLine("• ${lineText(l, r.servings, servings, units, cat, fmt)} ${cat.ingredientName(l.ingredientId)}" + (l.note?.let { " ($it)" } ?: ""))
        }
        appendLine()
        appendLine(ctx.getString(R.string.method))
        r.steps.forEachIndexed { i, s -> appendLine("${i + 1}. ${s.text}") }
        appendLine()
        append("— ${ctx.getString(R.string.app_name)}")
    }
    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, r.title); putExtra(Intent.EXTRA_TEXT, text) }
    ctx.startActivity(Intent.createChooser(send, r.title))
}

/** Pantry items, plus staples when the user assumes basics are at home. */
fun groceryskip(cat: Catalog, pantry: List<String>, settings: AppSettings): Set<String> =
    pantry.toSet() + if (settings.assumeStaples) cat.ingredients.values.filter { it.staple }.map { it.id } else emptyList()
