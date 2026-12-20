package com.recipeatlas

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.recipeatlas.data.prefs.AppSettings
import com.recipeatlas.ui.AppRoot
import com.recipeatlas.ui.theme.RecipeAtlasTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.activity.viewModels

sealed interface Boot {
    data object Loading : Boot
    data object Ready : Boot
    data class Failed(val message: String) : Boot
}

class BootViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow<Boot>(Boot.Loading)
    val state: StateFlow<Boot> = _state
    val settings: StateFlow<AppSettings?> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init { boot() }

    fun boot() {
        _state.value = Boot.Loading
        viewModelScope.launch {
            _state.value = runCatching { c.content.ensureBundledContent(); runCatching { c.autoBackup.restoreIfFresh() } }
                .fold({ Boot.Ready }, { Boot.Failed(it.message ?: it.javaClass.simpleName) })
            // Multi-language search words load after the first screen is up; they only add matches, they never block it.
            if (_state.value is Boot.Ready) c.appScope.launch { runCatching { c.content.refreshSearchIndex() } }
        }
    }
}

class MainActivity : AppCompatActivity() {
    private val boot: BootViewModel by viewModels {
        androidx.lifecycle.viewmodel.viewModelFactory {
            addInitializer(BootViewModel::class) { BootViewModel(container) }
        }
    }

    /** Keeps the cloud-backed copy of the user's data current whenever the app leaves the screen. */
    override fun onStop() {
        super.onStop()
        container.appScope.launch { container.autoBackup.save() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setKeepOnScreenCondition { boot.state.value is Boot.Loading && boot.settings.value == null }
        enableEdgeToEdge()
        // Content language follows the active (per-app) locale.
        container.content.language.value = resources.configuration.locales[0].language.ifEmpty { "en" }
        setContent {
            val settings by boot.settings.collectAsStateWithLifecycle()
            val state by boot.state.collectAsStateWithLifecycle()
            RecipeAtlasTheme(settings?.theme ?: com.recipeatlas.data.prefs.ThemeMode.SYSTEM) {
                AppRoot(state, settings, onRetry = boot::boot)
            }
        }
    }
}
