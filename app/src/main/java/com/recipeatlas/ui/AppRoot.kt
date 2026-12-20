package com.recipeatlas.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.recipeatlas.Boot
import com.recipeatlas.R
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.ui.screens.AboutScreen
import com.recipeatlas.ui.screens.BackupScreen
import com.recipeatlas.ui.screens.CookScreen
import com.recipeatlas.ui.screens.CountryScreen
import com.recipeatlas.ui.screens.EditorScreen
import com.recipeatlas.ui.screens.ExploreScreen
import com.recipeatlas.ui.screens.GroceryScreen
import com.recipeatlas.ui.screens.ListScreen
import com.recipeatlas.ui.screens.MeScreen
import com.recipeatlas.ui.screens.PantryScreen
import com.recipeatlas.ui.screens.PassportScreen
import com.recipeatlas.ui.screens.PlannerScreen
import com.recipeatlas.ui.screens.QuizScreen
import com.recipeatlas.ui.screens.RecipeScreen
import com.recipeatlas.ui.screens.SearchScreen
import com.recipeatlas.ui.screens.SettingsScreen
import com.recipeatlas.ui.screens.SubstitutionsScreen
import com.recipeatlas.ui.screens.UpdatesScreen
import kotlin.reflect.KClass

private data class Tab(val route: Any, val cls: KClass<*>, val label: Int, val icon: ImageVector)

private val tabs = listOf(
    Tab(ExploreRoute, ExploreRoute::class, R.string.nav_explore, Icons.Filled.RestaurantMenu),
    Tab(PantryRoute, PantryRoute::class, R.string.nav_pantry, Icons.Filled.Kitchen),
    Tab(PlannerRoute, PlannerRoute::class, R.string.nav_planner, Icons.Filled.CalendarMonth),
    Tab(PassportRoute, PassportRoute::class, R.string.nav_passport, Icons.Filled.Public),
    Tab(MeRoute, MeRoute::class, R.string.nav_me, Icons.Filled.Person),
)

/** Navigation actions shared by all screens. */
class Nav(private val go: (Any) -> Unit, val back: () -> Unit) {
    fun recipe(id: String) = go(RecipeRoute(id))
    fun cook(id: String, servings: Int) = go(CookRoute(id, servings))
    fun search(r: SearchRoute = SearchRoute()) = go(r)
    fun country(code: String) = go(CountryRoute(code))
    fun grocery() = go(GroceryRoute)
    fun settings() = go(SettingsRoute)
    fun updates() = go(UpdatesRoute)
    fun editor(id: String? = null) = go(EditorRoute(id))
    fun quiz() = go(QuizRoute)
    fun substitutions() = go(SubstitutionsRoute)
    fun about() = go(AboutRoute)
    fun backup() = go(BackupRoute)
    fun list(kind: String) = go(ListRoute(kind))
}

@Composable
fun AppRoot(boot: Boot, settings: AppSettings?, onRetry: () -> Unit) {
    when {
        boot is Boot.Loading || (boot is Boot.Ready && settings == null) -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CircularProgressIndicator()
                Text(stringResource(R.string.loading_content), style = MaterialTheme.typography.bodyLarge)
            }
        }
        boot is Boot.Failed -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(stringResource(R.string.loading_failed), style = MaterialTheme.typography.bodyLarge)
                Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
            }
        }
        settings == null -> Unit
        !settings.onboarded -> com.recipeatlas.ui.screens.OnboardingScreen()
        else -> MainScaffold(settings)
    }
}

@Composable
private fun MainScaffold(settings: AppSettings) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    val showBar = tabs.any { t -> dest?.hierarchy?.any { it.hasRoute(t.cls) } == true }
    val actions = Nav(go = { nav.navigate(it) { launchSingleTop = true } }, back = { nav.popBackStack() })

    Scaffold(
        bottomBar = {
            // Tab labels are one short word; at the largest system font they would be cut, so cap their scale here only.
            val d = LocalDensity.current
            if (showBar) CompositionLocalProvider(LocalDensity provides Density(d.density, minOf(d.fontScale, 1.3f))) { NavigationBar {
                tabs.forEach { t ->
                    val selected = dest?.hierarchy?.any { it.hasRoute(t.cls) } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            nav.navigate(t.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(t.icon, null) },
                        label = { Text(stringResource(t.label), maxLines = 1) },
                    )
                }
            } }
        },
    ) { pad ->
        // On tablets keep reading width sensible instead of stretching lists across 1280dp.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        NavHost(nav, startDestination = ExploreRoute, modifier = Modifier.widthIn(max = 840.dp).padding(bottom = if (showBar) pad.calculateBottomPadding() else 0.dp)) {
            composable<ExploreRoute> { ExploreScreen(actions, settings) }
            composable<PantryRoute> { PantryScreen(actions, settings) }
            composable<PlannerRoute> { PlannerScreen(actions, settings) }
            composable<PassportRoute> { PassportScreen(actions) }
            composable<MeRoute> { MeScreen(actions) }
            composable<SearchRoute> { SearchScreen(actions, it.toRoute(), settings) }
            composable<RecipeRoute> { RecipeScreen(actions, it.toRoute<RecipeRoute>().id, settings) }
            composable<CookRoute> { val r = it.toRoute<CookRoute>(); CookScreen(actions, r.id, r.servings, settings) }
            composable<CountryRoute> { CountryScreen(actions, it.toRoute<CountryRoute>().code) }
            composable<GroceryRoute> { GroceryScreen(actions) }
            composable<SettingsRoute> { SettingsScreen(actions, settings) }
            composable<UpdatesRoute> { UpdatesScreen(actions, settings) }
            composable<EditorRoute> { EditorScreen(actions, it.toRoute<EditorRoute>().id) }
            composable<QuizRoute> { QuizScreen(actions) }
            composable<SubstitutionsRoute> { SubstitutionsScreen(actions) }
            composable<AboutRoute> { AboutScreen(actions) }
            composable<BackupRoute> { BackupScreen(actions) }
            composable<ListRoute> { ListScreen(actions, it.toRoute<ListRoute>().kind) }
        }
        }
    }
}
