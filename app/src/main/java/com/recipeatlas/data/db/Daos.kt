package com.recipeatlas.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ContentDao {
    @Query("SELECT * FROM pack") fun packs(): Flow<List<PackEntity>>
    @Query("SELECT * FROM pack") suspend fun packsOnce(): List<PackEntity>
    @Query("SELECT * FROM pack WHERE id = :id") suspend fun pack(id: String): PackEntity?

    @Upsert suspend fun upsertPack(p: PackEntity)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertIngredients(x: List<IngredientEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCountries(x: List<CountryEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCuisines(x: List<CuisineEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertRecipes(x: List<RecipeEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertSubstitutions(x: List<SubstitutionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCollections(x: List<CollectionEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertBadges(x: List<BadgeEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertL10n(x: List<L10nEntity>)

    @Query("DELETE FROM ingredient WHERE packId = :p") suspend fun deleteIngredients(p: String)
    @Query("DELETE FROM country WHERE packId = :p") suspend fun deleteCountries(p: String)
    @Query("DELETE FROM cuisine WHERE packId = :p") suspend fun deleteCuisines(p: String)
    @Query("DELETE FROM recipe WHERE packId = :p") suspend fun deleteRecipes(p: String)
    @Query("DELETE FROM substitution WHERE packId = :p") suspend fun deleteSubstitutions(p: String)
    @Query("DELETE FROM collection WHERE packId = :p") suspend fun deleteCollections(p: String)
    @Query("DELETE FROM badge WHERE packId = :p") suspend fun deleteBadges(p: String)
    @Query("DELETE FROM l10n WHERE packId = :p") suspend fun deleteL10n(p: String)

    @Query("SELECT * FROM ingredient") suspend fun ingredients(): List<IngredientEntity>
    @Query("SELECT * FROM ingredient") fun ingredientsFlow(): Flow<List<IngredientEntity>>
    @Query("SELECT * FROM country") fun countries(): Flow<List<CountryEntity>>
    @Query("SELECT * FROM cuisine") fun cuisines(): Flow<List<CuisineEntity>>
    /** Only the columns the browse/search list needs: skips steps, tips, story and ingredient JSON of every recipe. */
    @Query("SELECT id, packId, title, country, cuisine, course, prepMin, cookMin, difficulty, spice, tags, seasons, artVessel, artColors, imagePath, requiredIds, dietMask, kcal, costInr, costUsd FROM recipe")
    fun recipeIndex(): Flow<List<RecipeIndexRow>>
    @Query("SELECT * FROM recipe WHERE id = :id") fun recipe(id: String): Flow<RecipeEntity?>
    @Query("SELECT * FROM recipe WHERE id = :id") suspend fun recipeOnce(id: String): RecipeEntity?
    @Query("SELECT * FROM recipe") suspend fun allRecipesOnce(): List<RecipeEntity>
    /** For a handful of ids: SQLite up to Android 11 accepts at most 999 in one query. */
    @Query("SELECT * FROM recipe WHERE id IN (:ids)") suspend fun recipesOnce(ids: List<String>): List<RecipeEntity>
    @Query("SELECT * FROM substitution") fun substitutions(): Flow<List<SubstitutionEntity>>
    @Query("SELECT * FROM collection") fun collections(): Flow<List<CollectionEntity>>
    @Query("SELECT * FROM badge") fun badges(): Flow<List<BadgeEntity>>
    /** Names and titles for the catalog. Recipe descriptions, stories, steps and tips are read per recipe instead. */
    @Query("SELECT * FROM l10n WHERE lang = :lang AND (key NOT LIKE 'r.%' OR key LIKE 'r.%.title')") fun l10n(lang: String): Flow<List<L10nEntity>>
    @Query("SELECT * FROM l10n WHERE lang = :lang AND key LIKE :prefix || '%'") suspend fun l10nPrefix(lang: String, prefix: String): List<L10nEntity>
    @Query("SELECT * FROM l10n WHERE key LIKE '%.title' OR key LIKE 'i.%.name' OR key LIKE 'i.%.aka'") suspend fun searchableL10n(): List<L10nEntity>
}

@Dao
interface UserDao {
    @Query("SELECT recipeId FROM favorite ORDER BY createdAt DESC") fun favorites(): Flow<List<String>>
    @Upsert suspend fun addFavorite(f: FavoriteEntity)
    @Query("DELETE FROM favorite WHERE recipeId = :id") suspend fun removeFavorite(id: String)

    @Query("SELECT * FROM cook_log ORDER BY cookedAt DESC") fun cookLog(): Flow<List<CookLogEntity>>
    @Insert suspend fun addCook(c: CookLogEntity): Long
    @Query("UPDATE cook_log SET rating = :rating, note = :note WHERE id = :id") suspend fun rateCook(id: Long, rating: Int?, note: String?)
    @Query("DELETE FROM cook_log WHERE id = :id") suspend fun deleteCook(id: Long)

    @Query("SELECT * FROM plan_entry WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay, slot") fun plan(from: Long, to: Long): Flow<List<PlanEntryEntity>>
    @Query("SELECT * FROM plan_entry WHERE epochDay BETWEEN :from AND :to") suspend fun planOnce(from: Long, to: Long): List<PlanEntryEntity>
    @Insert suspend fun addPlan(p: PlanEntryEntity): Long
    @Query("UPDATE plan_entry SET servings = :servings WHERE id = :id") suspend fun setPlanServings(id: Long, servings: Int)
    @Query("DELETE FROM plan_entry WHERE id = :id") suspend fun deletePlan(id: Long)

    @Query("SELECT * FROM grocery_list WHERE archived = 0 ORDER BY createdAt DESC LIMIT 1") fun activeList(): Flow<GroceryListEntity?>
    @Query("SELECT * FROM grocery_list WHERE archived = 0 ORDER BY createdAt DESC LIMIT 1") suspend fun activeListOnce(): GroceryListEntity?
    @Query("SELECT * FROM grocery_list WHERE archived = 1 ORDER BY createdAt DESC") fun archivedLists(): Flow<List<GroceryListEntity>>
    @Insert suspend fun addList(l: GroceryListEntity): Long
    @Query("UPDATE grocery_list SET archived = 1 WHERE id = :id") suspend fun archiveList(id: Long)
    @Query("DELETE FROM grocery_list WHERE id = :id") suspend fun deleteList(id: Long)
    @Query("SELECT * FROM grocery_item WHERE listId = :listId ORDER BY checked, position") fun items(listId: Long): Flow<List<GroceryItemEntity>>
    @Query("SELECT * FROM grocery_item WHERE listId = :listId") suspend fun itemsOnce(listId: Long): List<GroceryItemEntity>
    @Insert suspend fun addItems(items: List<GroceryItemEntity>)
    @Query("UPDATE grocery_item SET checked = :checked WHERE id = :id") suspend fun checkItem(id: Long, checked: Boolean)
    @Query("DELETE FROM grocery_item WHERE id = :id") suspend fun deleteItem(id: Long)
    @Query("DELETE FROM grocery_item WHERE listId = :listId AND checked = 1") suspend fun clearChecked(listId: Long)
    @Query("DELETE FROM grocery_item WHERE listId = :listId") suspend fun clearList(listId: Long)

    @Query("SELECT ingredientId FROM pantry_item") fun pantry(): Flow<List<String>>
    @Upsert suspend fun addPantry(p: List<PantryItemEntity>)
    @Query("DELETE FROM pantry_item WHERE ingredientId = :id") suspend fun removePantry(id: String)
    @Query("DELETE FROM pantry_item") suspend fun clearPantry()

    @Query("SELECT * FROM quiz_stat WHERE id = 1") fun quiz(): Flow<QuizStatEntity?>
    @Query("SELECT * FROM quiz_stat WHERE id = 1") suspend fun quizOnce(): QuizStatEntity?
    @Upsert suspend fun saveQuiz(q: QuizStatEntity)

    // Backup helpers
    @Query("SELECT * FROM favorite") suspend fun allFavorites(): List<FavoriteEntity>
    @Query("SELECT * FROM cook_log") suspend fun allCooks(): List<CookLogEntity>
    @Query("SELECT * FROM plan_entry") suspend fun allPlan(): List<PlanEntryEntity>
    @Query("SELECT * FROM grocery_list") suspend fun allLists(): List<GroceryListEntity>
    @Query("SELECT * FROM grocery_item") suspend fun allItems(): List<GroceryItemEntity>
    @Query("SELECT * FROM pantry_item") suspend fun allPantry(): List<PantryItemEntity>
    @Query("SELECT * FROM recipe WHERE packId = 'user'") suspend fun userRecipes(): List<RecipeEntity>
    @Query("DELETE FROM recipe WHERE id = :id AND packId = 'user'") suspend fun deleteUserRecipe(id: String)

    @Upsert suspend fun upsertFavorites(x: List<FavoriteEntity>)
    @Upsert suspend fun upsertCooks(x: List<CookLogEntity>)
    @Upsert suspend fun upsertPlan(x: List<PlanEntryEntity>)
    @Upsert suspend fun upsertLists(x: List<GroceryListEntity>)
    @Upsert suspend fun upsertItems(x: List<GroceryItemEntity>)
    @Query("DELETE FROM favorite") suspend fun wipeFavorites()
    @Query("DELETE FROM cook_log") suspend fun wipeCooks()
    @Query("DELETE FROM plan_entry") suspend fun wipePlan()
    @Query("DELETE FROM grocery_item") suspend fun wipeItems()
    @Query("DELETE FROM grocery_list") suspend fun wipeLists()
    @Query("DELETE FROM recipe WHERE packId = 'user'") suspend fun wipeUserRecipes()
}
