package com.recipeatlas.ui.screens

import androidx.compose.runtime.Composable
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState

// TEMPORARY: replaced screen by screen; file must be gone before release.
@Composable fun CookScreen(nav: Nav, id: String, servings: Int, settings: AppSettings) = EmptyState("cook")
@Composable fun PantryScreen(nav: Nav, settings: AppSettings) = EmptyState("pantry")
@Composable fun PlannerScreen(nav: Nav, settings: AppSettings) = EmptyState("planner")
@Composable fun PassportScreen(nav: Nav) = EmptyState("passport")
@Composable fun MeScreen(nav: Nav) = EmptyState("me")
@Composable fun CountryScreen(nav: Nav, code: String) = EmptyState("country")
@Composable fun GroceryScreen(nav: Nav) = EmptyState("grocery")
@Composable fun SettingsScreen(nav: Nav, settings: AppSettings) = EmptyState("settings")
@Composable fun UpdatesScreen(nav: Nav, settings: AppSettings) = EmptyState("updates")
@Composable fun EditorScreen(nav: Nav, id: String?) = EmptyState("editor")
@Composable fun QuizScreen(nav: Nav) = EmptyState("quiz")
@Composable fun SubstitutionsScreen(nav: Nav) = EmptyState("subs")
@Composable fun AboutScreen(nav: Nav) = EmptyState("about")
@Composable fun BackupScreen(nav: Nav) = EmptyState("backup")
@Composable fun ListScreen(nav: Nav, kind: String) = EmptyState("list")
