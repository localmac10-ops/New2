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
import com.recipeatlas.MainActivity
import com.recipeatlas.R
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Layout stress: the same tab tour as ScreenTourTest, but with the largest system font (2.0x) and on a tablet-size window.
 * Fails if a screen crashes or a tab never shows; screenshots go to app/build/screens/<prefix>-* for a human to look at.
 */
@OptIn(ExperimentalTestApi::class)
abstract class LayoutTourBase(private val prefix: String, private val fontScale: Float) {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Before fun scale() {
        if (fontScale != 1f) {
            RuntimeEnvironment.setFontScale(fontScale)
            rule.activityRule.scenario.recreate()
        }
    }

    private fun str(id: Int) = rule.activity.getString(id)

    private fun shot(name: String) {
        rule.waitForIdle()
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(File("build/screens").apply { mkdirs() }, "$prefix-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun exists(text: String) = rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun tap(text: String) {
        rule.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 60_000)
        val n = rule.onAllNodes(hasText(text))[0]
        runCatching { n.performScrollTo() } // off-screen at 2x text is fine as long as the page scrolls
        n.performClick()
    }

    @Test fun tour() {
        val title = str(R.string.onboard_title)
        val explore = str(R.string.nav_explore)
        rule.waitUntil(60_000) { exists(title) || exists(explore) }
        if (exists(title)) {
            shot("01-onboarding")
            tap(str(R.string.onboard_start))
        }
        rule.waitUntilAtLeastOneExists(hasText(explore), timeoutMillis = 60_000)
        shot("02-explore")
        tap(str(R.string.nav_pantry)); shot("03-pantry")
        tap(str(R.string.nav_planner)); shot("04-planner")
        tap(str(R.string.nav_passport)); rule.waitUntilAtLeastOneExists(hasText(str(R.string.passport_title)), timeoutMillis = 60_000); shot("05-passport")
        tap(str(R.string.nav_me)); shot("06-me")
        tap(str(R.string.settings)); shot("07-settings")
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class BigTextTourTest : LayoutTourBase("bigtext", 2.0f)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w1280dp-h800dp-mdpi")
class TabletTourTest : LayoutTourBase("tablet", 1.0f)
