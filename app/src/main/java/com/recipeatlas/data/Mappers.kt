package com.recipeatlas.data

import com.recipeatlas.data.content.PLine
import com.recipeatlas.data.content.PStep
import com.recipeatlas.data.content.PSubOption
import com.recipeatlas.data.content.PackJson
import com.recipeatlas.data.db.IngredientEntity
import com.recipeatlas.data.db.RecipeEntity
import com.recipeatlas.domain.IngredientInfo
import com.recipeatlas.domain.MeasureUnit
import com.recipeatlas.domain.Nutrition
import com.recipeatlas.domain.RecipeLine
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

object Codec {
    private val lines = ListSerializer(PLine.serializer())
    private val steps = ListSerializer(PStep.serializer())
    private val strings = ListSerializer(String.serializer())
    private val subs = ListSerializer(PSubOption.serializer())
    private val grams = MapSerializer(String.serializer(), Double.serializer())

    fun encodeLines(x: List<PLine>) = PackJson.encodeToString(lines, x)
    fun decodeLines(s: String): List<PLine> = runCatching { PackJson.decodeFromString(lines, s) }.getOrDefault(emptyList())
    fun encodeSteps(x: List<PStep>) = PackJson.encodeToString(steps, x)
    fun decodeSteps(s: String): List<PStep> = runCatching { PackJson.decodeFromString(steps, s) }.getOrDefault(emptyList())
    fun encodeStrings(x: List<String>) = PackJson.encodeToString(strings, x)
    fun decodeStrings(s: String?): List<String> = if (s.isNullOrEmpty()) emptyList() else runCatching { PackJson.decodeFromString(strings, s) }.getOrDefault(emptyList())
    fun encodeSubs(x: List<PSubOption>) = PackJson.encodeToString(subs, x)
    fun decodeSubs(s: String): List<PSubOption> = runCatching { PackJson.decodeFromString(subs, s) }.getOrDefault(emptyList())
    fun encodeGrams(x: Map<String, Double>) = PackJson.encodeToString(grams, x)
    fun decodeGrams(s: String): Map<String, Double> = runCatching { PackJson.decodeFromString(grams, s) }.getOrDefault(emptyMap())

    fun csv(x: Collection<String>) = x.joinToString(",")
    fun uncsv(s: String): List<String> = if (s.isEmpty()) emptyList() else s.split(',')
}

fun IngredientEntity.toInfo() = IngredientInfo(
    id = id,
    name = name,
    aisle = aisle,
    tags = Codec.uncsv(tags).toSet(),
    allergens = Codec.uncsv(allergens).toSet(),
    nutrition = Nutrition(kcal, protein, carbs, fat, fiber, sugar, sodiumMg),
    gramsPer = Codec.decodeGrams(gramsPer),
    priceInrPerKg = priceInr,
    priceUsdPerKg = priceUsd,
    staple = staple,
    aka = Codec.uncsv(aka),
)

fun PLine.toLine(): RecipeLine? = MeasureUnit.of(unit)?.let { RecipeLine(id, qty, it, note, optional, group) }

fun RecipeEntity.lines(): List<RecipeLine> = Codec.decodeLines(ingredients).mapNotNull { it.toLine() }
