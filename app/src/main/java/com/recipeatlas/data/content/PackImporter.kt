package com.recipeatlas.data.content

import androidx.room.withTransaction
import com.recipeatlas.data.Codec
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.db.BadgeEntity
import com.recipeatlas.data.db.CollectionEntity
import com.recipeatlas.data.db.CountryEntity
import com.recipeatlas.data.db.CuisineEntity
import com.recipeatlas.data.db.IngredientEntity
import com.recipeatlas.data.db.L10nEntity
import com.recipeatlas.data.db.PackEntity
import com.recipeatlas.data.db.RecipeEntity
import com.recipeatlas.data.db.SubstitutionEntity
import com.recipeatlas.data.lines
import com.recipeatlas.data.toInfo
import com.recipeatlas.domain.Analysis
import com.recipeatlas.domain.Diet
import java.io.File
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * Imports a content pack. All rows of the pack are replaced in a single transaction,
 * so a failure leaves previous content untouched. User tables are never modified.
 */
class PackImporter(private val db: AppDatabase) {

    fun parseGz(input: InputStream): Pack = GZIPInputStream(input).bufferedReader(Charsets.UTF_8).use {
        PackJson.decodeFromString(Pack.serializer(), it.readText())
    }

    fun parse(text: String): Pack = PackJson.decodeFromString(Pack.serializer(), text)

    suspend fun import(pack: Pack, packDir: File?, now: Long = System.currentTimeMillis()) {
        require(pack.schema == SUPPORTED_SCHEMA) { "Unsupported pack schema ${pack.schema}" }
        require(pack.packId != USER_PACK) { "Reserved pack id" }
        val dao = db.content()
        val p = pack.packId
        db.withTransaction {
            dao.deleteIngredients(p); dao.deleteCountries(p); dao.deleteCuisines(p); dao.deleteRecipes(p)
            dao.deleteSubstitutions(p); dao.deleteCollections(p); dao.deleteBadges(p); dao.deleteL10n(p)

            dao.insertIngredients(pack.ingredients.map { it.toEntity(p) })
            dao.insertCountries(pack.countries.map { CountryEntity(it.code, p, it.name, it.region, it.lat, it.lon, it.story) })
            dao.insertCuisines(pack.cuisines.map { CuisineEntity(it.id, p, it.name, it.country, it.region, it.description) })
            dao.insertRecipes(pack.recipes.map { it.toEntity(p, packDir, now) })
            dao.insertSubstitutions(pack.substitutions.map { SubstitutionEntity(it.id, p, it.forId, Codec.encodeSubs(it.options)) })
            dao.insertCollections(pack.collections.map {
                CollectionEntity(
                    it.id, p, it.title, it.description, Codec.csv(it.recipes), it.window?.from, it.window?.to,
                    it.dates.takeIf { d -> d.isNotEmpty() }?.joinToString(";") { w -> "${w.from}..${w.to}" },
                )
            })
            dao.insertBadges(pack.badges.map {
                BadgeEntity(it.id, p, it.title, it.description, it.icon, it.rule.type, it.rule.n, it.rule.region ?: it.rule.diet ?: it.rule.course)
            })
            dao.insertL10n(l10nRows(pack))
            dao.upsertPack(PackEntity(p, pack.version, pack.title, pack.notes, now, packDir?.absolutePath))
            recomputeAnalysis()
        }
    }

    /** Recomputes diet/nutrition/cost for every recipe (incl. user recipes) against current ingredients. */
    suspend fun recomputeAnalysis() {
        val dao = db.content()
        val infos = dao.ingredients().associate { it.id to it.toInfo() }
        val all = db.query("SELECT id FROM recipe", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getString(0)) }
        }
        val updated = dao.recipesOnce(all).map { r -> analyzed(r, infos) }
        dao.insertRecipes(updated)
    }

    private fun analyzed(r: RecipeEntity, infos: Map<String, com.recipeatlas.domain.IngredientInfo>): RecipeEntity {
        val lines = r.lines()
        val a = Analysis.analyze(lines, infos, r.servings)
        return r.copy(
            requiredIds = Codec.csv(lines.filterNot { it.optional }.map { it.ingredientId }.distinct()),
            dietMask = Diet.toMask(a.diets),
            allergens = Codec.csv(a.allergens),
            kcal = a.perServing.kcal, protein = a.perServing.protein, carbs = a.perServing.carbs, fat = a.perServing.fat,
            fiber = a.perServing.fiber, sugar = a.perServing.sugar, sodiumMg = a.perServing.sodiumMg,
            costInr = a.costInrPerServing, costUsd = a.costUsdPerServing,
        )
    }

    private fun l10nRows(pack: Pack): List<L10nEntity> {
        val p = pack.packId
        val rows = mutableListOf<L10nEntity>()
        fun add(lang: String, key: String, v: String?) {
            if (!v.isNullOrBlank()) rows += L10nEntity(lang, key, p, v)
        }
        for ((lang, t) in pack.l10n) {
            t.ingredients.forEach { (id, x) ->
                add(lang, "i.$id.name", x.name)
                if (x.aka.isNotEmpty()) add(lang, "i.$id.aka", x.aka.joinToString(","))
            }
            t.countries.forEach { (id, x) -> add(lang, "c.$id.name", x.name); add(lang, "c.$id.story", x.story) }
            t.cuisines.forEach { (id, x) -> add(lang, "k.$id.name", x.name); add(lang, "k.$id.description", x.description) }
            t.recipes.forEach { (id, x) ->
                add(lang, "r.$id.title", x.title); add(lang, "r.$id.description", x.description); add(lang, "r.$id.story", x.story)
                x.steps?.let { add(lang, "r.$id.steps", Codec.encodeStrings(it)) }
                x.tips?.let { add(lang, "r.$id.tips", Codec.encodeStrings(it)) }
            }
            t.substitutions.forEach { (id, x) -> if (x.options.isNotEmpty()) add(lang, "s.$id.options", Codec.encodeStrings(x.options)) }
            t.collections.forEach { (id, x) -> add(lang, "o.$id.title", x.title); add(lang, "o.$id.description", x.description) }
            t.badges.forEach { (id, x) -> add(lang, "b.$id.title", x.title); add(lang, "b.$id.description", x.description) }
        }
        return rows
    }

    companion object {
        const val SUPPORTED_SCHEMA = 1
        const val USER_PACK = "user"
        const val CORE_PACK = "core"
    }
}

private fun PIngredient.toEntity(p: String) = IngredientEntity(
    id = id, packId = p, name = name, aisle = aisle,
    tags = Codec.csv(tags), allergens = Codec.csv(allergens), aka = Codec.csv(aka),
    kcal = nutrition.kcal, protein = nutrition.protein, carbs = nutrition.carbs, fat = nutrition.fat,
    fiber = nutrition.fiber, sugar = nutrition.sugar, sodiumMg = nutrition.sodiumMg,
    gramsPer = Codec.encodeGrams(gramsPer),
    priceInr = price["INR"] ?: 0.0, priceUsd = price["USD"] ?: 0.0, staple = staple,
)

private fun PRecipe.toEntity(p: String, packDir: File?, now: Long): RecipeEntity {
    val img = image?.let { rel -> packDir?.let { File(it, rel) } }?.takeIf { f ->
        // Only accept files that really live inside the pack folder.
        packDir != null && f.canonicalPath.startsWith(packDir.canonicalPath + File.separator) && f.isFile
    }
    return RecipeEntity(
        id = id, packId = p, title = title, country = country, cuisine = cuisine, course = course,
        description = description, story = story, servings = servings, prepMin = prepMin, cookMin = cookMin,
        difficulty = difficulty, spice = spice, tags = Codec.csv(tags), seasons = Codec.csv(seasons),
        ingredients = Codec.encodeLines(ingredients), steps = Codec.encodeSteps(steps), tips = Codec.encodeStrings(tips),
        artVessel = art?.vessel ?: "plate", artColors = Codec.csv(art?.colors.orEmpty()),
        imagePath = img?.absolutePath,
        requiredIds = "", dietMask = 0, allergens = "",
        kcal = 0.0, protein = 0.0, carbs = 0.0, fat = 0.0, fiber = 0.0, sugar = 0.0, sodiumMg = 0.0,
        costInr = 0.0, costUsd = 0.0, updatedAt = now,
    )
}
