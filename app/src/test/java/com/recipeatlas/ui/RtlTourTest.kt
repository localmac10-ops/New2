package com.recipeatlas.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.recipeatlas.MainActivity
import com.recipeatlas.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Arabic (RTL) smoke tour: first run, Explore and Passport render in the translated UI. Screens go to app/build/screens/rtl-*. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-w411dp-h891dp-xxhdpi")
class RtlTourTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun str(id: Int) = rule.activity.getString(id)

    private fun shot(name: String) {
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(File("build/screens").apply { mkdirs() }, "rtl-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun exists(text: String) = rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun tap(text: String) {
        rule.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 60_000)
        rule.onAllNodes(hasText(text))[0].performClick()
    }

    @Test
    fun tour() {
        // DataStore is a process singleton, so another tour in this JVM may already have finished onboarding.
        val title = str(R.string.onboard_title)
        val explore = str(R.string.nav_explore)
        rule.waitUntil(60_000) { exists(title) || exists(explore) }
        if (exists(title)) {
            shot("01-onboarding")
            tap(str(R.string.onboard_start))
        }
        rule.waitUntilAtLeastOneExists(hasText(str(R.string.nav_explore)), timeoutMillis = 60_000)
        shot("02-explore")
        tap(str(R.string.nav_passport))
        rule.waitUntilAtLeastOneExists(hasText(str(R.string.passport_title)), timeoutMillis = 60_000)
        shot("03-passport")
    }
}
