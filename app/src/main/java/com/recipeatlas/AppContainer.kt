package com.recipeatlas

import android.app.Application
import android.content.Context
import com.recipeatlas.data.ContentRepository
import com.recipeatlas.data.UserRepository
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.prefs.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency container; one per process. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: AppDatabase = AppDatabase.build(context)
    val importer = PackImporter(db)
    val settings = SettingsRepository(context)
    val content = ContentRepository(context, db, importer, appScope)
    val user = UserRepository(db, importer)
    val timers = com.recipeatlas.timers.KitchenTimers(context.applicationContext, appScope)
}

class RecipeAtlasApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

val Context.container: AppContainer get() = (applicationContext as RecipeAtlasApp).container
