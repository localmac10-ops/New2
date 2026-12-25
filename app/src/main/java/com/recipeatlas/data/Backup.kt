package com.recipeatlas.data

import androidx.room.withTransaction
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.db.CookLogEntity
import com.recipeatlas.data.db.FavoriteEntity
import com.recipeatlas.data.db.GroceryItemEntity
import com.recipeatlas.data.db.GroceryListEntity
import com.recipeatlas.data.db.PantryItemEntity
import com.recipeatlas.data.db.PlanEntryEntity
import com.recipeatlas.data.db.QuizStatEntity
import com.recipeatlas.data.db.RecipeEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

@Serializable
data class BackupDoc(
    val format: String = FORMAT,
    val version: Int = 1,
    val createdAt: Long,
    val favorites: List<FavoriteEntity> = emptyList(),
    val cooks: List<CookLogEntity> = emptyList(),
    val plan: List<PlanEntryEntity> = emptyList(),
    val lists: List<GroceryListEntity> = emptyList(),
    val items: List<GroceryItemEntity> = emptyList(),
    val pantry: List<PantryItemEntity> = emptyList(),
    val quiz: QuizStatEntity? = null,
    val userRecipes: List<RecipeEntity> = emptyList(),
) {
    val size get() = favorites.size + cooks.size + plan.size + items.size + pantry.size + userRecipes.size

    companion object { const val FORMAT = "recipe-atlas-backup" }
}

/** Export/import of everything the user created. Content packs are not included: they come back on their own. */
class Backup(private val db: AppDatabase, private val importer: PackImporter) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false; encodeDefaults = true }

    /** Everything the user created, as it is right now. */
    suspend fun snapshot(): BackupDoc = withContext(Dispatchers.IO) {
        val u = db.user()
        BackupDoc(
            createdAt = System.currentTimeMillis(),
            favorites = u.allFavorites(), cooks = u.allCooks(), plan = u.allPlan(),
            lists = u.allLists(), items = u.allItems(), pantry = u.allPantry(),
            quiz = u.quizOnce(), userRecipes = u.userRecipes(),
        )
    }

    suspend fun export(out: OutputStream) = write(snapshot(), out)

    suspend fun write(doc: BackupDoc, out: OutputStream) = withContext(Dispatchers.IO) {
        out.bufferedWriter().use { it.write(json.encodeToString(BackupDoc.serializer(), doc)) }
    }

    /** Parses and validates; throws on anything that is not a backup. */
    fun read(input: InputStream): BackupDoc {
        val bytes = input.use { it.readNBytesCompat(MAX_BYTES + 1) }
        require(bytes.size <= MAX_BYTES) { "backup too large" }
        val doc = json.decodeFromString(BackupDoc.serializer(), bytes.decodeToString())
        require(doc.format == BackupDoc.FORMAT) { "not a backup" }
        require(doc.version <= 1) { "backup from a newer app version" }
        return doc
    }

    /** Replaces all user data with [doc]. One transaction: either everything is restored or nothing changes. */
    suspend fun restore(doc: BackupDoc): Int = withContext(Dispatchers.IO) {
        val listIds = doc.lists.map { it.id }.toSet()
        db.withTransaction {
            val u = db.user()
            u.wipeFavorites(); u.wipeCooks(); u.wipePlan(); u.wipeItems(); u.wipeLists(); u.clearPantry(); u.wipeUserRecipes()
            u.upsertFavorites(doc.favorites)
            u.upsertCooks(doc.cooks)
            u.upsertPlan(doc.plan)
            u.upsertLists(doc.lists)
            u.upsertItems(doc.items.filter { it.listId in listIds })
            u.addPantry(doc.pantry)
            doc.quiz?.let { u.saveQuiz(it.copy(id = 1)) }
            // User recipes may only ever live in the user pack and never point at files.
            db.content().insertRecipes(doc.userRecipes.filter { it.id.startsWith("u-") }.map { it.copy(packId = PackImporter.USER_PACK, imagePath = null) })
            importer.recomputeAnalysis()
        }
        doc.size
    }

    private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (out.size() < limit) {
            val n = read(buf, 0, minOf(buf.size, limit - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    companion object { const val MAX_BYTES = 50 * 1024 * 1024 }
}
