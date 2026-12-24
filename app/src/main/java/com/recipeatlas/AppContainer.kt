package com.recipeatlas

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import com.recipeatlas.data.ContentRepository
import com.recipeatlas.data.UserRepository
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.prefs.SettingsRepository
import com.recipeatlas.data.update.UpdateScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Manual dependency container; one per process. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: AppDatabase = AppDatabase.build(context)
    val importer = PackImporter(db)
    val settings = SettingsRepository(context)
    val content = ContentRepository(context, db, importer, appScope)
    val user = UserRepository(db, importer, appScope)
    val backup = com.recipeatlas.data.Backup(db, importer)
    val autoBackup = com.recipeatlas.data.AutoBackup(backup, context.filesDir)
    val crashLog = com.recipeatlas.data.CrashLog(
        context.filesDir,
        "App: ${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})\nAndroid: ${android.os.Build.VERSION.SDK_INT}\nDevice: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
    )
    val updater = com.recipeatlas.data.update.PackUpdater(db, importer, content, settings, context.filesDir)
    val timers = com.recipeatlas.timers.KitchenTimers(context.applicationContext, appScope)
}

class RecipeAtlasApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    /** On-demand WorkManager init: safe to call WorkManager.getInstance() from onCreate below. */
    override val workManagerConfiguration: Configuration get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.crashLog.install()
        // Keep the weekly pack check in step with the user's update settings.
        container.appScope.launch {
            container.settings.settings.map { it.autoUpdate to it.wifiOnly }.distinctUntilChanged().collect { (on, wifi) ->
                UpdateScheduler.apply(this@RecipeAtlasApp, on, wifi)
            }
        }
    }
}

val Context.container: AppContainer get() = (applicationContext as RecipeAtlasApp).container
