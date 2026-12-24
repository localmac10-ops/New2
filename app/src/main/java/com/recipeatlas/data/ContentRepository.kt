package com.recipeatlas.data

import android.content.Context
import android.util.LruCache
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.db.CollectionEntity
import com.recipeatlas.data.db.CountryEntity
import com.recipeatlas.data.db.CuisineEntity
import com.recipeatlas.data.db.IngredientEntity
import com.recipeatlas.data.db.L10nEntity
import com.recipeatlas.data.db.RecipeEntity
import com.recipeatlas.data.db.RecipeIndexRow
import com.recipeatlas.data.db.SubstitutionEntity
import com.recipeatlas.domain.BadgeDef
import com.recipeatlas.domain.BadgeRule
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.IngredientInfo
import com.recipeatlas.domain.Nutrition
import com.recipeatlas.domain.RecipeLine
import com.recipeatlas.domain.RecipeSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class Country(val code: String, val name: String, val region: String, val lat: Double, val lon: Double, val story: String)
data class Cuisine(val id: String, val name: String, val country: String, val region: String?, val description: String)
data class RecipeCollection(
    val id: String, val title: String, val description: String, val recipeIds: List<String>,
    val from: String?, val to: String?, val dates: String? = null,
)
data class SubOption(val text: String, val uses: List<String>)
data class Substitution(val id: String, val forId: String, val options: List<SubOption>)

/** Everything needed to browse, filter and search, localized for [lang]. */
data class Catalog(
    val lang: String,
    val recipes: List<RecipeSummary>,
    val ingredients: Map<String, IngredientInfo>,
    val countries: Map<String, Country>,
    val cuisines: Map<String, Cuisine>,
    val substitutions: Map<String, List<Substitution>>,
    val collections: List<RecipeCollection>,
    val badges: List<BadgeDef>,
) {
    val byId: Map<String, RecipeSummary> = recipes.associateBy { it.id }
    fun ingredientName(id: String) = ingredients[id]?.name ?: id.replace('_', ' ')
    fun countryName(code: String) = countries[code]?.name ?: code
    fun cuisineName(id: String) = cuisines[id]?.name ?: id
    /** For pantry matching: ingredient -> alternative sets of ingredients. */
    val substitutionSets: Map<String, List<Set<String>>> = substitutions.mapValues { (_, subs) ->
        subs.flatMap { s -> s.options.map { it.uses.toSet() } }.filter { it.isNotEmpty() }
    }
}

data class Step(val text: String, val timerSec: Int?)

data class RecipeDetail(
    val id: String,
    val packId: String,
    val title: String,
    val description: String,
    val story: String,
    val country: String,
    val cuisine: String,
    val course: String,
    val servings: Int,
    val prepMin: Int,
    val cookMin: Int,
    val difficulty: Int,
    val spice: Int,
    val tags: List<String>,
    val seasons: List<String>,
    val lines: List<RecipeLine>,
    val steps: List<Step>,
    val tips: List<String>,
    val artVessel: String,
    val artColors: List<String>,
    val imagePath: String?,
    val diets: Set<Diet>,
    val allergens: List<String>,
    val perServing: Nutrition,
    val costInr: Double,
    val costUsd: Double,
) {
    val isUser get() = packId == PackImporter.USER_PACK
    val totalMin get() = prepMin + cookMin
}

@OptIn(ExperimentalCoroutinesApi::class)
class ContentRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val importer: PackImporter,
    scope: CoroutineScope,
) {
    private val dao = db.content()

    /** Installed content packs (core + any downloaded). */
    val packs = dao.packs()
    private val importLock = Mutex()

    /** Content language (2-letter). Set by the UI from the active app locale. */
    val language = MutableStateFlow("en")

    private val searchL10n = MutableStateFlow<List<L10nEntity>>(emptyList())

    val catalog: StateFlow<Catalog?> = language.flatMapLatest { lang ->
        val base = combine(dao.recipeIndex(), dao.ingredientsFlow(), dao.countries(), dao.cuisines(), dao.l10n(lang)) { r, i, c, k, t ->
            Base(r, i, c, k, t)
        }
        val extra = combine(dao.substitutions(), dao.collections(), dao.badges(), searchL10n) { s, o, b, sl -> Extra(s, o, b, sl) }
        combine(base, extra) { b, e -> buildCatalog(lang, b, e) }
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, null)

    private class Base(val r: List<RecipeIndexRow>, val i: List<IngredientEntity>, val c: List<CountryEntity>, val k: List<CuisineEntity>, val t: List<L10nEntity>)
    private class Extra(val s: List<SubstitutionEntity>, val o: List<CollectionEntity>, val b: List<com.recipeatlas.data.db.BadgeEntity>, val sl: List<L10nEntity>)

    private fun buildCatalog(lang: String, b: Base, e: Extra): Catalog {
        val tr = b.t.associate { it.key to it.value }
        fun t(key: String, fallback: String) = tr[key]?.takeIf { it.isNotBlank() } ?: fallback

        val ingredients = b.i.associate { ent ->
            val info = ent.toInfo()
            ent.id to info.copy(name = t("i.${ent.id}.name", ent.name))
        }
        val countries = b.c.associate { it.code to Country(it.code, t("c.${it.code}.name", it.name), it.region, it.lat, it.lon, t("c.${it.code}.story", it.story)) }
        val cuisines = b.k.associate { it.id to Cuisine(it.id, t("k.${it.id}.name", it.name), it.country, it.region, t("k.${it.id}.description", it.description)) }

        // Search keywords across all languages: every translated title + ingredient names/aliases.
        val allTitles = e.sl.filter { it.key.startsWith("r.") && it.key.endsWith(".title") }.groupBy { it.key.removePrefix("r.").removeSuffix(".title") }
        val ingWords = HashMap<String, StringBuilder>()
        for (ent in b.i) ingWords.getOrPut(ent.id) { StringBuilder() }.append(ent.name).append(' ').append(ent.aka.replace(',', ' ')).append(' ')
        for (row in e.sl) if (row.key.startsWith("i.")) {
            val id = row.key.substring(2, row.key.lastIndexOf('.'))
            ingWords.getOrPut(id) { StringBuilder() }.append(row.value.replace(',', ' ')).append(' ')
        }

        val countryEn = b.c.associate { it.code to it.name }
        val recipes = b.r.map { r ->
            val req = Codec.uncsv(r.requiredIds).toSet()
            val kw = buildString {
                append(r.title).append(' ')
                allTitles[r.id]?.forEach { append(it.value).append(' ') }
                append(countries[r.country]?.name ?: "").append(' ').append(countryEn[r.country] ?: "").append(' ')
                append(cuisines[r.cuisine]?.name ?: "").append(' ')
                for (id in req) ingWords[id]?.let { append(it) }
            }
            RecipeSummary(
                id = r.id, title = t("r.${r.id}.title", r.title), country = r.country, cuisine = r.cuisine, course = r.course,
                totalMin = r.prepMin + r.cookMin, difficulty = r.difficulty, spice = r.spice, dietMask = r.dietMask,
                tags = Codec.uncsv(r.tags).toSet(), seasons = Codec.uncsv(r.seasons).toSet(), kcal = r.kcal,
                costInr = r.costInr, costUsd = r.costUsd, ingredientIds = req,
                isUser = r.packId == PackImporter.USER_PACK, keywords = kw,
                vessel = r.artVessel, colors = Codec.uncsv(r.artColors), imagePath = r.imagePath,
            )
        }.sortedBy { it.title }

        val subs = e.s.map { s ->
            val translated = Codec.decodeStrings(tr["s.${s.id}.options"])
            val opts = Codec.decodeSubs(s.options).mapIndexed { i, o -> SubOption(translated.getOrNull(i) ?: o.text, o.uses) }
            Substitution(s.id, s.forId, opts)
        }.groupBy { it.forId }
        val collections = e.o.map {
            RecipeCollection(it.id, t("o.${it.id}.title", it.title), t("o.${it.id}.description", it.description), Codec.uncsv(it.recipeIds), it.windowFrom, it.windowTo, it.windowDates)
        }
        val badges = e.b.map { BadgeDef(it.id, t("b.${it.id}.title", it.title), t("b.${it.id}.description", it.description), it.icon, BadgeRule(it.ruleType, it.ruleN, it.ruleArg)) }
        return Catalog(lang, recipes, ingredients, countries, cuisines, subs, collections, badges)
    }

    /** Recently opened recipes, so going back to one (or on to Cook mode) shows it at once. Own recipes are left out: they can be edited. */
    private val recent = LruCache<String, RecipeDetail>(16)

    fun recentRecipe(id: String): RecipeDetail? = recent.get("$id|${language.value}")

    fun recipe(id: String): Flow<RecipeDetail?> = combine(dao.recipe(id), language) { r, lang -> r to lang }
        .map { (r, lang) -> r?.let { e -> detail(e, lang).also { if (!it.isUser) recent.put("$id|$lang", it) } } }
        .flowOn(Dispatchers.IO)

    suspend fun recipeOnce(id: String): RecipeDetail? = withContext(Dispatchers.IO) {
        dao.recipeOnce(id)?.let { detail(it, language.value) }
    }

    private suspend fun detail(r: RecipeEntity, lang: String): RecipeDetail {
        val tr = if (lang == "en") emptyMap() else dao.l10nPrefix(lang, "r.${r.id}.").associate { it.key to it.value }
        fun t(f: String, fallback: String) = tr["r.${r.id}.$f"]?.takeIf { it.isNotBlank() } ?: fallback
        val rawSteps = Codec.decodeSteps(r.steps)
        val trSteps = Codec.decodeStrings(tr["r.${r.id}.steps"]).takeIf { it.size == rawSteps.size }
        val rawTips = Codec.decodeStrings(r.tips)
        val trTips = Codec.decodeStrings(tr["r.${r.id}.tips"]).takeIf { it.size == rawTips.size }
        return RecipeDetail(
            id = r.id, packId = r.packId, title = t("title", r.title), description = t("description", r.description),
            story = t("story", r.story), country = r.country, cuisine = r.cuisine, course = r.course,
            servings = r.servings, prepMin = r.prepMin, cookMin = r.cookMin, difficulty = r.difficulty, spice = r.spice,
            tags = Codec.uncsv(r.tags), seasons = Codec.uncsv(r.seasons), lines = r.lines(),
            steps = rawSteps.mapIndexed { i, s -> Step(trSteps?.get(i) ?: s.text, s.timerSec) },
            tips = trTips ?: rawTips,
            artVessel = r.artVessel, artColors = Codec.uncsv(r.artColors), imagePath = r.imagePath,
            diets = Diet.fromMask(r.dietMask), allergens = Codec.uncsv(r.allergens),
            perServing = Nutrition(r.kcal, r.protein, r.carbs, r.fat, r.fiber, r.sugar, r.sodiumMg),
            costInr = r.costInr, costUsd = r.costUsd,
        )
    }

    /** Imports the bundled core pack when it is newer than what the database has. Safe to call repeatedly. */
    suspend fun ensureBundledContent() = withContext(Dispatchers.IO) {
        importLock.withLock {
            val bundled = context.assets.open("content/core.version").bufferedReader().use { it.readText().trim().toInt() }
            val installed = dao.pack(PackImporter.CORE_PACK)?.version ?: 0
            if (bundled > installed) {
                val pack = context.assets.open("content/core.pack").use { importer.parseGz(it) }
                importer.import(pack, packDir = null)
            }
        }
    }

    /** Called after any pack import. */
    suspend fun refreshSearchIndex() {
        searchL10n.value = withContext(Dispatchers.IO) { dao.searchableL10n() }
    }

    suspend fun <T> withImportLock(block: suspend () -> T): T = importLock.withLock { block() }
}
