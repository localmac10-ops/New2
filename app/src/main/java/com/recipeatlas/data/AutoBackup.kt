package com.recipeatlas.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Keeps a small copy of the user's own data (favourites, history, plans, lists, own recipes) in
 * `files/backup/auto.json`. Android's cloud backup carries that file to a new phone, while the big content
 * database stays out of the backup (it would exceed the 25 MB limit and is rebuilt from the app anyway).
 */
class AutoBackup(private val backup: Backup, filesDir: File) {
    private val dir = File(filesDir, "backup")
    private val file = File(dir, "auto.json")
    private var lastSaved = 0L

    /**
     * On a fresh install with no data of its own, brings back the saved copy if there is one.
     * Never touches existing data. Returns how many items came back.
     */
    suspend fun restoreIfFresh(): Int = withContext(Dispatchers.IO) {
        if (!file.isFile || backup.snapshot().size > 0) return@withContext 0
        runCatching { backup.restore(backup.read(file.inputStream())) }.getOrDefault(0)
    }

    /** Writes the current data (at most once a minute, unless [force]). Atomic: a crash never leaves half a file. */
    suspend fun save(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSaved < MIN_GAP_MS) return@withContext false
        runCatching {
            dir.mkdirs()
            val tmp = File(dir, "auto.json.tmp")
            tmp.outputStream().use { backup.write(backup.snapshot(), it) }
            check(tmp.renameTo(file) || (file.delete() && tmp.renameTo(file))) { "rename failed" }
            lastSaved = now
        }.isSuccess
    }

    companion object { const val MIN_GAP_MS = 60_000L }
}
