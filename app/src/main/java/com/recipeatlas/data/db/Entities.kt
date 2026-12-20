package com.recipeatlas.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------- content (replaced by pack imports)

@Entity(tableName = "pack")
data class PackEntity(
    @PrimaryKey val id: String,
    val version: Int,
    val title: String,
    val notes: String,
    val installedAt: Long,
    /** Folder under filesDir holding this pack's images, or null. */
    val dir: String?,
)

@Entity(tableName = "ingredient", indices = [Index("packId")])
data class IngredientEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val name: String,
    val aisle: String,
    val tags: String,
    val allergens: String,
    val aka: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val sugar: Double,
    val sodiumMg: Double,
    /** JSON object unit -> grams. */
    val gramsPer: String,
    val priceInr: Double,
    val priceUsd: Double,
    val staple: Boolean,
)

@Entity(tableName = "country", indices = [Index("packId")])
data class CountryEntity(
    @PrimaryKey val code: String,
    val packId: String,
    val name: String,
    val region: String,
    val lat: Double,
    val lon: Double,
    val story: String,
)

@Entity(tableName = "cuisine", indices = [Index("packId"), Index("country")])
data class CuisineEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val name: String,
    val country: String,
    val region: String?,
    val description: String,
)

@Entity(tableName = "recipe", indices = [Index("packId"), Index("country"), Index("cuisine")])
@Serializable
data class RecipeEntity(
    @PrimaryKey val id: String,
    /** "user" for the user's own recipes. */
    val packId: String,
    val title: String,
    val country: String,
    val cuisine: String,
    val course: String,
    val description: String,
    val story: String,
    val servings: Int,
    val prepMin: Int,
    val cookMin: Int,
    val difficulty: Int,
    val spice: Int,
    val tags: String,
    val seasons: String,
    /** JSON list of PLine. */
    val ingredients: String,
    /** JSON list of PStep. */
    val steps: String,
    /** JSON list of String. */
    val tips: String,
    val artVessel: String,
    val artColors: String,
    /** Absolute file path of a picture, or null for drawn art. */
    val imagePath: String?,
    /** Required ingredient ids, comma separated (pantry matching). */
    val requiredIds: String,
    val dietMask: Int,
    val allergens: String,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double,
    val sugar: Double,
    val sodiumMg: Double,
    val costInr: Double,
    val costUsd: Double,
    val updatedAt: Long,
)

/** Light projection of [RecipeEntity] for lists and search. */
data class RecipeIndexRow(
    val id: String,
    val packId: String,
    val title: String,
    val country: String,
    val cuisine: String,
    val course: String,
    val prepMin: Int,
    val cookMin: Int,
    val difficulty: Int,
    val spice: Int,
    val tags: String,
    val seasons: String,
    val artVessel: String,
    val artColors: String,
    val imagePath: String?,
    val requiredIds: String,
    val dietMask: Int,
    val kcal: Double,
    val costInr: Double,
    val costUsd: Double,
)

@Entity(tableName = "substitution", indices = [Index("packId"), Index("forId")])
data class SubstitutionEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val forId: String,
    /** JSON list of PSubOption. */
    val options: String,
)

@Entity(tableName = "collection", indices = [Index("packId")])
data class CollectionEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val title: String,
    val description: String,
    val recipeIds: String,
    val windowFrom: String?,
    val windowTo: String?,
    /** "from..to" dated windows joined with ';' (see PCollection.dates), or null. */
    @ColumnInfo(defaultValue = "NULL") val windowDates: String? = null,
)

@Entity(tableName = "badge", indices = [Index("packId")])
data class BadgeEntity(
    @PrimaryKey val id: String,
    val packId: String,
    val title: String,
    val description: String,
    val icon: String,
    val ruleType: String,
    val ruleN: Int,
    val ruleArg: String?,
)

/** Translations. key examples: r.<id>.title, r.<id>.steps (JSON list), i.<id>.name, c.<code>.name */
@Entity(tableName = "l10n", primaryKeys = ["lang", "key"], indices = [Index("packId")])
data class L10nEntity(
    val lang: String,
    val key: String,
    val packId: String,
    val value: String,
)

// ---------------------------------------------------------------- user data (never touched by imports)

@Entity(tableName = "favorite")
@Serializable
data class FavoriteEntity(@PrimaryKey val recipeId: String, val createdAt: Long)

@Entity(tableName = "cook_log", indices = [Index("recipeId"), Index("epochDay")])
@Serializable
data class CookLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: String,
    /** Snapshot so stamps survive content changes. */
    val title: String,
    val country: String,
    val cuisine: String,
    val region: String?,
    val course: String,
    val dietMask: Int,
    val cookedAt: Long,
    val epochDay: Long,
    val rating: Int?,
    val note: String?,
)

@Entity(tableName = "plan_entry", indices = [Index("epochDay")])
@Serializable
data class PlanEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    /** breakfast | lunch | dinner | snack */
    val slot: String,
    val recipeId: String,
    val servings: Int,
)

@Entity(tableName = "grocery_list")
@Serializable
data class GroceryListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val archived: Boolean,
)

@Entity(tableName = "grocery_item", indices = [Index("listId")])
@Serializable
data class GroceryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    /** Null for free-text items. */
    val ingredientId: String?,
    val name: String,
    /** Pre-formatted amount like "2 ½ piece" or empty. */
    val amount: String,
    val aisle: String,
    val checked: Boolean,
    val position: Int,
)

@Entity(tableName = "pantry_item")
@Serializable
data class PantryItemEntity(@PrimaryKey val ingredientId: String, val addedAt: Long)

@Entity(tableName = "quiz_stat")
@Serializable
data class QuizStatEntity(
    @PrimaryKey val id: Int = 1,
    val answered: Int,
    val correct: Int,
    val bestRun: Int,
)
