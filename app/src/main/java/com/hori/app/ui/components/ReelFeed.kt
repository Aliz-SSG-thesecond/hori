package com.hori.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.imageLoader
import com.hori.app.data.ReelMedia
import com.hori.app.data.shareReel
import com.hori.app.playback.PlayerPool
import com.hori.app.ui.icons.HoriIcons
import kotlinx.coroutines.launch

/** Posters warmed up front, matching the composed page window. */
private const val PRELOAD_POSTERS = 3

/**
 * The shared vertical reel player, used by both the folders feed and the
 * library feed.
 *
 * Owns the player pool, the foreground gate, the save sheet and the vertical
 * action rail. Exactly one page is active at a time:
 * `foreground && !scrolling && index == currentPage`.
 */
@Composable
fun ReelFeed(
    media: List<ReelMedia>,
    muted: Boolean,
    isRefreshing: Boolean,
    refreshGeneration: Long = 0L,
    onRefresh: () -> Unit,
    onToggleMute: () -> Unit,
    save: SaveActions,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val pool = remember { PlayerPool(context) }
    DisposableEffect(pool) {
        onDispose { pool.releaseAll() }
    }

    var foreground by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> foreground = true
                Lifecycle.Event.ON_STOP -> foreground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Keep the display awake while someone is watching, and let it sleep again
    // in Settings or when the app goes to the background.
    DisposableEffect(foreground, media.isNotEmpty()) {
        view.keepScreenOn = foreground && media.isNotEmpty()
        onDispose { view.keepScreenOn = false }
    }

    // A refresh reorders the whole list. Rebuilding the state guarantees the
    // pager comes back at the top instead of holding an index that now points
    // at a different reel (which let the user scroll "up" from the first one).
    val pagerState = key(refreshGeneration) { rememberPagerState { media.size } }
    val scrolling = pagerState.isScrollInProgress
    val currentPage = pagerState.currentPage
    val scope = rememberCoroutineScope()

    // Warm the first posters before the pager asks for them, so the very first
    // frame is a decoded bitmap instead of a MediaMetadataRetriever stall.
    val screenSize = rememberScreenSizePx()
    LaunchedEffect(media.firstOrNull()?.uri) {
        val loader = context.imageLoader
        media.take(PRELOAD_POSTERS).forEach { item ->
            loader.enqueue(
                reelImageRequest(context, item, screenSize.width, screenSize.height),
            )
        }
    }

    var saveTarget by remember { mutableStateOf<ReelMedia?>(null) }
    val currentItem = media.getOrNull(currentPage)
    val currentSaved = currentItem != null && currentItem.uri in save.savedUris

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        VerticalPager(
            state = pagerState,
            // Keying by uri keeps the same reel composed when the list grows
            // underneath a running scan.
            key = { index -> media[index].uri },
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize(),
        ) { index ->
            val item = media[index]
            ReelPage(
                item = item,
                index = index,
                count = media.size,
                active = foreground && !scrolling && index == currentPage,
                muted = muted,
                liked = item.uri in save.likedUris,
                pool = pool,
                onToggleLike = { save.toggleLike(item) },
            )
        }

        header()

        ActionRail(
            saved = currentSaved,
            muted = muted,
            refreshing = isRefreshing,
            canShare = currentItem != null,
            onRefresh = {
                onRefresh()
                // The feed is reshuffled, so land back at the top of it.
                scope.launch { pagerState.scrollToPage(0) }
            },
            onShare = { currentItem?.let { context.shareReel(it) } },
            onSave = { currentItem?.let { saveTarget = it } },
            onToggleMute = onToggleMute,
            onOpenLibrary = onOpenLibrary,
            onOpenSettings = onOpenSettings,
            modifier = Modifier.align(Alignment.BottomEnd),
        )
    }

    saveTarget?.let { target ->
        SaveSheet(
            item = target,
            save = save,
            onDismiss = { saveTarget = null },
        )
    }
}

@Composable
private fun ActionRail(
    saved: Boolean,
    muted: Boolean,
    refreshing: Boolean,
    canShare: Boolean,
    onRefresh: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RailButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Settings",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        RailButton(onClick = onOpenLibrary) {
            Icon(
                imageVector = HoriIcons.Collections,
                contentDescription = "Saved groups",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        RailButton(onClick = onRefresh, enabled = !refreshing) {
            if (refreshing) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Refresh",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        RailButton(onClick = onToggleMute) {
            Icon(
                imageVector = if (muted) HoriIcons.VolumeOff else HoriIcons.VolumeUp,
                contentDescription = if (muted) "Unmute" else "Mute",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        RailButton(onClick = onShare, enabled = canShare) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = "Share",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        RailButton(onClick = onSave) {
            Icon(
                imageVector = if (saved) HoriIcons.Bookmark else HoriIcons.BookmarkBorder,
                contentDescription = if (saved) "Saved" else "Save",
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun RailButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "railPressScale",
    )

    IconButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = Color.White,
            disabledContentColor = Color.White.copy(alpha = 0.4f),
        ),
        modifier = Modifier
            .size(46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.38f))
            .border(
                width = 0.75.dp,
                color = Color.White.copy(alpha = 0.18f),
                shape = CircleShape,
            ),
    ) {
        content()
    }
}
