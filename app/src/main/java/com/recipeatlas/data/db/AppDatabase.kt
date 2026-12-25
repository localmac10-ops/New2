package com.recipeatlas.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        PackEntity::class, IngredientEntity::class, CountryEntity::class, CuisineEntity::class, RecipeEntity::class,
        SubstitutionEntity::class, CollectionEntity::class, BadgeEntity::class, L10nEntity::class,
        FavoriteEntity::class, CookLogEntity::class, PlanEntryEntity::class, GroceryListEntity::class,
        GroceryItemEntity::class, PantryItemEntity::class, QuizStatEntity::class,
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)], // 2: collection.windowDates
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun content(): ContentDao
    abstract fun user(): UserDao

    companion object {
        const val NAME = "recipe_atlas.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                // Future schema changes must ship Migrations; user data must never be dropped.
                .build()
    }
}
