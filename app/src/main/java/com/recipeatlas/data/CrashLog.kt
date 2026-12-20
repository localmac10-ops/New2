package com.recipeatlas.data

import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Local-only crash log. The last uncaught exception is written to `files/crash/last.txt`; nothing is sent anywhere.
 * The user can read it in About and share it by hand.
 */
class CrashLog(dir: File, private val header: String) {
    private val file = File(dir, "crash/last.txt")

    /** Chains in front of the existing default handler so the system crash dialog still appears. */
    fun install() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { record(t.name, e) }
            previous?.uncaughtException(t, e)
        }
    }

    fun record(thread: String, e: Throwable, now: Long = System.currentTimeMillis()) {
        val trace = StringWriter().also { e.printStackTrace(PrintWriter(it)) }.toString()
        file.parentFile?.mkdirs()
        file.writeText(("$header\nTime: $now\nThread: $thread\n\n$trace").take(MAX_CHARS))
    }

    fun read(): String? = file.takeIf { it.isFile }?.readText()?.ifBlank { null }

    fun clear() { file.delete() }

    private companion object { const val MAX_CHARS = 20_000 }
}
