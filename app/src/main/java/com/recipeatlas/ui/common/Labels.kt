package com.recipeatlas.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.recipeatlas.R
import com.recipeatlas.domain.Amount
import com.recipeatlas.domain.Currency
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.IngredientInfo
import com.recipeatlas.domain.Measure
import java.text.NumberFormat
import java.util.Locale

@StringRes
fun dietLabel(d: Diet): Int = when (d) {
    Diet.VEG -> R.string.diet_veg
    Diet.EGGETARIAN -> R.string.diet_eggetarian
    Diet.VEGAN -> R.string.diet_vegan
    Diet.JAIN -> R.string.diet_jain
    Diet.VRAT -> R.string.diet_vrat
    Diet.NO_PORK_ALCOHOL -> R.string.diet_no_pork_alcohol
    Diet.NO_BEEF -> R.string.diet_no_beef
    Diet.GLUTEN_FREE -> R.string.diet_gluten_free
    Diet.DAIRY_FREE -> R.string.diet_dairy_free
    Diet.NUT_FREE -> R.string.diet_nut_free
    Diet.EGG_FREE -> R.string.diet_egg_free
}

/** Diets shown as badges on a recipe (the rest are implied or noisy). */
val HeadlineDiets = listOf(Diet.VEGAN, Diet.JAIN, Diet.VRAT, Diet.VEG, Diet.EGGETARIAN, Diet.GLUTEN_FREE, Diet.DAIRY_FREE)

fun headlineDiets(diets: Set<Diet>): List<Diet> {
    val out = HeadlineDiets.filter { it in diets }.toMutableList()
    if (Diet.VEGAN in out) out.remove(Diet.VEG)
    if (Diet.VEG in out) out.remove(Diet.EGGETARIAN)
    return out
}

val Courses = listOf("breakfast", "main", "side", "soup", "salad", "snack", "dessert", "drink", "bread", "condiment")

@StringRes
fun courseLabel(c: String): Int = when (c) {
    "breakfast" -> R.string.course_breakfast
    "side" -> R.string.course_side
    "soup" -> R.string.course_soup
    "salad" -> R.string.course_salad
    "snack" -> R.string.course_snack
    "dessert" -> R.string.course_dessert
    "drink" -> R.string.course_drink
    "bread" -> R.string.course_bread
    "condiment" -> R.string.course_condiment
    else -> R.string.course_main
}

@StringRes
fun aisleLabel(a: String): Int = when (a) {
    "produce" -> R.string.aisle_produce
    "herbs" -> R.string.aisle_herbs
    "dairy" -> R.string.aisle_dairy
    "eggs" -> R.string.aisle_eggs
    "meat" -> R.string.aisle_meat
    "seafood" -> R.string.aisle_seafood
    "bakery" -> R.string.aisle_bakery
    "grains" -> R.string.aisle_grains
    "pulses" -> R.string.aisle_pulses
    "spices" -> R.string.aisle_spices
    "oils" -> R.string.aisle_oils
    "condiments" -> R.string.aisle_condiments
    "baking" -> R.string.aisle_baking
    "nuts" -> R.string.aisle_nuts
    "frozen" -> R.string.aisle_frozen
    "canned" -> R.string.aisle_canned
    "beverages" -> R.string.aisle_beverages
    "international" -> R.string.aisle_international
    else -> R.string.aisle_other
}

@StringRes
fun difficultyLabel(d: Int) = when (d) { 1 -> R.string.difficulty_1; 2 -> R.string.difficulty_2; else -> R.string.difficulty_3 }

@StringRes
fun spiceLabel(s: Int) = when (s) { 0 -> R.string.spice_0; 1 -> R.string.spice_1; 2 -> R.string.spice_2; else -> R.string.spice_3 }

@StringRes
fun unitLabel(key: String): Int? = when (key) {
    "g" -> R.string.unit_g
    "kg" -> R.string.unit_kg
    "ml" -> R.string.unit_ml
    "l" -> R.string.unit_l
    "tsp" -> R.string.unit_tsp
    "tbsp" -> R.string.unit_tbsp
    "cup" -> R.string.unit_cup
    "pinch" -> R.string.unit_pinch
    "sprig" -> R.string.unit_sprig
    "slice" -> R.string.unit_slice
    "handful" -> R.string.unit_handful
    "oz" -> R.string.unit_oz
    "lb" -> R.string.unit_lb
    else -> null
}

/** Unit-label lookup that also works outside composition. */
class AmountFormatter(private val unitText: (String) -> String, private val toTaste: String, private val asNeeded: String) {
    fun format(a: Amount, info: IngredientInfo?): String {
        if (a.unitKey == "to_taste") return if (a.value == null) asNeeded else toTaste
        val v = a.value ?: return asNeeded
        val whole = info?.tags?.contains("whole") == true && a.unitKey == "piece"
        val n = Measure.formatNumber(v, a.unitKey, whole)
        val u = unitText(a.unitKey)
        return if (u.isEmpty()) n else "$n $u"
    }
}

@Composable
fun rememberAmountFormatter(): AmountFormatter {
    val labels = listOf("g", "kg", "ml", "l", "tsp", "tbsp", "cup", "pinch", "sprig", "slice", "handful", "oz", "lb")
        .associateWith { k -> unitLabel(k)?.let { stringResource(it) } ?: "" }
    val toTaste = stringResource(R.string.to_taste)
    val asNeeded = stringResource(R.string.as_needed)
    return AmountFormatter({ labels[it] ?: "" }, toTaste, asNeeded)
}

@Composable
fun formatMinutes(min: Int): String =
    if (min < 60) stringResource(R.string.minutes_short, min)
    else if (min % 60 == 0) stringResource(R.string.hours_short, min / 60)
    else stringResource(R.string.hours_minutes_short, min / 60, min % 60)

fun formatCost(value: Double, currency: Currency): String {
    val f = NumberFormat.getCurrencyInstance(if (currency == Currency.INR) Locale("en", "IN") else Locale.US)
    f.maximumFractionDigits = if (value < 10) 2 else 0
    f.minimumFractionDigits = 0
    return f.format(value)
}

fun flagEmoji(iso2: String): String {
    if (iso2.length != 2 || !iso2.all { it in 'A'..'Z' }) return "🌍"
    return String(Character.toChars(0x1F1E6 + (iso2[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (iso2[1] - 'A')))
}
