package com.recipeatlas.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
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

private enum class Stage { LOADING, FAILED, ONBOARDING, MAIN }

@Composable
fun AppRoot(boot: Boot, settings: AppSettings?, onRetry: () -> Unit) {
    val stage = when {
        boot is Boot.Failed -> Stage.FAILED
        boot is Boot.Loading || settings == null -> Stage.LOADING
        !settings.onboarded -> Stage.ONBOARDING
        else -> Stage.MAIN
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Crossfade(stage, animationSpec = tween(Motion.TOTAL_MS), label = "stage") { s ->
            when (s) {
                Stage.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.loading_content), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Stage.FAILED -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(stringResource(R.string.loading_failed), style = MaterialTheme.typography.bodyLarge)
                        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                    }
                }
                Stage.ONBOARDING -> com.recipeatlas.ui.screens.OnboardingScreen()
                Stage.MAIN -> if (settings != null) MainContent(settings)
            }
        }
    }
}

private fun NavDestination?.isTab() = this != null && tabs.any { hasRoute(it.cls) }

private typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

private fun NavScope.betweenTabs() = initialState.destination.isTab() && targetState.destination.isTab()

@Composable
private fun MainContent(settings: AppSettings) {
    // Read inside the destinations: capturing the value itself would rebuild the whole graph on every settings change.
    val current by rememberUpdatedState(settings)
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val dest = entry?.destination
    // Before the first screen is known (cold start) the bar is already in place, so it does not slide in on every launch.
    val showBar = dest == null || dest.isTab()
    val actions = remember(nav) {
        Nav(
            go = { nav.navigate(it) { launchSingleTop = true } },
            // A second tap while the screen is already leaving must not close the one below it too.
            back = { if (nav.currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) nav.popBackStack() },
        )
    }
    var barPx by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        // On tablets keep reading width sensible instead of stretching lists across 1280dp.
        NavHost(
            nav, startDestination = ExploreRoute,
            modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 840.dp).fillMaxSize(),
            enterTransition = { if (betweenTabs()) Motion.fadeEnter() else Motion.slideEnter(this, SlideDirection.Start) },
            exitTransition = { if (betweenTabs()) Motion.fadeExit() else Motion.slideExit(this, SlideDirection.Start) },
            popEnterTransition = { if (betweenTabs()) Motion.fadeEnter() else Motion.slideEnter(this, SlideDirection.End) },
            popExitTransition = { if (betweenTabs()) Motion.fadeExit() else Motion.slideExit(this, SlideDirection.End) },
        ) {
            // Tabs leave room for the bar themselves, so nothing is laid out again while the bar slides away.
            composable<ExploreRoute> { AboveBar({ barPx }) { ExploreScreen(actions, current) } }
            composable<PantryRoute> { AboveBar({ barPx }) { PantryScreen(actions, current) } }
            composable<PlannerRoute> { AboveBar({ barPx }) { PlannerScreen(actions, current) } }
            composable<PassportRoute> { AboveBar({ barPx }) { PassportScreen(actions) } }
            composable<MeRoute> { AboveBar({ barPx }) { MeScreen(actions) } }
            composable<SearchRoute> { SearchScreen(actions, it.toRoute(), current) }
            composable<RecipeRoute> { RecipeScreen(actions, it.toRoute<RecipeRoute>().id, current) }
            composable<CookRoute> { val r = it.toRoute<CookRoute>(); CookScreen(actions, r.id, r.servings, current) }
            composable<CountryRoute> { CountryScreen(actions, it.toRoute<CountryRoute>().code) }
            composable<GroceryRoute> { GroceryScreen(actions) }
            composable<SettingsRoute> { SettingsScreen(actions, current) }
            composable<UpdatesRoute> { UpdatesScreen(actions, current) }
            composable<EditorRoute> { EditorScreen(actions, it.toRoute<EditorRoute>().id) }
            composable<QuizRoute> { QuizScreen(actions) }
            composable<SubstitutionsRoute> { SubstitutionsScreen(actions) }
            composable<AboutRoute> { AboutScreen(actions) }
            composable<BackupRoute> { BackupScreen(actions) }
            composable<ListRoute> { ListScreen(actions, it.toRoute<ListRoute>().kind) }
        }
        AnimatedVisibility(
            showBar, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(Motion.TOTAL_MS, easing = Motion.Easing)) { it },
            exit = slideOutVertically(tween(Motion.TOTAL_MS, easing = Motion.Easing)) { it },
        ) {
            TabBar(dest, Modifier.onSizeChanged { barPx = it.height }) { t ->
                nav.navigate(t.route) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }
}

@Composable
private fun AboveBar(barPx: () -> Int, content: @Composable () -> Unit) =
    Box(Modifier.padding(bottom = with(LocalDensity.current) { barPx().toDp() })) { content() }

@Composable
private fun TabBar(dest: NavDestination?, modifier: Modifier, onTab: (Tab) -> Unit) {
    // While the bar slides away keep the tab it belonged to highlighted.
    var current by remember { mutableStateOf(tabs.first()) }
    val shown = tabs.firstOrNull { dest?.hasRoute(it.cls) == true } ?: current
    SideEffect { current = shown }
    // Tab labels are one short word; at the largest system font they would be cut, so cap their scale here only.
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, minOf(d.fontScale, 1.3f))) {
        NavigationBar(modifier) {
            tabs.forEach { t ->
                NavigationBarItem(
                    selected = t == shown,
                    onClick = { onTab(t) },
                    icon = { Icon(t.icon, null) },
                    label = { Text(stringResource(t.label), maxLines = 1) },
                )
            }
        }
    }
}
