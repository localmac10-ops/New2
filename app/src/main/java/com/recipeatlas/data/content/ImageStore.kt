package com.recipeatlas.data.content

import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipInputStream

/**
 * Dish pictures from image packs: `filesDir/images/<recipeId>.<webp|jpg|png>`.
 * Pictures are keyed by recipe id, so they survive content re-imports. No picture = drawn dish art.
 */
object ImageStore {
    const val DIR = "images"
    private val EXTS = listOf("webp", "jpg", "png")

    /** Only `<id>.<ext>`, optionally under an `images/` folder. Anything else in the zip is ignored. */
    private val ENTRY = Regex("^(?:images/)?([a-z0-9][a-z0-9-]{0,100})\\.(webp|jpg|png)$")
    const val MAX_ENTRY = 3L * 1024 * 1024
    const val MAX_ENTRIES = 5000

    fun dir(filesDir: File) = File(filesDir, DIR)

    /** The picture for [id], or null. Does disk I/O: call off the main thread. */
    fun find(filesDir: File, id: String): File? =
        EXTS.asSequence().map { File(dir(filesDir), "$id.$it") }.firstOrNull { it.isFile }

    /**
     * Unpacks a verified image pack zip. Writes each picture to a temp file, then renames it into place,
     * so a crash never leaves a half-written picture. Returns how many pictures were installed.
     */
    fun install(filesDir: File, zip: ByteArray): Int {
        val out = dir(filesDir).apply { mkdirs() }
        var count = 0
        ZipInputStream(ByteArrayInputStream(zip)).use { zin ->
            var seen = 0
            while (true) {
                val e = zin.nextEntry ?: break
                if (++seen > MAX_ENTRIES) throw IOException("too many entries")
                val m = ENTRY.matchEntire(e.name)
                if (e.isDirectory || m == null) continue
                val (id, ext) = m.destructured
                val tmp = File(out, ".$id.$ext.tmp")
                var size = 0L
                tmp.outputStream().use { o ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = zin.read(buf)
                        if (n < 0) break
                        size += n
                        if (size > MAX_ENTRY) {
                            o.close(); tmp.delete()
                            throw IOException("picture too large: ${e.name}")
                        }
                        o.write(buf, 0, n)
                    }
                }
                if (size == 0L) { tmp.delete(); continue }
                // One picture per recipe: a new format replaces the old one.
                EXTS.filter { it != ext }.forEach { File(out, "$id.$it").delete() }
                if (!tmp.renameTo(File(out, "$id.$ext"))) { tmp.delete(); throw IOException("could not save $id") }
                count++
            }
        }
        return count
    }
}
