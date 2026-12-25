package com.recipeatlas.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.recipeatlas.ui.art.DishArt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders every vessel and the course-specific plates into build/screens/art-gallery.png for review. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class ArtGalleryTest {
    @get:Rule val rule = createComposeRule()

    private val cells = listOf(
        Triple("plate", "main", listOf("#C8553D", "#2A9D8F", "#F4E1C1")),
        Triple("plate", "bread", listOf("#D9A066", "#6A994E", "#F5E6C8")),
        Triple("plate", "snack", listOf("#E0A030", "#6A994E", "#F1FAEE")),
        Triple("plate", "dessert", listOf("#F2D7A6", "#B5553A", "#FFFFFF")),
        Triple("bowl", "soup", emptyList()),
        Triple("pot", "main", emptyList()),
        Triple("pan", "breakfast", emptyList()),
        Triple("tray", "dessert", emptyList()),
        Triple("board", "snack", emptyList()),
        Triple("skewer", "main", emptyList()),
        Triple("leaf", "main", emptyList()),
        Triple("basket", "bread", emptyList()),
        Triple("jar", "condiment", emptyList()),
        Triple("glass", "drink", emptyList()),
        Triple("cup", "drink", emptyList()),
        Triple("bowl", "salad", emptyList()),
    )

    @Test
    fun gallery() {
        rule.setContent {
            Column {
                cells.chunked(4).forEachIndexed { row, chunk ->
                    Row {
                        chunk.forEachIndexed { col, (vessel, course, colors) ->
                            DishArt("art-$row-$col", vessel, colors, course, Modifier.size(100.dp))
                        }
                    }
                }
            }
        }
        val out = File("build/screens").apply { mkdirs() }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        File(out, "art-gallery.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
