package com.recipeatlas.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.robolectric.RobolectricTestRunner
import com.recipeatlas.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Reality check without an emulator: boots the real app (bundled content import, Room, DataStore),
 * walks through first run and every tab, and writes screenshots to app/build/screens/ for a human to look at.
 * Fails if any screen crashes or the expected text never appears.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenTourTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val out = File("build/screens").apply { mkdirs() }

    private fun shot(name: String) {
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun waitFor(text: String) {
        try {
            rule.waitUntilAtLeastOneExists(hasText(text, substring = true), timeoutMillis = 60_000)
        } catch (e: Throwable) {
            shot("FAILED-waiting-for-${text.filter(Char::isLetterOrDigit)}")
            throw e
        }
    }

    private fun exists(text: String) = rule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    private fun tap(text: String) {
        waitFor(text)
        rule.onAllNodes(hasText(text)).onFirst().performClick()
    }

    @Test
    fun tour() {
        // DataStore is a process singleton, so another tour in this JVM may already have finished onboarding.
        rule.waitUntil(60_000) { exists("Welcome to Recipe Atlas") || exists("Explore") }
        if (exists("Welcome to Recipe Atlas")) {
            shot("01-onboarding")
            tap("Vegetarian")
            rule.onNode(hasText("Let's cook")).performScrollTo().performClick() // below the fold on a phone
        }

        waitFor("Explore")
        shot("02-explore")
        tap("Pantry"); shot("03-pantry")
        tap("Planner"); shot("04-planner")
        tap("Passport"); waitFor("Atlas Passport"); shot("05-passport")
        rule.onNode(hasText("Badges", substring = true)).performScrollTo(); shot("05b-badges")
        tap("Me"); waitFor("My kitchen"); shot("06-me")
        tap("Settings"); waitFor("Language"); shot("07-settings")
    }
}

private fun androidx.compose.ui.test.SemanticsNodeInteractionCollection.onFirst() = this[0]
