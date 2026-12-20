package com.recipeatlas.ui.common

import android.graphics.BitmapFactory
import android.util.LruCache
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.recipeatlas.ui.art.DishArt
import com.recipeatlas.ui.art.renderDishBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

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

/**
 * Picture from an image pack when available, otherwise drawn dish art.
 * Pass [rasterW] and [rasterH] for list rows and cards: the art is then drawn once into a cached bitmap
 * of that size instead of being repainted live.
 */
@Composable
fun RecipeImage(
    id: String,
    imagePath: String?,
    vessel: String,
    colors: List<String>,
    course: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    rasterW: Dp? = null,
    rasterH: Dp? = null,
) {
    val ctx = LocalContext.current
    if (rasterW != null && rasterH != null) {
        val density = LocalDensity.current
        val scale = minOf(1f, 600f / with(density) { rasterW.toPx() })
        val w = (with(density) { rasterW.toPx() } * scale).toInt().coerceAtLeast(8)
        val h = (with(density) { rasterH.toPx() } * scale).toInt().coerceAtLeast(8)
        val key = "$id|$imagePath|$vessel|${colors.joinToString(",")}|$course|${w}x$h"
        val bmp by produceState(ImageCache.get(key), key) {
            if (value == null) {
                value = withContext(Dispatchers.Default) {
                    val photo = runCatching {
                        val f = imagePath?.let(::File)?.takeIf { it.isFile } ?: ImageStore.find(ctx.filesDir, id)
                        f?.let { decodePhoto(it, w) }
                    }.getOrNull()
                    (photo ?: renderDishBitmap(id, vessel, colors, course, w, h)).also { ImageCache.put(key, it) }
                }
            }
        }
        val b = bmp
        if (b != null) Image(b, description, modifier, contentScale = ContentScale.Crop)
        else Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }
    val bmp by produceState<ImageBitmap?>(null, id, imagePath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val f = imagePath?.let(::File)?.takeIf { it.isFile } ?: ImageStore.find(ctx.filesDir, id) ?: return@runCatching null
                decodePhoto(f, 720)
            }.getOrNull()
        }
    }
    val b = bmp
    if (b != null) {
        Image(b, description, modifier, contentScale = ContentScale.Crop)
    } else {
        DishArt(id, vessel, colors, course, modifier, description)
    }
}

/** Cached bitmap art for a list item drawn at [w] x [h]. */
@Composable
fun SummaryArt(r: RecipeSummary, modifier: Modifier = Modifier, w: Dp? = null, h: Dp? = null) {
    RecipeImage(r.id, r.imagePath, r.vessel, r.colors, r.course, modifier, rasterW = w, rasterH = h)
}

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
            SummaryArt(r, Modifier.fillMaxWidth().aspectRatio(1.2f).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)), w = width, h = width / 1.2f)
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
        SummaryArt(r, Modifier.size(72.dp).clip(MaterialTheme.shapes.small), w = 72.dp, h = 72.dp)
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
