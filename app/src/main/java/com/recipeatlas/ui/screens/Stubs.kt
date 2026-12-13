package com.recipeatlas.ui.screens

import androidx.compose.runtime.Composable
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.ui.Nav
import com.recipeatlas.ui.common.EmptyState

// TEMPORARY: replaced screen by screen; file must be gone before release.
@Composable fun MeScreen(nav: Nav) = EmptyState("me")
@Composable fun SettingsScreen(nav: Nav, settings: AppSettings) = EmptyState("settings")
@Composable fun UpdatesScreen(nav: Nav, settings: AppSettings) = EmptyState("updates")
@Composable fun EditorScreen(nav: Nav, id: String?) = EmptyState("editor")
@Composable fun AboutScreen(nav: Nav) = EmptyState("about")
@Composable fun BackupScreen(nav: Nav) = EmptyState("backup")
@Composable fun ListScreen(nav: Nav, kind: String) = EmptyState("list")
