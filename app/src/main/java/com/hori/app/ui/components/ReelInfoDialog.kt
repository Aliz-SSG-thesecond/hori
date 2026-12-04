package com.hori.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.hori.app.R
import com.hori.app.data.MediaKind
import com.hori.app.data.ReelMedia
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Read-only details about one reel: what the file is, where it lives and how big
 * it is. Duration and resolution need a metadata probe, so they are fetched
 * lazily off the main thread and read "—" until they arrive, or for good when
 * the file does not expose them.
 */
@Composable
fun ReelInfoDialog(
    item: ReelMedia,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var facts by remember(item.uri) { mutableStateOf<ReelFacts?>(null) }
    LaunchedEffect(item.uri) { facts = probeFacts(context, item) }

    val unknown = stringResource(R.string.info_unknown)
    val type = stringResource(
        if (item.kind == MediaKind.VIDEO) R.string.type_video else R.string.type_photo,
    )
    val size = remember(item.sizeBytes) {
        if (item.sizeBytes > 0) Formatter.formatFileSize(context, item.sizeBytes) else null
    }
    val modified = remember(item.lastModified) {
        if (item.lastModified > 0) {
            DateFormat.getMediumDateFormat(context).format(Date(item.lastModified))
        } else {
            null
        }
    }
    val resolution = facts?.resolutionText()
    val duration = facts?.durationMs?.takeIf { it > 0 }?.let(::formatDuration)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1B22),
        titleContentColor = Color.White,
        textContentColor = Color.White.copy(alpha = 0.8f),
        title = { Text(stringResource(R.string.info_title)) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                InfoRow(stringResource(R.string.info_name), item.name)
                InfoRow(stringResource(R.string.info_type), type)
                InfoRow(stringResource(R.string.info_folder), item.folder)
                if (size != null) {
                    InfoRow(stringResource(R.string.info_size), size)
                }
                if (item.kind == MediaKind.VIDEO) {
                    InfoRow(stringResource(R.string.info_duration), duration ?: unknown)
                }
                InfoRow(stringResource(R.string.info_resolution), resolution ?: unknown)
                if (modified != null) {
                    InfoRow(stringResource(R.string.info_modified), modified)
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
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.55f),
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1.6f),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
        )
    }
}

private data class ReelFacts(
    val width: Int?,
    val height: Int?,
    val durationMs: Long?,
) {
    fun resolutionText(): String? {
        val w = width ?: return null
        val h = height ?: return null
        return "$w × $h"
    }
}

private suspend fun probeFacts(context: Context, item: ReelMedia): ReelFacts =
    withContext(Dispatchers.IO) {
        runCatching {
            when (item.kind) {
                MediaKind.VIDEO -> probeVideo(context, item.uri)
                MediaKind.IMAGE -> probeImage(context, item.uri)
            }
        }.getOrDefault(ReelFacts(width = null, height = null, durationMs = null))
    }

private fun probeVideo(context: Context, uri: String): ReelFacts {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, Uri.parse(uri))
        val width = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,
        )?.toIntOrNull()
        val height = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,
        )?.toIntOrNull()
        val rotation = retriever.extractMetadata(
            MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION,
        )?.toIntOrNull() ?: 0
        val swapped = rotation == 90 || rotation == 270
        ReelFacts(
            width = if (swapped) height else width,
            height = if (swapped) width else height,
            durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION,
            )?.toLongOrNull(),
        )
    } finally {
        retriever.release()
    }
}

private fun probeImage(context: Context, uri: String): ReelFacts {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(Uri.parse(uri))?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    }
    return ReelFacts(
        width = options.outWidth.takeIf { it > 0 },
        height = options.outHeight.takeIf { it > 0 },
        durationMs = null,
    )
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}
