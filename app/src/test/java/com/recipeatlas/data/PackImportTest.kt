package com.recipeatlas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.db.AppDatabase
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
    private val db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()

    @After fun close() = db.close()

    @Test
    fun bundledPackImports() = runBlocking {
        val importer = PackImporter(db)
        val pack = ctx.assets.open("content/core.pack").use { importer.parseGz(it) }
        val version = ctx.assets.open("content/core.version").bufferedReader().use { it.readText().trim().toInt() }
        assertEquals(version, pack.version)

        importer.import(pack, packDir = null)
        importer.import(pack, packDir = null)

        val dao = db.content()
        assertEquals(pack.version, dao.pack(PackImporter.CORE_PACK)?.version)
        assertEquals(pack.recipes.size, dao.recipesOnce(pack.recipes.map { it.id }).size)
        assertTrue(pack.ingredients.isNotEmpty())
    }
}
