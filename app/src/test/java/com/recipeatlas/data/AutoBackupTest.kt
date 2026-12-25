package com.recipeatlas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.db.FavoriteEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The automatic copy of the user's data survives a reinstall, and never overwrites data that is already there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AutoBackupTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    private val dir = File(ctx.cacheDir, "autobackup-test").apply { deleteRecursively(); mkdirs() }
    private val auto = AutoBackup(Backup(db, PackImporter(db)), dir)

    @After fun close() { db.close(); dir.deleteRecursively() }

    private suspend fun content() {
        val importer = PackImporter(db)
        importer.import(ctx.assets.open("content/core.pack").use { importer.parseGz(it) }, packDir = null)
    }

    @Test
    fun savedDataComesBackOnAFreshInstall() = runBlocking {
        content()
        db.user().addFavorite(FavoriteEntity("butter-chicken", 1L))
        assertTrue(auto.save(force = true))
        db.user().removeFavorite("butter-chicken")          // simulate a new phone: no user data
        assertEquals(1, auto.restoreIfFresh())
        assertEquals(listOf("butter-chicken"), db.user().allFavorites().map { it.recipeId })
    }

    @Test
    fun existingDataIsNeverOverwritten() = runBlocking {
        content()
        db.user().addFavorite(FavoriteEntity("butter-chicken", 1L))
        auto.save(force = true)
        db.user().addFavorite(FavoriteEntity("dal-makhani", 2L))
        assertEquals(0, auto.restoreIfFresh())
        assertEquals(2, db.user().allFavorites().size)
    }

    @Test
    fun saveIsThrottledAndNoFileMeansNothingToRestore() = runBlocking {
        content()
        assertEquals(0, auto.restoreIfFresh())
        assertTrue(auto.save())
        assertFalse(auto.save())                            // within a minute
        assertTrue(auto.save(force = true))
    }
}
