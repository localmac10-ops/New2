package com.recipeatlas.data

import androidx.room.withTransaction
import com.recipeatlas.data.content.PLine
import com.recipeatlas.data.content.PStep
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.db.CookLogEntity
import com.recipeatlas.data.db.FavoriteEntity
import com.recipeatlas.data.db.GroceryItemEntity
import com.recipeatlas.data.db.GroceryListEntity
import com.recipeatlas.data.db.PantryItemEntity
import com.recipeatlas.data.db.PlanEntryEntity
import com.recipeatlas.data.db.QuizStatEntity
import com.recipeatlas.data.db.RecipeEntity
import com.recipeatlas.domain.GroceryMerger
import com.recipeatlas.domain.GroceryNeed
import com.recipeatlas.domain.IngredientInfo
import com.recipeatlas.domain.Measure
import com.recipeatlas.domain.MeasureUnit
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

data class UserRecipeDraft(
    val id: String?,
    val title: String,
    val country: String,
    val cuisine: String,
    val course: String,
    val description: String,
    val servings: Int,
    val prepMin: Int,
    val cookMin: Int,
    val difficulty: Int,
    val spice: Int,
    val lines: List<PLine>,
    val steps: List<PStep>,
    val tips: List<String>,
    val vessel: String,
    val colors: List<String>,
)

class UserRepository(private val db: AppDatabase, private val importer: PackImporter, scope: CoroutineScope) {
    private val dao = db.user()

    // What several screens show at once is kept in memory: a screen then opens with its real content
    // instead of an empty first frame that jumps when the database answers.
    private fun <T> Flow<T>.kept(scope: CoroutineScope, initial: T): StateFlow<T> = stateIn(scope, SharingStarted.Eagerly, initial)

    // ---------------- favorites
    val favorites: StateFlow<List<String>> = dao.favorites().kept(scope, emptyList())
    suspend fun setFavorite(id: String, fav: Boolean) =
        if (fav) dao.addFavorite(FavoriteEntity(id, System.currentTimeMillis())) else dao.removeFavorite(id)

    // ---------------- cook log
    val cookLog: StateFlow<List<CookLogEntity>> = dao.cookLog().kept(scope, emptyList())

    suspend fun logCook(r: RecipeDetail, region: String?, dietMask: Int, now: Long = System.currentTimeMillis()): Long {
        val day = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        return dao.addCook(CookLogEntity(0, r.id, r.title, r.country, r.cuisine, region, r.course, dietMask, now, day, null, null))
    }
    suspend fun rateCook(id: Long, rating: Int?, note: String?) = dao.rateCook(id, rating?.coerceIn(1, 5), note?.take(2000))
    suspend fun deleteCook(id: Long) = dao.deleteCook(id)

    // ---------------- pantry
    val pantry: StateFlow<List<String>> = dao.pantry().kept(scope, emptyList())
    suspend fun setPantry(id: String, has: Boolean) =
        if (has) dao.addPantry(listOf(PantryItemEntity(id, System.currentTimeMillis()))) else dao.removePantry(id)
    suspend fun addPantry(ids: Collection<String>) = dao.addPantry(ids.map { PantryItemEntity(it, System.currentTimeMillis()) })
    suspend fun clearPantry() = dao.clearPantry()

    // ---------------- plan
    fun plan(fromDay: Long, toDay: Long) = dao.plan(fromDay, toDay)
    suspend fun addToPlan(day: Long, slot: String, recipeId: String, servings: Int) =
        dao.addPlan(PlanEntryEntity(0, day, slot, recipeId, servings.coerceIn(1, 50)))
    suspend fun setPlanServings(id: Long, servings: Int) = dao.setPlanServings(id, servings.coerceIn(1, 50))
    suspend fun removePlan(id: Long) = dao.deletePlan(id)

    // ---------------- grocery
    val activeList = dao.activeList()
    val archivedLists = dao.archivedLists()
    fun items(listId: Long) = dao.items(listId)

    private suspend fun ensureList(title: String): Long = dao.activeListOnce()?.id
        ?: dao.addList(GroceryListEntity(0, title, System.currentTimeMillis(), false))

    /**
     * Adds merged ingredients for [recipes] (recipeId -> servings wanted) to the active list.
     * Items the user has in [skip] (pantry) are left out. Returns number of lines added.
     */
    suspend fun addToGrocery(
        recipes: Map<String, Int>,
        infos: Map<String, IngredientInfo>,
        skip: Set<String>,
        listTitle: String,
        amountFormatter: (com.recipeatlas.domain.Amount, IngredientInfo?) -> String,
    ): Int = withContext(Dispatchers.IO) {
        val entities = db.content().recipesOnce(recipes.keys.toList())
        val needs = entities.flatMap { r ->
            val want = recipes[r.id] ?: r.servings
            r.lines().filterNot { it.optional }.map { l ->
                GroceryNeed(l.ingredientId, Measure.scale(l.qty, r.servings, want), l.unit)
            }
        }
        val merged = GroceryMerger.merge(needs, infos, skip)
        db.withTransaction {
            val listId = ensureList(listTitle)
            val existing = dao.itemsOnce(listId)
            var pos = existing.maxOfOrNull { it.position } ?: 0
            dao.addItems(merged.map { line ->
                val info = infos[line.ingredientId]
                val text = buildList {
                    add(amountFormatter(line.amount, info))
                    line.extra.forEach { add(amountFormatter(it, info)) }
                }.filter { it.isNotBlank() }.joinToString(" + ")
                GroceryItemEntity(0, listId, line.ingredientId, info?.name ?: line.ingredientId, text, line.aisle, false, ++pos)
            })
        }
        merged.size
    }

    suspend fun addFreeItem(name: String, listTitle: String) = db.withTransaction {
        val listId = ensureList(listTitle)
        val pos = (dao.itemsOnce(listId).maxOfOrNull { it.position } ?: 0) + 1
        dao.addItems(listOf(GroceryItemEntity(0, listId, null, name.trim().take(200), "", "other", false, pos)))
    }
    suspend fun checkItem(id: Long, checked: Boolean) = dao.checkItem(id, checked)
    suspend fun deleteItem(id: Long) = dao.deleteItem(id)
    suspend fun clearChecked(listId: Long) = dao.clearChecked(listId)
    suspend fun archiveList(listId: Long) = dao.archiveList(listId)
    suspend fun deleteList(listId: Long) = db.withTransaction { dao.clearList(listId); dao.deleteList(listId) }

    // ---------------- quiz
    val quiz: StateFlow<QuizStatEntity?> = dao.quiz().kept(scope, null)
    suspend fun recordQuiz(correct: Boolean, run: Int) {
        val q = dao.quizOnce() ?: QuizStatEntity(1, 0, 0, 0)
        dao.saveQuiz(q.copy(answered = q.answered + 1, correct = q.correct + if (correct) 1 else 0, bestRun = maxOf(q.bestRun, run)))
    }

    // ---------------- own recipes
    suspend fun saveUserRecipe(d: UserRecipeDraft): String = withContext(Dispatchers.IO) {
        val id = d.id ?: ("u-" + UUID.randomUUID().toString().take(12))
        val lines = d.lines.filter { MeasureUnit.of(it.unit) != null }
        val entity = RecipeEntity(
            id = id, packId = PackImporter.USER_PACK, title = d.title.trim().take(120), country = d.country, cuisine = d.cuisine,
            course = d.course, description = d.description.trim().take(500), story = "",
            servings = d.servings.coerceIn(1, 50), prepMin = d.prepMin.coerceIn(0, 4320), cookMin = d.cookMin.coerceIn(0, 4320),
            difficulty = d.difficulty.coerceIn(1, 3), spice = d.spice.coerceIn(0, 3), tags = "", seasons = "",
            ingredients = Codec.encodeLines(lines), steps = Codec.encodeSteps(d.steps.filter { it.text.isNotBlank() }),
            tips = Codec.encodeStrings(d.tips.filter { it.isNotBlank() }), artVessel = d.vessel, artColors = Codec.csv(d.colors),
            imagePath = null, requiredIds = "", dietMask = 0, allergens = "",
            kcal = 0.0, protein = 0.0, carbs = 0.0, fat = 0.0, fiber = 0.0, sugar = 0.0, sodiumMg = 0.0, costInr = 0.0, costUsd = 0.0,
            updatedAt = System.currentTimeMillis(),
        )
        db.withTransaction {
            db.content().insertRecipes(listOf(entity))
            importer.recomputeAnalysis()
        }
        id
    }

    suspend fun deleteUserRecipe(id: String) = db.withTransaction {
        dao.deleteUserRecipe(id)
        dao.removeFavorite(id)
    }
}
