package com.recipeatlas.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Canvas as GfxCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Parses "#RRGGBB"; falls back to a warm default. */
fun parseHex(s: String?, fallback: Color = Color(0xFFD9A066)): Color = runCatching {
    val v = s!!.removePrefix("#").toLong(16)
    Color(0xFF000000 or v)
}.getOrDefault(fallback)

private val Ceramics = listOf(
    Color(0xFFFAF7F2), Color(0xFFF3EEE6), Color(0xFFE9F0F5), Color(0xFF2E3A46),
    Color(0xFFC8693F), Color(0xFF8FA9B8), Color(0xFFEDE3C9), Color(0xFF3D5A46),
)

private fun defaultColors(course: String): List<Color> = when (course) {
    "dessert" -> listOf(Color(0xFFF2D7A6), Color(0xFFB5553A), Color(0xFFFFFFFF))
    "drink" -> listOf(Color(0xFFE9C46A), Color(0xFFFFF3D6), Color(0xFF6A994E))
    "salad" -> listOf(Color(0xFF7FB069), Color(0xFFE63946), Color(0xFFF1FAEE))
    "soup" -> listOf(Color(0xFFD08C3A), Color(0xFF6A994E), Color(0xFFFFF1D6))
    "bread" -> listOf(Color(0xFFD9A066), Color(0xFF8B5A2B), Color(0xFFF5E6C8))
    else -> listOf(Color(0xFFC0582F), Color(0xFF4C8C2B), Color(0xFFF3E5C0))
}

/**
 * Stylized top-down / side illustration of a dish. Deterministic for a given [seedKey].
 * Used when a recipe has no picture.
 */
@Composable
fun DishArt(
    seedKey: String,
    vessel: String,
    colors: List<String>,
    course: String,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val palette = remember(colors, course) { artPalette(colors, course) }
    val seed = remember(seedKey) { seedKey.hashCode().toLong() }
    Canvas(modifier.semantics { if (description != null) contentDescription = description }) {
        drawDish(palette, seed, vessel, course)
    }
}

internal fun artPalette(colors: List<String>, course: String): List<Color> {
    val parsed = colors.map { parseHex(it) }
    val d = defaultColors(course)
    return List(3) { i -> parsed.getOrNull(i) ?: parsed.getOrNull(0)?.let { lerp(it, d[i], 0.5f) } ?: d[i] }
}

/** Paints the whole illustration into any [DrawScope]: a live Canvas or an offscreen bitmap. */
internal fun DrawScope.drawDish(palette: List<Color>, seed: Long, vessel: String, course: String) {
    val rnd = Random(seed)
    drawBackdrop(palette, rnd)
    when (vessel) {
        "bowl" -> drawBowl(palette, rnd)
        "glass" -> drawGlass(palette, rnd, mug = false)
        "cup" -> drawGlass(palette, rnd, mug = true)
        "pot" -> drawPot(palette, rnd)
        "pan" -> drawPan(palette, rnd)
        "tray" -> drawTray(palette, rnd)
        "board" -> drawBoard(palette, rnd)
        "skewer" -> drawSkewers(palette, rnd)
        "leaf" -> drawLeaf(palette, rnd)
        "basket" -> drawBasket(palette, rnd)
        "jar" -> drawJar(palette, rnd)
        else -> drawPlate(palette, rnd, course)
    }
}

/** Draws the illustration once into a bitmap of [w] x [h] pixels, for list rows that would otherwise repaint it while scrolling. */
fun renderDishBitmap(seedKey: String, vessel: String, colors: List<String>, course: String, w: Int, h: Int): ImageBitmap {
    val bmp = ImageBitmap(w, h)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, GfxCanvas(bmp), Size(w.toFloat(), h.toFloat())) {
        drawDish(artPalette(colors, course), seedKey.hashCode().toLong(), vessel, course)
    }
    return bmp
}

private fun DrawScope.drawBackdrop(p: List<Color>, rnd: Random) {
    val table = lerp(p[0], Color(0xFFFFF8F0), 0.82f)
    val edge = lerp(p[0], Color(0xFF3B2A20), 0.35f).copy(alpha = 1f)
    drawRect(Brush.radialGradient(listOf(table, lerp(table, edge, 0.25f)), center = center, radius = size.maxDimension * 0.75f))
    // linen speckles
    repeat(40) {
        drawCircle(edge.copy(alpha = 0.06f), radius = size.minDimension * (0.004f + rnd.nextFloat() * 0.01f),
            center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height))
    }
}

private fun DrawScope.shadow(c: Offset, r: Float) {
    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.22f), Color.Transparent), center = c + Offset(r * 0.06f, r * 0.1f), radius = r * 1.12f),
        radius = r * 1.12f, center = c + Offset(r * 0.06f, r * 0.1f))
}

/** Irregular rounded blob (food mound). */
private fun blob(c: Offset, r: Float, rnd: Random, points: Int = 9, wobble: Float = 0.18f): Path {
    val pts = (0 until points).map { i ->
        val a = (2 * PI * i / points).toFloat() + rnd.nextFloat() * 0.3f
        val rr = r * (1f - wobble / 2 + rnd.nextFloat() * wobble)
        Offset(c.x + cos(a) * rr, c.y + sin(a) * rr)
    }
    val path = Path()
    val mid = { a: Offset, b: Offset -> Offset((a.x + b.x) / 2, (a.y + b.y) / 2) }
    path.moveTo(mid(pts.last(), pts[0]).x, mid(pts.last(), pts[0]).y)
    for (i in pts.indices) {
        val n = pts[(i + 1) % pts.size]
        val m = mid(pts[i], n)
        path.quadraticTo(pts[i].x, pts[i].y, m.x, m.y)
    }
    path.close()
    return path
}

private fun DrawScope.food(c: Offset, r: Float, p: List<Color>, rnd: Random, garnish: Boolean = true) {
    val path = blob(c, r, rnd)
    drawPath(path, Brush.radialGradient(listOf(lerp(p[0], Color.White, 0.18f), p[0], lerp(p[0], Color.Black, 0.18f)), center = c - Offset(r * 0.25f, r * 0.3f), radius = r * 1.4f))
    // texture dots
    repeat(14) {
        val a = rnd.nextFloat() * 2 * PI.toFloat(); val d = rnd.nextFloat() * r * 0.8f
        drawCircle(lerp(p[0], Color.Black, 0.25f).copy(alpha = 0.35f), r * (0.02f + rnd.nextFloat() * 0.03f), Offset(c.x + cos(a) * d, c.y + sin(a) * d))
    }
    if (garnish) garnishes(c, r, p, rnd)
    drawCircle(Color.White.copy(alpha = 0.25f), r * 0.18f, c - Offset(r * 0.35f, r * 0.35f))
}

private fun DrawScope.garnishes(c: Offset, r: Float, p: List<Color>, rnd: Random) {
    repeat(7 + rnd.nextInt(6)) {
        val a = rnd.nextFloat() * 2 * PI.toFloat(); val d = rnd.nextFloat() * r * 0.75f
        val pos = Offset(c.x + cos(a) * d, c.y + sin(a) * d)
        val col = if (it % 3 == 0) p[2] else p[1]
        if (rnd.nextBoolean()) {
            rotate(rnd.nextFloat() * 360f, pos) {
                drawOval(col, topLeft = pos - Offset(r * 0.07f, r * 0.035f), size = Size(r * 0.14f, r * 0.07f))
            }
        } else {
            drawCircle(col, r * (0.03f + rnd.nextFloat() * 0.04f), pos)
        }
    }
}

private fun ceramic(rnd: Random) = Ceramics[rnd.nextInt(Ceramics.size)]

private fun DrawScope.drawPlate(p: List<Color>, rnd: Random, course: String) {
    val r = size.minDimension * 0.42f
    shadow(center, r)
    val plate = ceramic(rnd).let { if (it.luminance() < 0.3f) Color(0xFFFAF7F2) else it }
    drawCircle(plate, r, center)
    drawCircle(lerp(plate, Color.Black, 0.08f), r * 0.78f, center, style = Stroke(r * 0.02f))
    drawCircle(lerp(plate, Color.Black, 0.12f), r, center, style = Stroke(r * 0.015f))
    when (course) {
        "bread" -> flatbreads(center, r * 0.62f, p, rnd)
        "snack", "dessert" -> pieces(center, r * 0.72f, p, rnd)
        else -> food(center, r * 0.6f, p, rnd)
    }
}

/** Two or three overlapping flatbreads with char spots. */
private fun DrawScope.flatbreads(c: Offset, r: Float, p: List<Color>, rnd: Random) {
    val n = 2 + rnd.nextInt(2)
    repeat(n) { i ->
        val o = c + Offset((i - (n - 1) / 2f) * r * 0.22f, (i - (n - 1) / 2f) * r * 0.12f)
        val br = r * (0.9f - i * 0.04f)
        drawPath(blob(o, br, rnd, points = 12, wobble = 0.08f),
            Brush.radialGradient(listOf(lerp(p[0], Color.White, 0.22f), p[0], lerp(p[0], Color.Black, 0.12f)), center = o, radius = br * 1.1f))
        drawCircle(lerp(p[0], Color.Black, 0.2f).copy(alpha = 0.5f), br * 0.97f, o, style = Stroke(br * 0.03f))
        repeat(10 + rnd.nextInt(8)) {
            val a = rnd.nextFloat() * 2 * PI.toFloat(); val d = rnd.nextFloat() * br * 0.85f
            drawCircle(Color(0xFF4A2A14).copy(alpha = 0.25f + rnd.nextFloat() * 0.3f), br * (0.025f + rnd.nextFloat() * 0.045f),
                Offset(o.x + cos(a) * d, o.y + sin(a) * d))
        }
    }
    garnishes(c, r * 0.6f, p, rnd)
}

/** A few bite-size pieces (pakoras, laddoos, cookies...). */
private fun DrawScope.pieces(c: Offset, r: Float, p: List<Color>, rnd: Random) {
    val n = 3 + rnd.nextInt(3)
    val start = rnd.nextFloat() * 2 * PI.toFloat()
    val positions = List(n) { i ->
        val a = start + 2 * PI.toFloat() * i / n
        Offset(c.x + cos(a) * r * 0.55f, c.y + sin(a) * r * 0.55f)
    } + c
    positions.forEach { o ->
        val pr = r * (0.34f + rnd.nextFloat() * 0.06f)
        drawCircle(Color.Black.copy(alpha = 0.12f), pr, o + Offset(pr * 0.08f, pr * 0.14f))
        food(o, pr, p, rnd, garnish = false)
    }
    garnishes(c, r * 0.9f, p, rnd)
}

private fun DrawScope.drawBowl(p: List<Color>, rnd: Random) {
    val r = size.minDimension * 0.40f
    shadow(center, r)
    val bowl = ceramic(rnd)
    drawCircle(bowl, r, center)
    drawCircle(lerp(bowl, Color.Black, 0.2f), r * 0.86f, center)
    val inner = r * 0.82f
    drawCircle(Brush.radialGradient(listOf(lerp(p[0], Color.White, 0.15f), p[0], lerp(p[0], Color.Black, 0.25f)), center = center - Offset(inner * 0.2f, inner * 0.25f), radius = inner * 1.3f), inner, center)
    // swirl
    drawArc(lerp(p[0], Color.White, 0.45f).copy(alpha = 0.6f), 200f, 120f, false, topLeft = center - Offset(inner * 0.5f, inner * 0.5f), size = Size(inner, inner), style = Stroke(inner * 0.05f, cap = StrokeCap.Round))
    garnishes(center, inner * 0.8f, p, rnd)
    drawCircle(Color.White.copy(alpha = 0.3f), r * 0.1f, center - Offset(r * 0.55f, r * 0.55f))
}

private fun DrawScope.drawGlass(p: List<Color>, rnd: Random, mug: Boolean) {
    val h = size.height * 0.66f
    val w = size.width * 0.32f
    val top = (size.height - h) / 2
    val cx = size.width / 2
    drawOval(Color.Black.copy(alpha = 0.18f), topLeft = Offset(cx - w * 0.7f, top + h * 0.95f), size = Size(w * 1.4f, h * 0.12f))
    val glass = Path().apply {
        moveTo(cx - w / 2, top); lineTo(cx + w / 2, top)
        lineTo(cx + w * (if (mug) 0.5f else 0.38f), top + h); lineTo(cx - w * (if (mug) 0.5f else 0.38f), top + h); close()
    }
    if (mug) {
        val mugCol = ceramic(rnd)
        drawPath(glass, mugCol)
        drawArc(mugCol, -90f, 180f, false, topLeft = Offset(cx + w * 0.38f, top + h * 0.2f), size = Size(w * 0.45f, h * 0.45f), style = Stroke(w * 0.1f))
        drawOval(p[0], topLeft = Offset(cx - w * 0.45f, top + h * 0.02f), size = Size(w * 0.9f, h * 0.1f))
        drawOval(p[1].copy(alpha = 0.8f), topLeft = Offset(cx - w * 0.3f, top + h * 0.035f), size = Size(w * 0.6f, h * 0.06f))
        repeat(3) { i ->
            val x = cx - w * 0.2f + i * w * 0.2f
            drawLine(Color.White.copy(alpha = 0.5f), Offset(x, top - h * 0.05f), Offset(x + w * 0.05f, top - h * 0.2f), strokeWidth = w * 0.04f, cap = StrokeCap.Round)
        }
    } else {
        val liquidTop = top + h * 0.18f
        val liquid = Path().apply {
            moveTo(cx - w * 0.47f, liquidTop); lineTo(cx + w * 0.47f, liquidTop)
            lineTo(cx + w * 0.38f, top + h); lineTo(cx - w * 0.38f, top + h); close()
        }
        drawPath(liquid, Brush.verticalGradient(listOf(lerp(p[0], Color.White, 0.2f), p[0], lerp(p[0], Color.Black, 0.2f)), liquidTop, top + h))
        drawRect(p[1].copy(alpha = 0.85f), topLeft = Offset(cx - w * 0.47f, liquidTop - h * 0.02f), size = Size(w * 0.94f, h * 0.05f))
        drawPath(glass, Color.White.copy(alpha = 0.25f))
        drawPath(glass, Color.White.copy(alpha = 0.8f), style = Stroke(w * 0.03f))
        drawLine(p[2], Offset(cx + w * 0.1f, top + h * 0.4f), Offset(cx + w * 0.35f, top - h * 0.12f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
        repeat(4) { drawCircle(Color.White.copy(alpha = 0.5f), w * 0.03f, Offset(cx - w * 0.2f + rnd.nextFloat() * w * 0.4f, top + h * (0.4f + rnd.nextFloat() * 0.5f))) }
        drawCircle(p[2], w * 0.12f, Offset(cx - w * 0.45f, top + h * 0.02f))
    }
}

private fun DrawScope.drawPot(p: List<Color>, rnd: Random) {
    val w = size.width * 0.62f
    val h = size.height * 0.42f
    val cx = size.width / 2
    val top = size.height * 0.36f
    val metal = if (rnd.nextBoolean()) Color(0xFF3A3A3F) else Color(0xFF9C5A33)
    drawOval(Color.Black.copy(alpha = 0.2f), topLeft = Offset(cx - w * 0.55f, top + h * 0.9f), size = Size(w * 1.1f, h * 0.25f))
    drawRoundRect(Brush.horizontalGradient(listOf(lerp(metal, Color.White, 0.2f), metal, lerp(metal, Color.Black, 0.3f)), cx - w / 2, cx + w / 2),
        topLeft = Offset(cx - w / 2, top), size = Size(w, h), cornerRadius = CornerRadius(w * 0.08f))
    drawRoundRect(metal, topLeft = Offset(cx - w * 0.62f, top + h * 0.15f), size = Size(w * 0.14f, h * 0.1f), cornerRadius = CornerRadius(w * 0.03f))
    drawRoundRect(metal, topLeft = Offset(cx + w * 0.48f, top + h * 0.15f), size = Size(w * 0.14f, h * 0.1f), cornerRadius = CornerRadius(w * 0.03f))
    val rim = Rect(cx - w / 2, top - h * 0.14f, cx + w / 2, top + h * 0.14f)
    drawOval(lerp(metal, Color.Black, 0.3f), topLeft = rim.topLeft, size = rim.size)
    drawOval(Brush.radialGradient(listOf(lerp(p[0], Color.White, 0.2f), p[0]), center = rim.center, radius = w * 0.5f),
        topLeft = rim.topLeft + Offset(w * 0.04f, h * 0.03f), size = Size(rim.width - w * 0.08f, rim.height - h * 0.06f))
    garnishes(rim.center, w * 0.3f, p, rnd)
    repeat(3) { i ->
        val x = cx - w * 0.2f + i * w * 0.2f
        drawLine(Color.White.copy(alpha = 0.45f), Offset(x, top - h * 0.25f), Offset(x + w * 0.04f, top - h * 0.55f), strokeWidth = w * 0.025f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawPan(p: List<Color>, rnd: Random) {
    val r = size.minDimension * 0.36f
    val c = center - Offset(size.width * 0.06f, 0f)
    shadow(c, r)
    drawLine(Color(0xFF2A2A2E), c + Offset(r * 0.9f, r * 0.1f), c + Offset(r * 1.75f, r * 0.45f), strokeWidth = r * 0.16f, cap = StrokeCap.Round)
    drawCircle(Color(0xFF2A2A2E), r, c)
    drawCircle(Color(0xFF3B3B40), r * 0.9f, c)
    food(c, r * 0.68f, p, rnd)
}

private fun DrawScope.drawTray(p: List<Color>, rnd: Random) {
    // Thali-style: round steel plate with small bowls.
    val r = size.minDimension * 0.44f
    shadow(center, r)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFE8E8EA), Color(0xFFB9BBC0)), center = center - Offset(r * 0.3f, r * 0.3f), radius = r * 1.5f), r, center)
    drawCircle(Color(0xFF9EA1A8), r, center, style = Stroke(r * 0.03f))
    val n = 5
    for (i in 0 until n) {
        val a = (2 * PI * i / n - PI / 2).toFloat()
        val bc = Offset(center.x + cos(a) * r * 0.6f, center.y + sin(a) * r * 0.6f)
        drawCircle(Color(0xFFCFD1D6), r * 0.22f, bc)
        val col = p[i % 3].let { if (i >= 3) lerp(it, p[(i + 1) % 3], 0.5f) else it }
        drawCircle(Brush.radialGradient(listOf(lerp(col, Color.White, 0.2f), col), center = bc, radius = r * 0.2f), r * 0.18f, bc)
    }
    food(center, r * 0.25f, listOf(lerp(p[2], Color.White, 0.5f), p[1], p[0]), rnd, garnish = false)
}

private fun DrawScope.drawBoard(p: List<Color>, rnd: Random) {
    val w = size.width * 0.8f
    val h = size.height * 0.55f
    val tl = Offset((size.width - w) / 2, (size.height - h) / 2)
    drawRoundRect(Color.Black.copy(alpha = 0.18f), topLeft = tl + Offset(w * 0.02f, h * 0.05f), size = Size(w, h), cornerRadius = CornerRadius(h * 0.12f))
    drawRoundRect(Brush.linearGradient(listOf(Color(0xFFC89B6D), Color(0xFFA9774A)), tl, tl + Offset(w, h)), topLeft = tl, size = Size(w, h), cornerRadius = CornerRadius(h * 0.12f))
    repeat(6) { i -> drawLine(Color(0xFF8A5E37).copy(alpha = 0.35f), tl + Offset(w * 0.05f, h * (0.15f + i * 0.14f)), tl + Offset(w * 0.95f, h * (0.12f + i * 0.15f)), strokeWidth = h * 0.01f) }
    val k = 3 + rnd.nextInt(3)
    for (i in 0 until k) {
        val c = tl + Offset(w * (0.18f + i * 0.64f / (k - 1).coerceAtLeast(1)), h * (0.4f + rnd.nextFloat() * 0.2f))
        val col = p[i % 3]
        rotate(rnd.nextFloat() * 40f - 20f, c) {
            drawRoundRect(Brush.verticalGradient(listOf(lerp(col, Color.White, 0.25f), col), c.y - h * 0.18f, c.y + h * 0.18f),
                topLeft = c - Offset(w * 0.08f, h * 0.18f), size = Size(w * 0.16f, h * 0.36f), cornerRadius = CornerRadius(w * 0.04f))
        }
    }
}

private fun DrawScope.drawSkewers(p: List<Color>, rnd: Random) {
    val plateR = size.minDimension * 0.44f
    drawOval(Color.Black.copy(alpha = 0.15f), topLeft = center - Offset(plateR, plateR * 0.6f) + Offset(0f, plateR * 0.08f), size = Size(plateR * 2, plateR * 1.2f))
    drawOval(ceramic(rnd).let { if (it.luminance() < 0.3f) Color(0xFFF3EEE6) else it }, topLeft = center - Offset(plateR, plateR * 0.6f), size = Size(plateR * 2, plateR * 1.2f))
    for (s in 0 until 3) {
        val y = center.y - plateR * 0.3f + s * plateR * 0.3f
        val a = Offset(center.x - plateR * 0.9f, y + plateR * 0.12f)
        val b = Offset(center.x + plateR * 0.9f, y - plateR * 0.12f)
        drawLine(Color(0xFF8A6A48), a, b, strokeWidth = plateR * 0.03f, cap = StrokeCap.Round)
        for (i in 1..5) {
            val t = i / 6f
            val c = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
            val col = p[(i + s) % 3]
            drawRoundRect(lerp(col, Color.Black, 0.1f), topLeft = c - Offset(plateR * 0.11f, plateR * 0.1f), size = Size(plateR * 0.22f, plateR * 0.2f), cornerRadius = CornerRadius(plateR * 0.05f))
            drawLine(Color.Black.copy(alpha = 0.3f), c - Offset(plateR * 0.06f, plateR * 0.05f), c + Offset(plateR * 0.06f, -plateR * 0.02f), strokeWidth = plateR * 0.015f)
        }
    }
}

private fun DrawScope.drawLeaf(p: List<Color>, rnd: Random) {
    val w = size.width * 0.86f
    val h = size.height * 0.62f
    val tl = Offset((size.width - w) / 2, (size.height - h) / 2)
    val leaf = Color(0xFF3E8E41)
    drawRoundRect(Color.Black.copy(alpha = 0.15f), topLeft = tl + Offset(0f, h * 0.05f), size = Size(w, h), cornerRadius = CornerRadius(h * 0.45f))
    drawRoundRect(Brush.verticalGradient(listOf(lerp(leaf, Color.White, 0.15f), leaf, lerp(leaf, Color.Black, 0.2f)), tl.y, tl.y + h), topLeft = tl, size = Size(w, h), cornerRadius = CornerRadius(h * 0.45f))
    drawLine(lerp(leaf, Color.White, 0.35f), Offset(tl.x, center.y), Offset(tl.x + w, center.y), strokeWidth = h * 0.02f)
    for (i in 1..9) {
        val x = tl.x + w * i / 10f
        drawLine(lerp(leaf, Color.White, 0.2f).copy(alpha = 0.6f), Offset(x, center.y), Offset(x + w * 0.05f, tl.y + h * 0.05f), strokeWidth = h * 0.008f)
        drawLine(lerp(leaf, Color.White, 0.2f).copy(alpha = 0.6f), Offset(x, center.y), Offset(x + w * 0.05f, tl.y + h * 0.95f), strokeWidth = h * 0.008f)
    }
    food(center + Offset(w * 0.1f, 0f), h * 0.28f, listOf(lerp(p[2], Color.White, 0.6f), p[1], p[0]), rnd, garnish = false)
    for (i in 0 until 4) {
        val c = Offset(tl.x + w * (0.15f + i * 0.12f), tl.y + h * (0.3f + (i % 2) * 0.35f))
        food(c, h * 0.11f, listOf(p[i % 3], p[(i + 1) % 3], p[(i + 2) % 3]), rnd, garnish = false)
    }
}

private fun DrawScope.drawBasket(p: List<Color>, rnd: Random) {
    val r = size.minDimension * 0.42f
    shadow(center, r)
    val straw = Color(0xFFC9A26B)
    drawCircle(straw, r, center)
    for (i in 1..6) drawCircle(lerp(straw, Color.Black, 0.18f), r * (1f - i * 0.12f), center, style = Stroke(r * 0.02f))
    drawCircle(Color(0xFFF7F1E6), r * 0.82f, center)
    repeat(5 + rnd.nextInt(3)) { i ->
        val a = rnd.nextFloat() * 2 * PI.toFloat(); val d = rnd.nextFloat() * r * 0.45f
        val c = Offset(center.x + cos(a) * d, center.y + sin(a) * d)
        val col = p[i % 3]
        drawOval(Brush.radialGradient(listOf(lerp(col, Color.White, 0.3f), col, lerp(col, Color.Black, 0.2f)), center = c, radius = r * 0.3f),
            topLeft = c - Offset(r * 0.25f, r * 0.17f), size = Size(r * 0.5f, r * 0.34f))
    }
}

private fun DrawScope.drawJar(p: List<Color>, rnd: Random) {
    val w = size.width * 0.38f
    val h = size.height * 0.62f
    val cx = size.width / 2
    val top = (size.height - h) / 2 + h * 0.08f
    drawOval(Color.Black.copy(alpha = 0.18f), topLeft = Offset(cx - w * 0.6f, top + h * 0.88f), size = Size(w * 1.2f, h * 0.12f))
    drawRoundRect(Brush.verticalGradient(listOf(lerp(p[0], Color.White, 0.1f), p[0], lerp(p[0], Color.Black, 0.25f)), top + h * 0.15f, top + h),
        topLeft = Offset(cx - w / 2, top + h * 0.15f), size = Size(w, h * 0.8f), cornerRadius = CornerRadius(w * 0.18f))
    repeat(18) {
        drawCircle(lerp(p[1], p[2], rnd.nextFloat()).copy(alpha = 0.7f), w * (0.02f + rnd.nextFloat() * 0.04f),
            Offset(cx - w * 0.4f + rnd.nextFloat() * w * 0.8f, top + h * (0.25f + rnd.nextFloat() * 0.65f)))
    }
    drawRoundRect(Color.White.copy(alpha = 0.2f), topLeft = Offset(cx - w / 2, top + h * 0.15f), size = Size(w, h * 0.8f), cornerRadius = CornerRadius(w * 0.18f))
    drawRoundRect(Color.White.copy(alpha = 0.35f), topLeft = Offset(cx - w * 0.38f, top + h * 0.25f), size = Size(w * 0.08f, h * 0.5f), cornerRadius = CornerRadius(w * 0.04f))
    val lid = lerp(p[1], Color(0xFF7A5230), 0.6f)
    drawRoundRect(lid, topLeft = Offset(cx - w * 0.42f, top), size = Size(w * 0.84f, h * 0.16f), cornerRadius = CornerRadius(w * 0.05f))
    repeat(6) { i -> drawLine(lerp(lid, Color.Black, 0.25f), Offset(cx - w * 0.38f + i * w * 0.15f, top), Offset(cx - w * 0.38f + i * w * 0.15f, top + h * 0.16f), strokeWidth = w * 0.015f) }
}

private fun Color.luminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue
