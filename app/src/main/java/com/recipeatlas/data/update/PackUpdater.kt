package com.recipeatlas.data.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.recipeatlas.BuildConfig
import com.recipeatlas.container
import com.recipeatlas.data.ContentRepository
import com.recipeatlas.data.content.ImageStore
import com.recipeatlas.data.content.Manifest
import com.recipeatlas.data.content.ManifestPack
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.content.PackJson
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.db.PackEntity
import com.recipeatlas.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed interface UpdateResult {
    data class Installed(val packs: List<Pair<String, Int>>) : UpdateResult
    data object UpToDate : UpdateResult
    data class Failed(val error: Throwable) : UpdateResult
}

/**
 * Downloads newer content packs listed in `<base>/manifest.json`.
 * Safety: HTTPS only, file names without paths, size caps, SHA-256 check, schema check, one DB transaction per pack.
 * Sends nothing but the GET request itself (no ids, no analytics).
 */
class PackUpdater(
    private val db: AppDatabase,
    private val importer: PackImporter,
    private val content: ContentRepository,
    private val settings: SettingsRepository,
    private val filesDir: File,
    private val baseUrl: String = BuildConfig.PACK_BASE_URL,
    private val appVersion: Int = BuildConfig.VERSION_CODE,
    private val fetch: (String, Int) -> ByteArray = ::httpsGet,
) {
    suspend fun check(): UpdateResult = withContext(Dispatchers.IO) {
        val result = runCatching {
            val manifest = PackJson.decodeFromString(Manifest.serializer(), fetch(baseUrl + "manifest.json", MAX_MANIFEST).decodeToString())
            require(manifest.schema == PackImporter.SUPPORTED_SCHEMA) { "manifest schema ${manifest.schema}" }
            val installed = db.content().packsOnce().associate { it.id to it.version }
            // A pack kind this app does not know (from a newer app) is skipped, not an error.
            val wanted = manifest.packs.filter {
                it.minApp <= appVersion && it.version > (installed[it.id] ?: 0) && it.id != PackImporter.USER_PACK && it.kind in KNOWN_KINDS
            }
            val done = mutableListOf<Pair<String, Int>>()
            for (mp in wanted) {
                require(SAFE_FILE.matches(mp.file)) { "bad file name ${mp.file}" }
                require(mp.size in 1..MAX_PACK) { "bad size ${mp.size}" }
                val bytes = fetch(baseUrl + mp.file, mp.size.toInt())
                require(bytes.size.toLong() == mp.size) { "size mismatch for ${mp.id}" }
                require(sha256(bytes).equals(mp.sha256, ignoreCase = true)) { "checksum mismatch for ${mp.id}" }
                if (mp.kind == ManifestPack.KIND_IMAGES) {
                    // Pictures only: unpack, then record the version so it is not fetched again.
                    require(mp.id.startsWith("images")) { "image pack id ${mp.id}" }
                    val n = ImageStore.install(filesDir, bytes)
                    db.content().upsertPack(PackEntity(mp.id, mp.version, mp.title, mp.notes, System.currentTimeMillis(), ImageStore.dir(filesDir).absolutePath))
                    if (n > 0) done += (mp.title.ifBlank { mp.id }) to mp.version
                    continue
                }
                val pack = importer.parseGz(ByteArrayInputStream(bytes))
                require(pack.packId == mp.id && pack.version == mp.version) { "manifest/pack mismatch for ${mp.id}" }
                content.withImportLock { importer.import(pack, packDir = null) }
                done += (pack.title.ifBlank { pack.packId }) to pack.version
            }
            if (done.isNotEmpty()) content.refreshSearchIndex()
            if (done.isEmpty()) UpdateResult.UpToDate else UpdateResult.Installed(done)
        }.getOrElse { UpdateResult.Failed(it) }
        settings.setLastUpdateCheck(System.currentTimeMillis())
        result
    }

    companion object {
        const val MAX_MANIFEST = 256 * 1024
        private val KNOWN_KINDS = setOf(ManifestPack.KIND_CONTENT, ManifestPack.KIND_IMAGES)
        const val MAX_PACK = 64L * 1024 * 1024
        private val SAFE_FILE = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,120}$")

        fun sha256(b: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

        /** GET over HTTPS with a hard byte limit. */
        fun httpsGet(url: String, limit: Int): ByteArray {
            val u = URL(url)
            require(u.protocol == "https") { "https only" }
            val conn = u.openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.instanceFollowRedirects = true // HttpURLConnection never follows https -> http
                conn.setRequestProperty("User-Agent", "RecipeAtlas")
                if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
                conn.inputStream.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        if (out.size() > limit) throw IOException("response too large")
                    }
                    return out.toByteArray()
                }
            } finally {
                conn.disconnect()
            }
        }
    }
}

class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = when (applicationContext.container.updater.check()) {
        is UpdateResult.Failed -> if (runAttemptCount < 3) Result.retry() else Result.failure()
        else -> Result.success()
    }
}

object UpdateScheduler {
    private const val WORK = "pack-updates"

    fun apply(context: Context, enabled: Boolean, wifiOnly: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val req = PeriodicWorkRequestBuilder<UpdateWorker>(7, TimeUnit.DAYS).setConstraints(constraints).build()
        wm.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}
