package com.recipeatlas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.db.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The bundled pack must parse and import cleanly into a fresh database, twice (re-import replaces, never duplicates). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PackImportTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private var mostValues = 0
    private val db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries()
        .setQueryCallback({ _, args -> mostValues = maxOf(mostValues, args.size) }, Runnable::run)
        .build()

    @After fun close() = db.close()

    @Test
    fun bundledPackImports() = runBlocking {
        val importer = PackImporter(db)
        val pack = ctx.assets.open("content/core.pack").use { importer.parseGz(it) }
        val version = ctx.assets.open("content/core.version").bufferedReader().use { it.readText().trim().toInt() }
        assertEquals(version, pack.version)

        importer.import(pack, packDir = null)
        importer.import(pack, packDir = null)
        // SQLite up to Android 11 refuses a query with more than 999 values; the newer one used by this test does not.
        assertTrue("a query binds $mostValues values", mostValues in 1..999)

        val dao = db.content()
        assertEquals(pack.version, dao.pack(PackImporter.CORE_PACK)?.version)
        assertEquals(pack.recipes.size, dao.recipeIndex().first().size)
        assertTrue(pack.ingredients.isNotEmpty())
    }

    @Test
    fun everyLanguageNamesEveryRecipe() = runBlocking {
        val pack = ctx.assets.open("content/core.pack").use { PackImporter(db).parseGz(it) }
        assertEquals(setOf("hi", "bn", "mr", "ta", "te", "gu", "kn", "ml", "pa", "es", "fr", "ar"), pack.l10n.keys)
        for ((lang, t) in pack.l10n) {
            val missing = pack.recipes.map { it.id }.filter { t.recipes[it]?.title.isNullOrBlank() || t.recipes[it]?.description.isNullOrBlank() }
            assertTrue("$lang lacks title/description for ${missing.take(5)} (${missing.size})", missing.isEmpty())
            assertEquals("$lang ingredients", pack.ingredients.size, t.ingredients.size)
        }
    }

    @Test
    fun translatedLanguagesHaveEveryStepList() = runBlocking {
        val pack = ctx.assets.open("content/core.pack").use { PackImporter(db).parseGz(it) }
        for (lang in listOf("hi", "bn", "mr", "ta", "te", "gu")) {
            val t = pack.l10n.getValue(lang)
            val bad = pack.recipes.filter { t.recipes[it.id]?.steps?.size != it.steps.size }.map { it.id }
            assertTrue("$lang steps missing or miscounted for ${bad.take(5)} (${bad.size})", bad.isEmpty())
        }
    }
}
