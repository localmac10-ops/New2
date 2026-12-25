package com.recipeatlas.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.recipeatlas.data.db.AppDatabase
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Every schema change must keep user data. Builds each old database exactly as Room exported it
 * (app/schemas), writes user data, then opens it with the current AppDatabase so the real migrations run.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()

    private fun createFromSchema(version: Int, name: String): File {
        val schema = Json.parseToJsonElement(File("schemas/${AppDatabase::class.java.name}/$version.json").readText())
            .jsonObject.getValue("database").jsonObject
        val file = ctx.getDatabasePath(name).apply { parentFile?.mkdirs(); delete() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            for (e in schema.getValue("entities").jsonArray) {
                val o = e.jsonObject
                val table = o.getValue("tableName").jsonPrimitive.content
                db.execSQL(o.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                o["indices"]?.jsonArray?.forEach { i ->
                    db.execSQL(i.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.version = schema.getValue("version").jsonPrimitive.int
            db.execSQL("INSERT INTO favorite (recipeId, createdAt) VALUES ('butter-chicken', 42)")
        }
        return file
    }

    @Test
    fun everyOldVersionMigratesAndKeepsFavorites() = runBlocking {
        val current = 2
        for (v in 1 until current) {
            val name = "migrate-from-$v.db"
            createFromSchema(v, name)
            val db = Room.databaseBuilder(ctx, AppDatabase::class.java, name).allowMainThreadQueries().build()
            try {
                assertEquals(listOf("butter-chicken"), db.user().allFavorites().map { it.recipeId })
                assertEquals(current, db.openHelper.readableDatabase.version)
            } finally {
                db.close()
            }
        }
    }
}
