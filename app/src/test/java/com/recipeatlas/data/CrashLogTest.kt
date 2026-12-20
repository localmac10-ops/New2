package com.recipeatlas.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CrashLogTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun nothingRecordedMeansNothingToShow() {
        assertNull(CrashLog(tmp.root, "App: test").read())
    }

    @Test fun recordedCrashIsReadableAndClearable() {
        val log = CrashLog(tmp.root, "App: test")
        log.record("main", IllegalStateException("boom"), now = 42)
        val text = log.read()!!
        assertTrue(text.startsWith("App: test"))
        assertTrue("IllegalStateException: boom" in text)
        assertTrue("Thread: main" in text)
        log.clear()
        assertNull(log.read())
    }

    @Test fun newestCrashReplacesTheOldOneAndSizeIsCapped() {
        val log = CrashLog(tmp.root, "H")
        log.record("a", RuntimeException("first"))
        log.record("b", RuntimeException("x".repeat(50_000)))
        val text = log.read()!!
        assertEquals(20_000, text.length)
        assertTrue("first" !in text)
    }
}
