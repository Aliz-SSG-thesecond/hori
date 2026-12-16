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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.imageLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.hori.app.data.MediaFilter
import com.hori.app.data.MediaSort
import com.hori.app.R
import com.hori.app.data.ReelMedia
import com.hori.app.data.shareReel
import com.hori.app.playback.PlayerPool
import com.hori.app.playback.PlayerViewPool
import com.hori.app.ui.icons.HoriIcons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator

/** How long a reel must stay on screen before it counts as watched. */
private const val WATCH_MARK_MS = 1_500L

/**
 * Rail geometry. Buttons keep the 48dp minimum touch target; the gap is trimmed
 * so a thumb can still find each control without bleeding into the next.
 */
private val RAIL_BUTTON_SIZE = 48.dp
private val RAIL_ICON_SIZE = 20.dp
private val RAIL_GAP = 8.dp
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
    reshuffleTick: Long = 0L,
    onRefresh: () -> Unit,
    onToggleMute: () -> Unit,
    save: SaveActions,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
    onDelete: (ReelMedia) -> Unit,
    initialUri: String? = null,
    onCurrentChanged: (String) -> Unit = {},
    filter: MediaFilter = MediaFilter.ALL,
    sort: MediaSort = MediaSort.RANDOM,
    onFilterChange: (MediaFilter) -> Unit = {},
    onSortChange: (MediaSort) -> Unit = {},
    lostFolderCount: Int = 0,
    watchedUris: Set<String> = emptySet(),
    onWatched: (ReelMedia) -> Unit = {},
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val pool = remember { PlayerPool(context) }
    val viewPool = remember { PlayerViewPool(context) }
    DisposableEffect(pool, viewPool) {
        onDispose {
            pool.releaseAll()
            viewPool.releaseAll()
        }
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

    // Rebuild the state only when the feed must start over (the initial order
    // landing, or a filter/sort change); a plain refresh reshuffles in place
    // and keeps the current page. Start on the remembered reel directly, so
    // returning from Settings / Saved groups shows the same reel on the first
    // frame instead of flashing the top of the list and then scrolling.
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
    // Declared before the watch-tracking effect reads it.
    var gridOpen by remember { mutableStateOf(false) }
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

    // Keep the same reel in view while a scan grows the list underneath. The
    // pager keys by uri, but its index would still point at a different reel
    // once earlier items are inserted, so follow the pinned uri explicitly.
    val pinnedUri = remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            // Read the latest list: this effect outlives many media updates, so
            // capturing `media` here would pin a reel from a stale page.
            latestMedia.getOrNull(page)?.let { pinnedUri.value = it.uri }
        }
    }
    // A refresh reshuffles the feed in place. Dropping the anchor makes the
    // effect below adopt whatever now sits on the current page instead of
    // chasing the old reel to its new index, so the viewport never moves.
    LaunchedEffect(reshuffleTick) {
        if (reshuffleTick > 0L) pinnedUri.value = null
    }
    LaunchedEffect(media) {
        if (pagerState.isScrollInProgress) return@LaunchedEffect
        val uri = pinnedUri.value
        if (uri == null) {
            // Fresh pager, or a reshuffle that just settled: adopt whatever is
            // on screen now that the list is current, and remember it.
            media.getOrNull(pagerState.currentPage)?.let {
                pinnedUri.value = it.uri
                latestOnCurrent(it.uri)
            }
            return@LaunchedEffect
        }
        val newIndex = media.indexOfFirst { it.uri == uri }
        if (newIndex >= 0) {
            if (newIndex != pagerState.currentPage) pagerState.scrollToPage(newIndex)
        } else {
            // The pinned reel left the list (deleted, or filtered out). The
            // pager keeps its index, which now shows the next reel; re-pin to
            // that one so a later list change cannot yank the user elsewhere.
            media.getOrNull(pagerState.currentPage)?.let { pinnedUri.value = it.uri }
        }
    }

    // Mark a reel as watched only once it has actually been on screen for a
    // beat. Keying on `settledPage` means a fast fling never marks the reels it
    // flies past, and the delay is cancelled the moment the page moves on.
    val latestOnWatched by rememberUpdatedState(onWatched)
    LaunchedEffect(pagerState, pagerState.settledPage, gridOpen, media.size) {
        if (gridOpen) return@LaunchedEffect
        val page = pagerState.settledPage
        val item = media.getOrNull(page) ?: return@LaunchedEffect
        delay(WATCH_MARK_MS)
        if (pagerState.settledPage == page) latestOnWatched(item)
    }

    // Warm only the poster of the page about to be shown, so its first frame is
    // a decoded bitmap instead of a MediaMetadataRetriever stall, without
    // decoding neighbours that may never be reached.
    val screenSize = rememberScreenSizePx()
    val posterUri = media.getOrNull(pagerState.currentPage)?.uri
    LaunchedEffect(posterUri) {
        val item = media.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
        context.imageLoader.enqueue(
            reelImageRequest(context, item, screenSize.width, screenSize.height),
        )
    }

    var saveTarget by remember { mutableStateOf<ReelMedia?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ReelMedia?>(null) }
    var infoTarget by remember { mutableStateOf<ReelMedia?>(null) }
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
                active = foreground && !scrolling && !gridOpen && index == currentPage,
                muted = muted,
                liked = item.uri in save.likedUris,
                pool = pool,
                viewPool = viewPool,
                onToggleLike = { save.toggleLike(item) },
                onSkip = {
                    if (media.size > 1) {
                        scope.launch {
                            pagerState.animateScrollToPage((index + 1) % media.size)
                        }
                    }
                },
            )
        }


        header()

        // A folder grant can be revoked by the user or the OS (cleared data,
        // removed SD card). Say so up front instead of showing a mysteriously
        // shorter feed.
        if (lostFolderCount > 0) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF3A2C12))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = Color(0xFFFFC66D),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (lostFolderCount == 1) {
                        stringResource(R.string.lost_folders_one)
                    } else {
                        stringResource(R.string.lost_folders_many, lostFolderCount)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                )
            }
        }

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
                                contentDescription = stringResource(R.string.refresh),
                                tint = Color.White,
                                modifier = Modifier.size(RAIL_ICON_SIZE),
                            )
                        }
                    }

                    RailButton(onClick = onToggleMute) {
                        Icon(
                            imageVector = if (muted) HoriIcons.VolumeOff else HoriIcons.VolumeUp,
                            contentDescription = if (muted) {
                                stringResource(R.string.unmute)
                            } else {
                                stringResource(R.string.mute)
                            },
                            tint = Color.White,
                            modifier = Modifier.size(RAIL_ICON_SIZE),
                        )
                    }
                }


            }
        }

        if (gridOpen) {
            ReelGrid(
                media = media,
                currentIndex = currentPage,
                watchedUris = watchedUris,
                onJump = { target ->
                    gridOpen = false
                    scope.launch { pagerState.scrollToPage(target) }
                },
                onDismiss = { gridOpen = false },
            )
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
                label = stringResource(R.string.menu_saved_groups),
                onClick = {
                    menuOpen = false
                    onOpenLibrary()
                },
            )
            MenuRow(
                icon = Icons.Outlined.Settings,
                label = stringResource(R.string.menu_settings),
                onClick = {
                    menuOpen = false
                    onOpenSettings()
                },
            )
            MenuRow(
                icon = HoriIcons.Filter,
                label = stringResource(R.string.menu_filter_sort),
                onClick = {
                    menuOpen = false
                    filterOpen = true
                },
            )
            MenuRow(
                icon = HoriIcons.Grid,
                label = stringResource(R.string.menu_browse_grid),
                onClick = {
                    menuOpen = false
                    gridOpen = true
                },
            )
            if (currentItem != null) {
                MenuRow(
                    icon = Icons.Outlined.Info,
                    label = stringResource(R.string.menu_info),
                    onClick = {
                        menuOpen = false
                        infoTarget = currentItem
                    },
                )
                MenuRow(
                    icon = Icons.Filled.Delete,
                    label = stringResource(R.string.menu_delete_file),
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

    infoTarget?.let { target ->
        ReelInfoDialog(
            item = target,
            onDismiss = { infoTarget = null },
        )
    }

    saveTarget?.let { target ->
        SaveSheet(
            item = target,
            save = save,
            onDismiss = { saveTarget = null },
        )
    }

    if (filterOpen) {
        FilterSortDialog(
            filter = filter,
            sort = sort,
            onFilterChange = onFilterChange,
            onSortChange = onSortChange,
            onDismiss = { filterOpen = false },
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
                contentDescription = if (liked) {
                    stringResource(R.string.action_unlike)
                } else {
                    stringResource(R.string.action_like)
                },
                tint = if (liked) Color(0xFFFF2D55) else Color.White,
                modifier = Modifier.size(RAIL_ICON_SIZE),
            )
        }
        RailButton(onClick = onShare, enabled = enabled) {
            Icon(
                imageVector = Icons.Outlined.Share,
                contentDescription = stringResource(R.string.action_share),
                tint = Color.White,
                modifier = Modifier.size(RAIL_ICON_SIZE),
            )
        }
        RailButton(onClick = onSave, enabled = enabled) {
            Icon(
                imageVector = if (saved) HoriIcons.Bookmark else HoriIcons.BookmarkBorder,
                contentDescription = if (saved) {
                    stringResource(R.string.action_saved)
                } else {
                    stringResource(R.string.action_save)
                },
                tint = Color.White,
                modifier = Modifier.size(RAIL_ICON_SIZE),
            )
        }
        RailButton(onClick = onOpenMenu) {
            Icon(
                imageVector = HoriIcons.Menu,
                contentDescription = stringResource(R.string.action_more),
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
        title = { Text(stringResource(R.string.delete_file_title)) },
        text = {
            Text(stringResource(R.string.delete_file_body, item.name))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_delete), color = Color(0xFFFF6B6B))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun FilterSortDialog(
    filter: MediaFilter,
    sort: MediaSort,
    onFilterChange: (MediaFilter) -> Unit,
    onSortChange: (MediaSort) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1B22),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.85f),
        title = { Text(stringResource(R.string.filter_sort_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.filter_show),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f),
                )
                ChoiceRow(stringResource(R.string.filter_all), filter == MediaFilter.ALL) {
                    onFilterChange(MediaFilter.ALL)
                }
                ChoiceRow(stringResource(R.string.filter_videos), filter == MediaFilter.VIDEOS) {
                    onFilterChange(MediaFilter.VIDEOS)
                }
                ChoiceRow(stringResource(R.string.filter_photos), filter == MediaFilter.PHOTOS) {
                    onFilterChange(MediaFilter.PHOTOS)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.sort_order),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.7f),
                )
                ChoiceRow(stringResource(R.string.sort_random), sort == MediaSort.RANDOM) {
                    onSortChange(MediaSort.RANDOM)
                }
                ChoiceRow(stringResource(R.string.sort_newest), sort == MediaSort.NEWEST) {
                    onSortChange(MediaSort.NEWEST)
                }
                ChoiceRow(stringResource(R.string.sort_oldest), sort == MediaSort.OLDEST) {
                    onSortChange(MediaSort.OLDEST)
                }
                ChoiceRow(stringResource(R.string.sort_name), sort == MediaSort.NAME) {
                    onSortChange(MediaSort.NAME)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_done))
            }
        },
    )
}

@Composable
private fun ChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
        )
    }
}
