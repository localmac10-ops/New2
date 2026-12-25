package com.recipeatlas.ui

import com.recipeatlas.ui.screens.inWindow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WindowTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val diwali = "2026-10-18..2026-11-13;2027-10-08..2027-11-03"

    @Test fun yearlyWindowWrapsYearEnd() {
        assertTrue(inWindow("12-01", "01-06", d("2027-01-03")))
        assertFalse(inWindow("12-01", "01-06", d("2027-01-07")))
    }

    @Test fun datedWindowsWinInListedYears() {
        // 2027: dated window, not the MM-DD fallback (10-01..11-20).
        assertTrue(inWindow("10-01", "11-20", d("2027-10-10"), diwali))
        assertFalse(inWindow("10-01", "11-20", d("2027-11-10"), diwali))
        assertTrue(inWindow("10-01", "11-20", d("2026-11-13"), diwali))
    }

    @Test fun fallsBackToYearlyWindowAfterListedYears() {
        assertTrue(inWindow("10-01", "11-20", d("2031-11-10"), diwali))
        assertFalse(inWindow("10-01", "11-20", d("2031-12-10"), diwali))
    }

    @Test fun badDatesAreIgnored() {
        assertTrue(inWindow("10-01", "11-20", d("2027-11-10"), "garbage;2027-13-01..x"))
    }
}
