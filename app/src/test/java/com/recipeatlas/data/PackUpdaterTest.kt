package com.recipeatlas.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.recipeatlas.data.content.ImageStore
import com.recipeatlas.data.content.Manifest
import com.recipeatlas.data.content.ManifestPack
import com.recipeatlas.data.content.Pack
import com.recipeatlas.data.content.PackImporter
import com.recipeatlas.data.content.PackJson
import com.recipeatlas.data.db.AppDatabase
import com.recipeatlas.data.prefs.SettingsRepository
import com.recipeatlas.data.update.PackUpdater
import com.recipeatlas.data.update.UpdateResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.zip.GZIPOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PackUpdaterTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
    private val importer = PackImporter(db)
    private val content = ContentRepository(ctx, db, importer, CoroutineScope(SupervisorJob() + Dispatchers.Default))
    private val base = "https://packs.example/"

    @After fun close() = db.close()

    private fun gz(p: Pack): ByteArray = ByteArrayOutputStream().also { o ->
        GZIPOutputStream(o).use { it.write(PackJson.encodeToString(Pack.serializer(), p).toByteArray()) }
    }.toByteArray()

    private fun updater(files: Map<String, ByteArray>, appVersion: Int = 1) =
        PackUpdater(db, importer, content, SettingsRepository(ctx), ctx.filesDir, base, appVersion) { url, limit ->
            val b = files[url.removePrefix(base)] ?: throw java.io.IOException("404 $url")
            if (b.size > limit) throw java.io.IOException("too large")
            b
        }

    private fun setup(): Pack = runBlocking {
        val pack = ctx.assets.open("content/core.pack").use { importer.parseGz(it) }
        importer.import(pack, null)
        pack
    }

    private fun manifest(vararg packs: ManifestPack) = PackJson.encodeToString(Manifest.serializer(), Manifest(1, packs.toList())).toByteArray()

    @Test
    fun installsNewerPack() = runBlocking {
        val old = setup()
        val next = old.copy(version = old.version + 1, notes = "new cuisines")
        val bytes = gz(next)
        val mp = ManifestPack("core", next.version, "core-v2.pack", PackUpdater.sha256(bytes), bytes.size.toLong())
        val r = updater(mapOf("manifest.json" to manifest(mp), "core-v2.pack" to bytes)).check()
        assertTrue(r is UpdateResult.Installed)
        assertEquals(next.version, db.content().pack("core")?.version)
        assertEquals(UpdateResult.UpToDate, updater(mapOf("manifest.json" to manifest(mp), "core-v2.pack" to bytes)).check())
    }

    @Test
    fun rejectsTamperedPackAndKeepsOldContent() = runBlocking {
        val old = setup()
        val bytes = gz(old.copy(version = old.version + 1))
        val mp = ManifestPack("core", old.version + 1, "core-v2.pack", "0".repeat(64), bytes.size.toLong())
        val r = updater(mapOf("manifest.json" to manifest(mp), "core-v2.pack" to bytes)).check()
        assertTrue(r is UpdateResult.Failed)
        assertEquals(old.version, db.content().pack("core")?.version)
    }

    @Test
    fun rejectsPathTricksAndPacksForNewerApps() = runBlocking {
        val old = setup()
        val bytes = gz(old.copy(version = old.version + 1))
        val sneaky = ManifestPack("core", old.version + 1, "../evil.pack", PackUpdater.sha256(bytes), bytes.size.toLong())
        assertTrue(updater(mapOf("manifest.json" to manifest(sneaky), "../evil.pack" to bytes)).check() is UpdateResult.Failed)
        val future = ManifestPack("core", old.version + 1, "core-v2.pack", PackUpdater.sha256(bytes), bytes.size.toLong(), minApp = 99)
        assertEquals(UpdateResult.UpToDate, updater(mapOf("manifest.json" to manifest(future), "core-v2.pack" to bytes)).check())
        assertEquals(old.version, db.content().pack("core")?.version)
    }

    private fun zip(vararg entries: Pair<String, ByteArray>): ByteArray = ByteArrayOutputStream().also { o ->
        ZipOutputStream(o).use { z -> entries.forEach { (n, b) -> z.putNextEntry(ZipEntry(n)); z.write(b); z.closeEntry() } }
    }.toByteArray()

    @Test
    fun installsImagePackSafely() = runBlocking {
        setup()
        val pic = byteArrayOf(1, 2, 3)
        val bytes = zip(
            "images/butter-chicken.webp" to pic,
            "../evil.webp" to pic,
            "images/../../evil2.webp" to pic,
            "images/run.exe" to pic,
            "images/Bad Name.webp" to pic,
        )
        val mp = ManifestPack("images-1", 1, "images-1-v1.zip", PackUpdater.sha256(bytes), bytes.size.toLong(), kind = ManifestPack.KIND_IMAGES)
        val files = mapOf("manifest.json" to manifest(mp), "images-1-v1.zip" to bytes)
        assertTrue(updater(files).check() is UpdateResult.Installed)
        assertEquals(3L, ImageStore.find(ctx.filesDir, "butter-chicken")?.length())
        assertEquals(listOf("butter-chicken.webp"), ImageStore.dir(ctx.filesDir).list()!!.sorted())
        assertFalse(java.io.File(ctx.filesDir.parentFile, "evil.webp").exists())
        assertNull(ImageStore.find(ctx.filesDir, "run"))
        assertEquals(1, db.content().pack("images-1")?.version)
        assertEquals(UpdateResult.UpToDate, updater(files).check())
    }

    @Test
    fun skipsUnknownKindsAndImagePacksNamedLikeContent() = runBlocking {
        val old = setup()
        val bytes = zip("images/x.webp" to byteArrayOf(1))
        val future = ManifestPack("video-1", 1, "v.zip", PackUpdater.sha256(bytes), bytes.size.toLong(), kind = "video")
        assertEquals(UpdateResult.UpToDate, updater(mapOf("manifest.json" to manifest(future), "v.zip" to bytes)).check())
        val hijack = ManifestPack("core", old.version + 1, "c.zip", PackUpdater.sha256(bytes), bytes.size.toLong(), kind = ManifestPack.KIND_IMAGES)
        assertTrue(updater(mapOf("manifest.json" to manifest(hijack), "c.zip" to bytes)).check() is UpdateResult.Failed)
        assertEquals(old.version, db.content().pack("core")?.version)
    }

    @Test(expected = IllegalArgumentException::class)
    fun httpIsRefused() {
        PackUpdater.httpsGet("http://packs.example/manifest.json", 10)
    }
}
