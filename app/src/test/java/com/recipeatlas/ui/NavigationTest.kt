package com.recipeatlas.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import com.recipeatlas.MainActivity
import com.recipeatlas.R
import com.recipeatlas.container
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Walks search -> recipe -> cook and back frame by frame: no wrong text on the way, and nothing lost on return. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class NavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun str(id: Int) = rule.activity.getString(id)
    private fun exists(text: String) = rule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(text: String) = try {
        rule.waitUntilAtLeastOneExists(hasText(text), timeoutMillis = 30_000)
    } catch (e: Throwable) {
        shot("FAILED"); println("CAT " + rule.activity.container.content.catalog.value?.recipes?.size); throw e
    }

    private fun shot(name: String) {
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(File("build/screens").apply { mkdirs() }, "nav-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Lets background work and motion finish; pictures are drawn on another thread that waitForIdle does not see. */
    private fun settle() {
        repeat(10) { Thread.sleep(50); rule.waitForIdle() }
    }

    @Test
    fun searchToRecipeToCookAndBack() {
        val start = str(R.string.onboard_start)
        rule.waitUntil(60_000) { exists(start) || exists(str(R.string.nav_explore)) }
        if (exists(start)) rule.onNode(hasText(start)).performScrollTo().performClick()

        waitFor(str(R.string.dish_of_day))
        settle(); shot("01-explore")

        // Search, then scroll down the list.
        rule.onNode(hasText(str(R.string.search_hint))).performClick()
        rule.onNode(hasSetTextAction()).performTextInput("paneer")
        val content = rule.activity.container.content
        val target = "Palak Paneer"
        waitFor(target)
        settle()
        val list = rule.onAllNodes(hasScrollAction())
        list[list.fetchSemanticsNodes().lastIndex].performScrollToNode(hasText(target))
        settle(); shot("02-search")

        // Open it one frame at a time: the "missing" message must never show.
        val missing = str(R.string.recipe_missing)
        rule.mainClock.autoAdvance = false
        rule.onAllNodes(hasText(target))[0].performClick()
        repeat(40) { i ->
            rule.mainClock.advanceTimeByFrame()
            assertFalse("frame $i shows '$missing'", exists(missing))
            if (i == 9) shot("03-transition")
            Thread.sleep(5)
        }
        rule.mainClock.autoAdvance = true
        waitFor(str(R.string.ingredients))
        settle(); shot("04-recipe")
        assertTrue(content.recentRecipe(content.catalog.value!!.recipes.first { it.title == target }.id) != null)

        val cook = str(R.string.start_cooking)
        rule.onAllNodes(hasScrollAction())[0].performScrollToNode(hasText(cook))
        rule.onNode(hasText(cook)).performClick()
        waitFor(str(R.string.next))
        settle(); shot("05-cook")

        // Two quick taps on close must leave Cook mode only, not the recipe below it too.
        val close = rule.onNode(hasContentDescription(str(R.string.close)))
        rule.mainClock.autoAdvance = false
        close.performClick()
        rule.mainClock.advanceTimeByFrame()
        runCatching { close.performClick() }
        rule.mainClock.autoAdvance = true
        settle()
        assertTrue("recipe is back at the button we left", exists(cook))
        shot("06-back-on-recipe")
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        settle()
        assertTrue("search kept its results", exists(target))
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitFor(str(R.string.dish_of_day))
        settle(); shot("07-back-on-explore")
    }
}
