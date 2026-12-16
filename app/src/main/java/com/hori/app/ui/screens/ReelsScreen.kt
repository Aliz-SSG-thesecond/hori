package com.hori.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hori.app.R
import com.hori.app.data.MediaFilter
import com.hori.app.data.MediaSort
import com.hori.app.data.ReelMedia
import com.hori.app.ui.components.ReelFeed
import com.hori.app.ui.components.SaveActions
import com.hori.app.ui.icons.HoriIcons

@Composable
fun ReelsScreen(
    media: List<ReelMedia>,
    muted: Boolean,
    scanning: Boolean,
    refreshing: Boolean,
    refreshGeneration: Long = 0L,
    reshuffleTick: Long = 0L,
    hasSources: Boolean,
    save: SaveActions,
    onRefresh: () -> Unit,
    onToggleMute: () -> Unit,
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
) {
    if (media.isEmpty()) {
        EmptyReels(
            scanning = scanning,
            hasSources = hasSources,
            filter = filter,
            onClearFilter = { onFilterChange(MediaFilter.ALL) },
            onOpenSettings = onOpenSettings,
        )
        return
    }

    ReelFeed(
        media = media,
        muted = muted,
        isRefreshing = refreshing,
        refreshGeneration = refreshGeneration,
        reshuffleTick = reshuffleTick,
        onRefresh = onRefresh,
        onToggleMute = onToggleMute,
        save = save,
        onOpenLibrary = onOpenLibrary,
        onOpenSettings = onOpenSettings,
        onDelete = onDelete,
        initialUri = initialUri,
        onCurrentChanged = onCurrentChanged,
        filter = filter,
        sort = sort,
        onFilterChange = onFilterChange,
        onSortChange = onSortChange,
        lostFolderCount = lostFolderCount,
        watchedUris = watchedUris,
        onWatched = onWatched,
    )
}

@Composable
private fun EmptyReels(
    scanning: Boolean,
    hasSources: Boolean,
    filter: MediaFilter,
    onClearFilter: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp),
        ) {
            if (scanning) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onBackground,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.empty_scanning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Icon(
                    imageVector = HoriIcons.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    text = stringResource(
                        when {
                            hasSources && filter == MediaFilter.VIDEOS -> R.string.empty_no_videos
                            hasSources && filter == MediaFilter.PHOTOS -> R.string.empty_no_photos
                            hasSources -> R.string.empty_nothing
                            else -> R.string.empty_no_folders
                        },
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(
                        when {
                            hasSources && filter == MediaFilter.VIDEOS ->
                                R.string.empty_no_videos_body
                            hasSources && filter == MediaFilter.PHOTOS ->
                                R.string.empty_no_photos_body
                            hasSources -> R.string.empty_folder_body
                            else -> R.string.empty_no_folder_body
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                if (hasSources && filter != MediaFilter.ALL) {
                    Button(onClick = onClearFilter) {
                        Text(stringResource(R.string.show_all_media))
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Button(onClick = onOpenSettings) {
                    Text(stringResource(R.string.manage_folders))
                }
            }
        }
    }
}
