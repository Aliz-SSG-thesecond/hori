package com.hori.app.ui.components

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.request.ImageRequest
import com.hori.app.data.MediaKind
import com.hori.app.data.ReelMedia

/**
 * Poster and photo requests are sized to the display instead of the source
 * file. A 4K video or a 50 MP photo would otherwise be decoded at full
 * resolution for a full-screen page, which is the largest memory spike in the
 * app and the main cause of jank on low-RAM devices.
 *
 * The cache key carries [ReelMedia.lastModified] so replacing a file in place
 * does not keep serving the old poster out of the memory or disk cache.
 */
fun reelImageRequest(
    context: Context,
    item: ReelMedia,
    widthPx: Int,
    heightPx: Int,
): ImageRequest {
    val key = "${item.uri}#${item.lastModified}"
    // Video posters are grabbed from a decoded frame; half the display size is
    // plenty for the brief moment before the player paints, and it quarters the
    // bitmap memory compared with a full-screen decode.
    val (targetWidth, targetHeight) = if (item.kind == MediaKind.VIDEO) {
        widthPx / 2 to heightPx / 2
    } else {
        widthPx to heightPx
    }
    return ImageRequest.Builder(context)
        .data(item.uri)
        .size(targetWidth.coerceAtLeast(1), targetHeight.coerceAtLeast(1))
        .memoryCacheKey(key)
        .diskCacheKey(key)
        .build()
}

/** Display-sized request for [item], reused across recompositions. */
@Composable
fun rememberReelImageRequest(item: ReelMedia): ImageRequest {
    val context = LocalContext.current
    val size = rememberScreenSizePx()
    return remember(item.uri, item.lastModified, size) {
        reelImageRequest(context, item, size.width, size.height)
    }
}

/**
 * Square grid thumbnail for [item], decoded at [sizePx] on its longest side.
 *
 * Same decoder and caches as the full-screen poster, but keyed separately (the
 * key carries the thumbnail size) so a small grid bitmap can never be served
 * for a full-screen page, or vice versa.
 */
fun reelThumbRequest(
    context: Context,
    item: ReelMedia,
    sizePx: Int,
): ImageRequest {
    val side = sizePx.coerceAtLeast(1)
    val key = "${item.uri}#${item.lastModified}#thumb$side"
    return ImageRequest.Builder(context)
        .data(item.uri)
        .size(side)
        .memoryCacheKey(key)
        .diskCacheKey(key)
        .build()
}

/** Display size in pixels, used to bound poster decoding and to preload. */
@Composable
fun rememberScreenSizePx(): IntSize {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val widthDp = configuration.screenWidthDp
    val heightDp = configuration.screenHeightDp
    return remember(widthDp, heightDp, density) {
        with(density) {
            IntSize(widthDp.dp.roundToPx(), heightDp.dp.roundToPx())
        }
    }
}
