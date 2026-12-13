package com.recipeatlas.ui

import kotlinx.serialization.Serializable

@Serializable object ExploreRoute
@Serializable object PantryRoute
@Serializable object PlannerRoute
@Serializable object PassportRoute
@Serializable object MeRoute

@Serializable
data class SearchRoute(
    val query: String = "",
    val course: String? = null,
    val country: String? = null,
    val cuisine: String? = null,
    val collection: String? = null,
    val tag: String? = null,
    val quick: Boolean = false,
)

@Serializable data class RecipeRoute(val id: String)
@Serializable data class CookRoute(val id: String, val servings: Int)
@Serializable data class CountryRoute(val code: String)
@Serializable object GroceryRoute
@Serializable object SettingsRoute
@Serializable object UpdatesRoute
@Serializable data class EditorRoute(val id: String? = null)
@Serializable object QuizRoute
@Serializable object SubstitutionsRoute
@Serializable object AboutRoute
@Serializable object BackupRoute

/** kind: favorites | history | mine */
@Serializable data class ListRoute(val kind: String)
