package com.hori.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.hori.app.R
import com.hori.app.data.MediaKind
import com.hori.app.data.ReelMedia

/** Columns in the jump-overview grid. Square cells, so the whole library is scannable. */
private const val GRID_COLUMNS = 3

/**
 * Full-screen thumbnail grid over the feed, opened from the rail menu.
 *
 * Tapping a cell jumps the pager straight to that reel. Watched reels are dimmed
 * and carry a check, so "have I seen this?" is answerable at a glance.
 *
 * Rendered as a [Dialog] so it always sits above the pager and the reel behind
 * it can never receive a stray swipe or tap.
 */
@Composable
fun ReelGrid(
    media: List<ReelMedia>,
    currentIndex: Int,
    watchedUris: Set<String>,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(
            color = Color(0xFF0B0B10),
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.grid_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (media.isEmpty()) {
                            ""
                        } else {
                            "${currentIndex + 1} / ${media.size}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.grid_close),
                            tint = Color.White,
                        )
                    }
                }

                val gridState = rememberLazyGridState(
                    initialFirstVisibleItemIndex = currentIndex.coerceAtLeast(0),
                )
                val thumbPx = rememberGridThumbPx()

                LazyVerticalGrid(
                    columns = GridCells.Fixed(GRID_COLUMNS),
                    state = gridState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(
                        items = media,
                        key = { _, item -> item.uri },
                    ) { index, item ->
                        GridCell(
                            item = item,
                            watched = item.uri in watchedUris,
                            current = index == currentIndex,
                            thumbPx = thumbPx,
                            onClick = { onJump(index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GridCell(
    item: ReelMedia,
    watched: Boolean,
    current: Boolean,
    thumbPx: Int,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val request = remember(item.uri, item.lastModified, thumbPx) {
        reelThumbRequest(context, item, thumbPx)
    }

    val kindLabel = stringResource(
        if (item.kind == MediaKind.VIDEO) R.string.grid_cell_video else R.string.grid_cell_photo,
        item.name,
    )
    val label = if (watched) stringResource(R.string.grid_cell_watched, kindLabel) else kindLabel

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF17171E))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
    ) {
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(if (watched) 0.45f else 1f),
        )

        if (item.kind == MediaKind.VIDEO) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .size(16.dp),
            )
        }

        if (watched) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(18.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF9BE28C),
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        if (current) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(2.dp, Color.White, RoundedCornerShape(4.dp)),
            )
        }
    }
}

/** One cell's worth of pixels, so video frames decode small instead of full-screen. */
@Composable
private fun rememberGridThumbPx(): Int {
    val size = rememberScreenSizePx()
    return remember(size.width) { (size.width / GRID_COLUMNS).coerceAtLeast(1) }
}
