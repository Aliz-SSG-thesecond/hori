package com.hori.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.imageLoader
import com.hori.app.data.ReelMedia
import com.hori.app.data.shareReel
import com.hori.app.playback.PlayerPool
import com.hori.app.ui.icons.HoriIcons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator

/** Posters warmed up front, matching the composed page window. */
private const val PRELOAD_POSTERS = 3

/**
 * Rail geometry. Slightly smaller than before, with a wider gap so a thumb can
 * find each control without neighbouring buttons bleeding together.
 */
private val RAIL_BUTTON_SIZE = 42.dp
private val RAIL_ICON_SIZE = 20.dp
private val RAIL_GAP = 14.dp
private val RAIL_EDGE_PADDING = 12.dp
private val RAIL_BOTTOM_PADDING = 96.dp

/**
 * The shared vertical reel player, used by both the folders feed and the
 * library feed.
 *
 * Owns the player pool, the foreground gate, the save sheet, the pull-down
 * refresh gesture and the action rail.
 *
 * Layout, pinned to the physical screen edges:
 * - bottom-right, top to bottom: like, share, save, menu;
 * - bottom-left: mute, level with the menu button.
 *
 * The menu slides up as a small sheet holding the settings and saved-groups
 * entries. Pulling down on the first reel reshuffles and rescans (the view
 * model enforces a short cooldown so repeated pulls cannot restart the scan).
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    onDelete: (ReelMedia) -> Unit,
    initialUri: String? = null,
    onCurrentChanged: (String) -> Unit = {},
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
    // Start on the remembered reel directly, so returning from Settings /
    // Saved groups shows the same reel on the first frame instead of flashing
    // the top of the list and then scrolling.
    val pagerState = key(refreshGeneration) {
        // Resolve the remembered reel once per pager generation, not on every
        // scroll frame, so this stays cheap even with thousands of reels.
        val startPage = remember(initialUri) {
            initialUri?.let { uri -> media.indexOfFirst { it.uri == uri } }
                ?.takeIf { it >= 0 }
                ?: 0
        }
        rememberPagerState(initialPage = startPage) { media.size }
    }
    val scrolling = pagerState.isScrollInProgress
    val currentPage = pagerState.currentPage
    var restored by remember { mutableStateOf(false) }
    val latestPagerState by rememberUpdatedState(pagerState)
    val latestMedia by rememberUpdatedState(media)
    val latestOnCurrent by rememberUpdatedState(onCurrentChanged)

    // Restore the reel the user was watching when they last left this feed.
    LaunchedEffect(media, initialUri) {
        if (restored || media.isEmpty()) return@LaunchedEffect
        val idx = initialUri?.let { u -> media.indexOfFirst { it.uri == u } } ?: -1
        if (idx >= 0) {
            pagerState.scrollToPage(idx)
            restored = true
        }
    }

    // Persist the visible reel every time the pager settles. This is the write
    // path that makes leaving to Settings / Saved groups / Library and coming
    // back land on the same reel. It runs continuously (not only at teardown)
    // so a stale page can never be what ends up remembered.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            latestMedia.getOrNull(page)?.let { latestOnCurrent(it.uri) }
        }
    }

    // Belt-and-braces: capture the live page one last time if the feed is torn
    // down before the settled-page flow reports.
    DisposableEffect(Unit) {
        onDispose {
            latestMedia.getOrNull(latestPagerState.currentPage)
                ?.let { latestOnCurrent(it.uri) }
        }
    }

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
    var menuOpen by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ReelMedia?>(null) }
    val currentItem = media.getOrNull(currentPage)
    val currentSaved = currentItem != null && currentItem.uri in save.savedUris
    val currentLiked = currentItem != null && currentItem.uri in save.likedUris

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

        // The rail and the mute toggle are laid out against the *physical*
        // screen edges. Forcing LTR in this overlay keeps actions on the right
        // and mute on the left even on RTL devices.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Box(Modifier.fillMaxSize()) {
                ActionRail(
                    liked = currentLiked,
                    saved = currentSaved,
                    enabled = currentItem != null,
                    onToggleLike = { currentItem?.let { save.toggleLike(it) } },
                    onShare = { currentItem?.let { context.shareReel(it) } },
                    onSave = { currentItem?.let { saveTarget = it } },
                    onOpenMenu = { menuOpen = true },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(end = RAIL_EDGE_PADDING, bottom = RAIL_BOTTOM_PADDING),
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = RAIL_EDGE_PADDING, bottom = RAIL_BOTTOM_PADDING),
                    verticalArrangement = Arrangement.spacedBy(RAIL_GAP),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    RailButton(
                        onClick = onRefresh,
                        enabled = !isRefreshing,
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh",
                                tint = Color.White,
                                modifier = Modifier.size(RAIL_ICON_SIZE),
                            )
                        }
                    }

                    RailButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (muted) HoriIcons.VolumeOff else HoriIcons.VolumeUp,
                            contentDescription = if (muted) "Unmute" else "Mute",
                            tint = Color.White,
                            modifier = Modifier.size(RAIL_ICON_SIZE),
                        )
                    }
                }


            }
        }
    }

    if (menuOpen) {
        ModalBottomSheet(
            onDismissRequest = { menuOpen = false },
            containerColor = Color(0xFF141419),
            contentColor = Color.White,
        ) {
            MenuRow(
                icon = HoriIcons.Collections,
                label = "Saved groups",
                onClick = {
                    menuOpen = false
                    onOpenLibrary()
                },
            )
            MenuRow(
                icon = Icons.Outlined.Settings,
                label = "Settings",
                onClick = {
                    menuOpen = false
                    onOpenSettings()
                },
            )
            if (currentItem != null) {
                MenuRow(
                    icon = Icons.Filled.Delete,
                    label = "Delete this file",
                    tint = Color(0xFFFF6B6B),
                    onClick = {
                        menuOpen = false
                        deleteTarget = currentItem
                    },
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
    deleteTarget?.let { target ->
        DeleteConfirmDialog(
            item = target,
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                onDelete(target)
            },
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
    liked: Boolean,
    saved: Boolean,
    enabled: Boolean,
    onToggleLike: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(RAIL_GAP),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RailButton(onClick = onToggleLike, enabled = enabled) {
            Icon(
                imageVector = if (liked) HoriIcons.Heart else HoriIcons.HeartOutline,
                contentDescription = if (liked) "Unlike" else "Like",
                tint = if (liked) Color(0xFFFF2D55) else Color.White,
                modifier = Modifier.size(RAIL_ICON_SIZE),
            )
        }
        RailButton(onClick = onShare, enabled = enabled) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = "Share",
                tint = Color.White,
                modifier = Modifier.size(RAIL_ICON_SIZE),
            )
        }
        RailButton(onClick = onSave, enabled = enabled) {
            Icon(
                imageVector = if (saved) HoriIcons.Bookmark else HoriIcons.BookmarkBorder,
                contentDescription = if (saved) "Saved" else "Save",
                tint = Color.White,
                modifier = Modifier.size(RAIL_ICON_SIZE),
            )
        }
        RailButton(onClick = onOpenMenu) {
            Icon(
                imageVector = HoriIcons.Menu,
                contentDescription = "More",
                tint = Color.White,
                modifier = Modifier.size(RAIL_ICON_SIZE),
            )
        }
    }
}

@Composable
private fun RailButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = tween(durationMillis = 110),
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
        modifier = modifier
            .size(RAIL_BUTTON_SIZE)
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

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint,
        )
    }
}
@Composable
private fun DeleteConfirmDialog(
    item: ReelMedia,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1B22),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.8f),
        title = { Text("Delete file?") },
        text = {
            Text(
                "\"${item.name}\" will be permanently deleted from your device. " +
                    "This cannot be undone.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = Color(0xFFFF6B6B))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
