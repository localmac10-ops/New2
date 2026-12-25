package com.recipeatlas.ui.common

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.recipeatlas.R
import com.recipeatlas.data.content.ImageStore
import com.recipeatlas.domain.Diet
import com.recipeatlas.domain.RecipeSummary
import com.recipeatlas.ui.art.renderDishBitmap
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decoded pictures and pre-rendered dish art, shared by every list so scrolling never redraws or re-decodes them. */
private object ImageCache : LruCache<String, ImageBitmap>(
    minOf(Runtime.getRuntime().maxMemory() / 8, 48L * 1024 * 1024).toInt(),
) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}

private fun decodePhoto(f: File, targetW: Int): ImageBitmap? {
    val path = f.path
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetW) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}

/** Longest picture side drawn for list cards and for full-width heroes. */
private const val CARD_PX = 600f
private const val HERO_PX = 1080f

/**
 * Picture from an image pack when available, otherwise drawn dish art, shown at [w] x [h].
 * Either way it is prepared once, off the main thread, into a cached bitmap: scrolling and screen
 * transitions only ever move a finished picture. It fades in when it was not ready on the first frame.
 */
@Composable
fun RecipeImage(
    id: String,
    imagePath: String?,
    vessel: String,
    colors: List<String>,
    course: String,
    w: Dp,
    h: Dp,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val ctx = LocalContext.current
    val wantW = with(LocalDensity.current) { w.toPx() }
    val wantH = with(LocalDensity.current) { h.toPx() }
    val scale = minOf(1f, (if (w > 240.dp) HERO_PX else CARD_PX) / wantW)
    val pxW = (wantW * scale).toInt().coerceAtLeast(8)
    val pxH = (wantH * scale).toInt().coerceAtLeast(8)
    val cacheKey = "$id|$imagePath|$vessel|${colors.joinToString(",")}|$course|${pxW}x$pxH"
    key(cacheKey) {
        val bmp by produceState(ImageCache.get(cacheKey)) {
            if (value == null) {
                value = withContext(Dispatchers.Default) {
                    val photo = runCatching {
                        val f = imagePath?.let(::File)?.takeIf { it.isFile } ?: ImageStore.find(ctx.filesDir, id)
                        f?.let { decodePhoto(it, pxW) }
                    }.getOrNull()
                    (photo ?: renderDishBitmap(id, vessel, colors, course, pxW, pxH)).also { ImageCache.put(cacheKey, it) }
                }
            }
        }
        val alpha = remember { Animatable(if (bmp != null) 1f else 0f) }
        LaunchedEffect(bmp != null) { if (bmp != null) alpha.animateTo(1f, tween(IMAGE_FADE_MS)) }
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
            bmp?.let { Image(it, description, Modifier.matchParentSize().graphicsLayer { this.alpha = alpha.value }, contentScale = ContentScale.Crop) }
        }
    }
}

private const val IMAGE_FADE_MS = 180

/** Art for a list item or hero drawn at [w] x [h]. */
@Composable
fun SummaryArt(r: RecipeSummary, w: Dp, h: Dp, modifier: Modifier = Modifier, description: String? = null) {
    RecipeImage(r.id, r.imagePath, r.vessel, r.colors, r.course, w, h, modifier, description)
}

/** Width of the content column: the window, but at most the 840 dp the app uses on tablets. */
@Composable
fun contentWidth(): Dp = minOf(LocalConfiguration.current.screenWidthDp, 840).dp

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
fun MetaLine(r: RecipeSummary, countryName: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(flagEmoji(r.country), style = MaterialTheme.typography.bodySmall)
        Text(countryName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Icon(Icons.Outlined.Schedule, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatMinutes(r.totalMin), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        if (r.dietMask and Diet.VEG.bit != 0) Icon(Icons.Filled.Eco, stringResource(R.string.diet_veg), Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
fun RecipeCard(
    r: RecipeSummary,
    countryName: String,
    favorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 180.dp,
) {
    Card(
        onClick = onClick,
        modifier = modifier.width(width),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box {
            SummaryArt(r, width, width / 1.2f, Modifier.fillMaxWidth().aspectRatio(1.2f).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)))
            if (favorite) Icon(Icons.Filled.Favorite, stringResource(R.string.favorites), Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(r.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
            Spacer(Modifier.size(4.dp))
            MetaLine(r, countryName)
        }
    }
}

@Composable
fun RecipeRow(
    r: RecipeSummary,
    countryName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SummaryArt(r, 72.dp, 72.dp, Modifier.size(72.dp).clip(MaterialTheme.shapes.small))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.size(2.dp))
            MetaLine(r, countryName)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

@Composable
fun RecipeCarousel(
    items: List<RecipeSummary>,
    countryName: (String) -> String,
    favorites: Set<String>,
    onOpen: (String) -> Unit,
) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(items, key = { it.id }) { r ->
            RecipeCard(r, countryName(r.country), r.id in favorites, onClick = { onOpen(r.id) })
        }
    }
}

@Composable
fun Pill(text: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
