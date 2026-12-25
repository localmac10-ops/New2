package com.recipeatlas.ui.passport

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Map units: 5 per degree, x from lon -180, y from lat 84 (matches tools/content/geo.py). */
private const val UNITS_PER_DEGREE = 5f
private const val TOP_LAT = 84f

@Serializable
private data class WorldJson(val w: Int, val h: Int, val countries: List<CountryShape>)

@Serializable
private data class CountryShape(val c: String, val p: List<List<Int>>)

class World(val width: Int, val height: Int, val rings: Map<String, List<FloatArray>>) {
    /** Country outlines ready to draw; built once per process, first touched while loading (off the main thread). */
    val paths: Map<String, Path> = rings.mapValues { (_, rs) ->
        Path().apply { rs.forEach { r -> moveTo(r[0], r[1]); var i = 2; while (i < r.size) { lineTo(r[i], r[i + 1]); i += 2 }; close() } }
    }

    /** Country under map point ([x], [y]) using even-odd point-in-polygon on outer rings. */
    fun hit(x: Float, y: Float): String? = rings.entries.firstOrNull { (_, rs) -> rs.any { inside(it, x, y) } }?.key

    private fun inside(r: FloatArray, x: Float, y: Float): Boolean {
        var c = false
        var j = r.size - 2
        var i = 0
        while (i < r.size) {
            val xi = r[i]; val yi = r[i + 1]; val xj = r[j]; val yj = r[j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
            j = i
            i += 2
        }
        return c
    }

    companion object {
        @Volatile var cached: World? = null
            private set

        suspend fun load(ctx: Context): World = cached ?: withContext(Dispatchers.IO) {
            val json = ctx.assets.open("geo/world.json").bufferedReader().use { it.readText() }
            val doc = Json.decodeFromString<WorldJson>(json)
            World(doc.w, doc.h, doc.countries.associate { s -> s.c to s.p.map { ring -> FloatArray(ring.size) { ring[it].toFloat() } } })
                .also { cached = it }
        }

        fun project(lat: Double, lon: Double) = Offset(((lon + 180) * UNITS_PER_DEGREE).toFloat(), ((TOP_LAT - lat) * UNITS_PER_DEGREE).toFloat())
    }
}

/**
 * Pinch and drag for the map. Unlike detectTransformGestures it leaves a one-finger drag alone while the map
 * is not zoomed in ([canPan] is false), so the page underneath can still be scrolled from on top of the map.
 */
private suspend fun PointerInputScope.detectMapGestures(canPan: () -> Boolean, onGesture: (centroid: Offset, pan: Offset, zoom: Float) -> Unit) =
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var pastSlop = false
        var travelled = Offset.Zero
        do {
            val event = awaitPointerEvent()
            if (event.changes.any { it.isConsumed }) break
            val pinch = event.changes.count { it.pressed } > 1
            if (pinch || canPan()) {
                val pan = event.calculatePan()
                travelled += pan
                if (pinch || travelled.getDistance() > viewConfiguration.touchSlop) pastSlop = true
                if (pastSlop) {
                    onGesture(event.calculateCentroid(useCurrent = false).takeIf { it.isSpecified } ?: Offset.Zero, pan, event.calculateZoom())
                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }

/** Where a country sits for the passport map. */
data class MapPin(val code: String, val lat: Double, val lon: Double)

/**
 * Offline world map. [stamped] countries are filled with the primary colour, [available] (has recipes) with a soft tint.
 * Pinch to zoom, drag to pan, tap a country to open it. Countries too small for the 110m outlines get a dot.
 */
@Composable
fun WorldMap(
    stamped: Set<String>,
    available: Set<String>,
    pins: List<MapPin>,
    onCountry: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    var world by remember { mutableStateOf(World.cached) }
    LaunchedEffect(Unit) { world = runCatching { World.load(ctx) }.getOrNull() }
    val w = world
    val aspect = if (w != null) w.width.toFloat() / w.height else 2.5f
    val colors = MaterialTheme.colorScheme
    val stampColor = colors.primary
    val availColor = colors.secondaryContainer
    val landColor = colors.surfaceVariant
    val borderColor = colors.outlineVariant
    val sea = colors.surfaceContainerLow

    val dots = remember(w, pins) { if (w == null) emptyList() else pins.filter { it.code !in w.rings }.map { it.code to World.project(it.lat, it.lon) } }

    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    fun clampPan(p: Offset): Offset {
        val maxX = box.width * (zoom - 1f)
        val maxY = box.height * (zoom - 1f)
        return Offset(p.x.coerceIn(-maxX, 0f), p.y.coerceIn(-maxY, 0f))
    }

    Box(modifier.fillMaxWidth().aspectRatio(aspect).clipToBounds()) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(aspect)
                // Kept as one picture on the GPU, so scrolling the page does not redraw 170 outlines per frame.
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .onSizeChanged { box = it }
                .pointerInput(w) {
                    detectMapGestures(canPan = { zoom > 1f }) { centroid, panChange, zoomChange ->
                        val newZoom = (zoom * zoomChange).coerceIn(1f, 8f)
                        // keep the point under the fingers fixed while zooming
                        val p = (pan - centroid) * (newZoom / zoom) + centroid + panChange
                        zoom = newZoom
                        pan = clampPan(p)
                    }
                }
                .pointerInput(w, pins) {
                    detectTapGestures { tap ->
                        val world0 = w ?: return@detectTapGestures
                        val unit = size.width.toFloat() / world0.width * zoom
                        val mx = (tap.x - pan.x) / unit
                        val my = (tap.y - pan.y) / unit
                        val hit = world0.hit(mx, my)
                            ?: dots.minByOrNull { (it.second - Offset(mx, my)).getDistance() }
                                ?.takeIf { (it.second - Offset(mx, my)).getDistance() * unit < 24.dp.toPx() }?.first
                        if (hit != null) onCountry(hit)
                    }
                },
        ) {
            drawRect(sea)
            val world0 = w ?: return@Canvas
            val unit = this.size.width / world0.width
            withTransform({
                translate(pan.x, pan.y)
                scale(unit * zoom, unit * zoom, pivot = Offset.Zero)
            }) {
                val stroke = Stroke(width = 0.6f / zoom)
                world0.paths.forEach { (code, path) ->
                    val fill = when (code) { in stamped -> stampColor; in available -> availColor; else -> landColor }
                    drawPath(path, fill)
                    drawPath(path, borderColor, style = stroke)
                }
                dots.forEach { (code, at) ->
                    val fill: Color = if (code in stamped) stampColor else availColor
                    drawCircle(fill, radius = 4f / zoom.coerceAtMost(2f), center = at)
                    drawCircle(borderColor, radius = 4f / zoom.coerceAtMost(2f), center = at, style = stroke)
                }
            }
        }
    }
}
