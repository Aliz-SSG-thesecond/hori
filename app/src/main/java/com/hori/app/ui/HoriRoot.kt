package com.hori.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hori.app.R
import com.hori.app.ui.components.SaveActions
import com.hori.app.ui.screens.GroupFeedScreen
import com.hori.app.ui.screens.GroupsScreen
import com.hori.app.ui.screens.OnboardingScreen
import com.hori.app.ui.screens.ReelsScreen
import com.hori.app.ui.screens.SettingsScreen
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

private enum class Route { Reels, Settings, Library, GroupFeed }

/** Minimum time the splash stays up so it is visible on very fast cold starts. */
private const val SPLASH_MIN_MS = 650L
private const val SPLASH_FADE_MS = 320

/**
 * Four destinations, no navigation library: onboarding until the user has
 * picked a folder, then the reels feed, with settings and the saved-groups
 * library pushed over it. A group feed sits on top of the library.
 */
@Composable
fun HoriRoot(viewModel: ReelsViewModel = viewModel()) {
    val onboarded by viewModel.onboarded.collectAsStateWithLifecycle()
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val media by viewModel.media.collectAsStateWithLifecycle()
    val muted by viewModel.muted.collectAsStateWithLifecycle()
    val scanning by viewModel.scanning.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val refreshGeneration by viewModel.refreshGeneration.collectAsStateWithLifecycle()
    val reshuffleTick by viewModel.reshuffleTick.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val savedUris by viewModel.savedUris.collectAsStateWithLifecycle()
    val likedUris by viewModel.liked.collectAsStateWithLifecycle()
    val groupRefreshing by viewModel.groupRefreshing.collectAsStateWithLifecycle()
    val lastReelUri by viewModel.lastReelUri.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val sort by viewModel.sort.collectAsStateWithLifecycle()
    val lostFolders by viewModel.lostFolders.collectAsStateWithLifecycle()
    val watched by viewModel.watched.collectAsStateWithLifecycle()

    val context = LocalContext.current
    LaunchedEffect(Unit) {
        viewModel.deleteEvents.collect { deleted ->
            Toast.makeText(
                context,
                context.getString(
                    if (deleted) R.string.file_deleted else R.string.folder_delete_not_allowed,
                ),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    // Hold a branded splash until the first state lands and a minimum time has
    // passed, so it is actually visible even when startup is instant.
    var splashMinElapsed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPLASH_MIN_MS)
        splashMinElapsed = true
    }
    val showSplash = onboarded == null || !splashMinElapsed

    var route by rememberSaveable { mutableStateOf(Route.Reels) }
    var activeGroupId by rememberSaveable { mutableStateOf<Long?>(null) }
    // Where Settings returns to: whichever feed opened it.
    var settingsReturn by rememberSaveable { mutableStateOf(Route.Reels) }

    val saveActions = SaveActions(
        groups = groups.orEmpty(),
        savedUris = savedUris,
        likedUris = likedUris,
        toggle = viewModel::toggleSaved,
        createGroupAndSave = viewModel::createGroupAndSave,
        loadMemberships = viewModel::loadMemberships,
        toggleLike = viewModel::toggleLike,
    )

    BackHandler(enabled = route == Route.Settings) { route = settingsReturn }
    BackHandler(enabled = route == Route.Library) { route = Route.Reels }
    BackHandler(enabled = route == Route.GroupFeed) { route = Route.Library }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        when (onboarded) {
            null -> Unit

            false -> OnboardingScreen(
                folders = sources,
                media = media,
                scanning = scanning,
                onAddFolder = viewModel::addSource,
                onRemoveFolder = viewModel::removeSource,
                onStart = {
                    viewModel.completeOnboarding()
                    route = Route.Reels
                },
            )

            true -> when (route) {
                Route.Settings -> SettingsScreen(
                    folders = sources,
                    media = media,
                    scanning = scanning,
                    muted = muted,
                    onAddFolder = viewModel::addSource,
                    onRemoveFolder = viewModel::removeSource,
                    onToggleMuted = viewModel::setMuted,
                    onRescan = viewModel::refresh,
                    onCountSaved = viewModel::savedCountInFolder,
                    lostFolders = lostFolders.map { it.uri }.toSet(),
                    onBack = { route = settingsReturn },
                )

                Route.Library -> GroupsScreen(
                    groups = groups,
                    onOpen = { id ->
                        activeGroupId = id
                        route = Route.GroupFeed
                    },
                    onBack = { route = Route.Reels },
                    onDelete = viewModel::deleteGroup,
                    onRename = viewModel::renameGroup,
                )

                Route.GroupFeed -> {
                    val groupId = activeGroupId
                    val group = groups?.firstOrNull { it.id == groupId }
                    // If the group vanished (deleted elsewhere), fall back to the
                    // library instead of playing a feed with no name.
                    LaunchedEffect(groupId, groups) {
                        if (groupId == null || (groups != null && group == null)) {
                            activeGroupId = null
                            route = Route.Library
                        }
                    }
                    if (groupId != null && group != null) {
                        val groupMedia = remember(groupId) {
                            viewModel.groupMedia(groupId)
                        }
                        GroupFeedScreen(
                            groupName = group.name,
                            mediaFlow = groupMedia,
                            refreshing = groupRefreshing,
                            muted = muted,
                            save = saveActions,
                            onRefresh = viewModel::refreshGroup,
                            onToggleMute = { viewModel.setMuted(!muted) },
                            onOpenLibrary = { route = Route.Library },
                            onOpenSettings = {
                                settingsReturn = Route.GroupFeed
                                route = Route.Settings
                            },
                            onDelete = viewModel::deleteMedia,
                            onBack = { route = Route.Library },
                        )

                    }
                }

                Route.Reels -> ReelsScreen(
                    media = media,
                    muted = muted,
                    scanning = scanning,
                    refreshing = refreshing,
                    refreshGeneration = refreshGeneration,
                    reshuffleTick = reshuffleTick,
                    hasSources = sources.isNotEmpty(),
                    save = saveActions,
                    onRefresh = viewModel::refresh,
                    onToggleMute = { viewModel.setMuted(!muted) },
                    onOpenLibrary = { route = Route.Library },
                    onOpenSettings = {
                        settingsReturn = Route.Reels
                        route = Route.Settings
                    },
                    onDelete = viewModel::deleteMedia,
                    initialUri = lastReelUri,
                    onCurrentChanged = viewModel::setLastReelUri,
                    filter = filter,
                    sort = sort,
                    onFilterChange = viewModel::setFilter,
                    onSortChange = viewModel::setSort,
                    lostFolderCount = lostFolders.size,
                    watchedUris = watched,
                    onWatched = viewModel::markWatched,
                )
            }
        }

        AnimatedVisibility(
            visible = showSplash,
            enter = EnterTransition.None,
            exit = fadeOut(tween(durationMillis = SPLASH_FADE_MS)) +
                slideOutVertically(
                    animationSpec = tween(durationMillis = SPLASH_FADE_MS),
                    targetOffsetY = { -it / 6 },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.mipmap.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.size(148.dp),
                )
            }
        }
    }
}
