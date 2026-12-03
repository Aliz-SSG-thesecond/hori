package com.hori.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.hori.app.R
import com.hori.app.data.MediaKind
import com.hori.app.data.PlaybackMemory
import com.hori.app.data.ReelMedia
import com.hori.app.playback.PlayerPool
import com.hori.app.playback.PlayerViewPool
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * One full-screen page of the reel pager.
 *
 * [active] means "this page owns audio and playback" - exactly one page in the
 * pager is active at a time, and neighbours are composed but paused so their
 * first frame is already decoded when they become active.
 */
@Composable
fun ReelPage(
    item: ReelMedia,
    index: Int,
    count: Int,
    active: Boolean,
    muted: Boolean,
    liked: Boolean,
    pool: PlayerPool,
    viewPool: PlayerViewPool,
    onToggleLike: () -> Unit,
    onSkip: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().background(Color.Black)) {
        when (item.kind) {
            MediaKind.VIDEO -> VideoReel(
                item = item,
                index = index,
                count = count,
                active = active,
                muted = muted,
                liked = liked,
                pool = pool,
                viewPool = viewPool,
                onToggleLike = onToggleLike,
                onSkip = onSkip,
            )

            MediaKind.IMAGE -> ImageReel(
                item = item,
                index = index,
                count = count,
                active = active,
                liked = liked,
                onToggleLike = onToggleLike,
                onSkip = onSkip,
            )
        }
    }
}

/** Cycling order for the speed chip. */
private val SPEEDS = floatArrayOf(0.5f, 1f, 1.5f, 2f)

/** Ken Burns drift for photo reels. */
private const val DRIFT_MILLIS = 14_000
private const val DRIFT_TARGET_SCALE = 1.06f

/**
 * Grace period before the single automatic re-prepare after a transient
 * playback error. Long enough for a decoder that was momentarily exhausted (for
 * example by the thumbnail grid) to be freed again.
 */
private const val RETRY_DELAY_MS = 300L

private fun nextSpeed(current: Float): Float {
    val index = SPEEDS.indexOfFirst { it == current }
    return SPEEDS[(if (index < 0) 1 else index + 1) % SPEEDS.size]
}

@Composable
private fun VideoReel(
    item: ReelMedia,
    index: Int,
    count: Int,
    active: Boolean,
    muted: Boolean,
    liked: Boolean,
    pool: PlayerPool,
    viewPool: PlayerViewPool,
    onToggleLike: () -> Unit,
    onSkip: () -> Unit = {},
) {
    val player = remember(item.uri) { pool.acquire() }
    val playerView = remember(item.uri) { viewPool.acquire() }
    val haptics = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current
    val posterRequest = rememberReelImageRequest(item)

    var paused by remember(item.uri) { mutableStateOf(false) }
    var ready by remember(item.uri) { mutableStateOf(false) }
    var buffering by remember(item.uri) { mutableStateOf(false) }
    var pressing by remember(item.uri) { mutableStateOf(false) }
    var holding2x by remember(item.uri) { mutableStateOf(false) }
    var progress by remember(item.uri) { mutableFloatStateOf(0f) }
    var scrubbing by remember(item.uri) { mutableStateOf(false) }
    var speed by remember(item.uri) { mutableFloatStateOf(PlaybackMemory.speed(item.uri)) }
    var heartTick by remember(item.uri) { mutableIntStateOf(0) }
    var showHeart by remember(item.uri) { mutableStateOf(false) }
    // Set when the decoder gives up on this file twice in a row (corrupt file,
    // unsupported codec, or the provider revoked the uri while it was queued).
    var failed by remember(item.uri) { mutableStateOf(false) }
    // Bumped once to re-prepare after a transient failure. Most of these are a
    // codec that was briefly unavailable, which is why the same reel plays fine
    // after a scroll away and back.
    var retryTick by remember(item.uri) { mutableIntStateOf(0) }

    DisposableEffect(item.uri) {
        onDispose {
            // Keep where they left off for the next time this page is built.
            PlaybackMemory.rememberPosition(item.uri, player.currentPosition)
            pool.release(player)
            viewPool.release(playerView)
        }
    }

    // Effect 1: install the media item only. It has no suspension point, so it
    // completes before the prepare effect below runs (effects launch in order).
    LaunchedEffect(item.uri, retryTick) {
        if (retryTick > 0) {
            failed = false
            player.stop()
            player.clearMediaItems()
        }
        // Telling Media3 the container type skips its byte-level sniffer, which
        // both starts faster and avoids misdetecting some .mkv/.hevc files.
        player.setMediaItem(
            MediaItem.Builder()
                .setUri(item.uri)
                .setMimeType(item.mimeType.takeIf { it.isNotBlank() })
                .build(),
        )
        player.repeatMode = Player.REPEAT_MODE_ONE
    }

    // Effect 2: only the active page prepares. Neighbours stay idle until they
    // become active, so a decoded media item is never prepared just to sit paused.
    LaunchedEffect(active, item.uri, retryTick) {
        if (!active) return@LaunchedEffect
        if (player.playbackState != Player.STATE_IDLE) return@LaunchedEffect
        if (retryTick > 0) {
            // Let the decoder that just rejected this file be released before
            // asking for another one.
            delay(RETRY_DELAY_MS)
            if (player.playbackState != Player.STATE_IDLE) return@LaunchedEffect
        }
        player.prepare()
        if (retryTick == 0) {
            PlaybackMemory.position(item.uri)?.let { player.seekTo(it) }
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    ready = true
                    failed = false
                }
                buffering = playbackState == Player.STATE_BUFFERING
            }

            // Without this the page just sits on a frozen poster forever with
            // no explanation, which looks like the app is broken.
            override fun onPlayerError(error: PlaybackException) {
                if (retryTick == 0) {
                    // One silent retry: a jumped-to reel often fails the first
                    // prepare because the grid just used up the decoders.
                    retryTick += 1
                } else {
                    failed = true
                    buffering = false
                }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(muted) {
        player.volume = if (muted) 0f else 1f
    }

    // Hold-to-2x: the timer starts when the finger goes down, so a drag or a
    // quick tap releases it before it fires.
    LaunchedEffect(pressing) {
        if (!pressing) return@LaunchedEffect
        delay(viewConfiguration.longPressTimeoutMillis)
        holding2x = true
        player.setPlaybackSpeed(2f)
    }

    LaunchedEffect(active, paused) {
        player.playWhenReady = active && !paused
    }

    LaunchedEffect(holding2x, speed) {
        player.setPlaybackSpeed(if (holding2x) 2f else speed)
    }

    LaunchedEffect(active, scrubbing) {
        if (!active || scrubbing) return@LaunchedEffect
        while (true) {
            val duration = player.duration
            val next = if (duration > 0L) {
                (player.currentPosition.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            // Ignore sub-pixel changes so a slowly played reel does not
            // recompose the scrubber every 200ms for nothing.
            if (abs(next - progress) >= 0.005f) progress = next
            delay(200)
        }
    }

    LaunchedEffect(heartTick) {
        if (heartTick == 0) return@LaunchedEffect
        showHeart = true
        delay(700)
        showHeart = false
    }

    val likeLabel = stringResource(R.string.action_like)
    val playLabel = stringResource(R.string.action_play)
    val pauseLabel = stringResource(R.string.action_pause)
    val pausedLabel = stringResource(R.string.reels_paused)
    val playingLabel = stringResource(R.string.reels_playing)

    val likeAction = CustomAccessibilityAction(likeLabel) {
        onToggleLike()
        true
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(item.uri) {
                    detectTapGestures(
                        onPress = {
                            pressing = true
                            tryAwaitRelease()
                            pressing = false
                            if (holding2x) {
                                holding2x = false
                                player.setPlaybackSpeed(speed)
                            }
                        },
                        onLongPress = {
                            // The hold timer above owns 2x. Having a long-press
                            // handler here stops onTap firing on release.
                        },
                        onTap = { paused = !paused },
                        onDoubleTap = {
                            onToggleLike()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            heartTick++
                        },
                    )
                }
                .semantics {
                    contentDescription = if (paused) pausedLabel else playingLabel
                    role = Role.Button
                    onClick(label = if (paused) playLabel else pauseLabel) {
                        paused = !paused
                        true
                    }
                    customActions = listOf(likeAction)
                },
        ) {
            AndroidView(
                factory = { playerView },
                update = { view ->
                    if (view.player !== player) view.setPlayer(player)
                },
                modifier = Modifier.fillMaxSize(),
            )

            // Poster under the player: covers the gap between "page composed"
            // and "first frame rendered", which is what makes swiping feel tight.
            AnimatedVisibility(
                visible = !ready,
                enter = EnterTransition.None,
                exit = fadeOut(tween(180)),
            ) {
                AsyncImage(
                    model = posterRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (buffering && active) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(36.dp),
            )
        }

        if (failed) {
            UnplayableOverlay(
                item = item,
                onSkip = onSkip,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        HeartBurst(
            visible = showHeart,
            modifier = Modifier.align(Alignment.Center),
        )

        AnimatedVisibility(
            visible = paused && ready,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(120)),
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = playLabel,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier
                    .size(72.dp)
                    .graphicsLayer { alpha = 0.9f },
            )
        }

        AnimatedVisibility(
            visible = holding2x,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Text(
                text = "2×",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .padding(top = 32.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }

        ReelOverlay(
            item = item,
            index = index,
            count = count,
            liked = liked,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpeedChip(
                    speed = speed,
                    onCycle = {
                        val next = nextSpeed(speed)
                        speed = next
                        PlaybackMemory.rememberSpeed(item.uri, next)
                    },
                )
                Spacer(Modifier.width(8.dp))
                Scrubber(
                    progress = progress,
                    onSeekStart = { scrubbing = true },
                    onSeek = { fraction ->
                        val duration = player.duration
                        if (duration > 0L) {
                            player.seekTo((fraction * duration).toLong())
                            progress = fraction
                        }
                    },
                    onSeekEnd = { scrubbing = false },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ImageReel(
    item: ReelMedia,
    index: Int,
    count: Int,
    active: Boolean,
    liked: Boolean,
    onToggleLike: () -> Unit,
    onSkip: () -> Unit = {},
) {
    val haptics = LocalHapticFeedback.current
    val likeLabel = stringResource(R.string.action_like)
    var heartTick by remember(item.uri) { mutableIntStateOf(0) }
    var showHeart by remember(item.uri) { mutableStateOf(false) }
    var failed by remember(item.uri) { mutableStateOf(false) }
    val photoRequest = rememberReelImageRequest(item)

    // Pinch-to-zoom state. Per item, so moving to the next photo always starts
    // unzoomed, and reset when this page goes inactive.
    var scale by remember(item.uri) { mutableFloatStateOf(1f) }
    var offset by remember(item.uri) { mutableStateOf(Offset.Zero) }

    // Photos behave like Instagram's photo reels: a slow, almost subliminal
    // drift rather than a hard static frame. Driving it from an Animatable (not
    // an infinite transition) means the drift stops entirely when this page is
    // not active, so the off-screen neighbours are not animating in the
    // background.
    val drift = remember(item.uri) { Animatable(1f) }
    LaunchedEffect(active, item.uri) {
        if (!active) {
            drift.snapTo(1f)
            scale = 1f
            offset = Offset.Zero
            return@LaunchedEffect
        }
        while (true) {
            drift.animateTo(DRIFT_TARGET_SCALE, tween(DRIFT_MILLIS, easing = LinearEasing))
            drift.animateTo(1f, tween(DRIFT_MILLIS, easing = LinearEasing))
        }
    }

    LaunchedEffect(heartTick) {
        if (heartTick == 0) return@LaunchedEffect
        showHeart = true
        delay(700)
        showHeart = false
    }

    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = photoRequest,
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            // A photo that cannot be decoded (corrupt file, unsupported format)
            // would otherwise just render black with no hint that anything
            // went wrong.
            onState = { state -> failed = state is AsyncImagePainter.State.Error },
            modifier = Modifier
                .fillMaxSize()
                // Read inside the layer block so the drift invalidates the layer
                // instead of recomposing the page every frame.
                .graphicsLayer {
                    scaleX = drift.value * scale
                    scaleY = drift.value * scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )

        Box(
            Modifier
                .fillMaxSize()
                // Pinch to zoom, and pan only once zoomed. At 1× no gesture is
                // consumed, so a single-finger drag still reaches the vertical
                // pager beneath this page.
                .pointerInput(item.uri) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var event: PointerEvent
                        do {
                            event = awaitPointerEvent()
                            val pointers = event.changes.count { it.pressed }
                            val zoomed = scale > 1.01f
                            if (pointers >= 2 || zoomed) {
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    val newScale = (scale * zoomChange).coerceIn(1f, 4f)
                                    val maxX = (newScale - 1f) * size.width / 2f
                                    val maxY = (newScale - 1f) * size.height / 2f
                                    offset = if (newScale <= 1f) {
                                        Offset.Zero
                                    } else {
                                        Offset(
                                            (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                            (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                        )
                                    }
                                    scale = newScale
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                        if (scale <= 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        }
                    }
                }
                .pointerInput(item.uri) {
                    detectTapGestures(
                        onDoubleTap = {
                            onToggleLike()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            heartTick++
                        },
                    )
                }
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(likeLabel) {
                            onToggleLike()
                            true
                        },
                    )
                },
        )

        HeartBurst(
            visible = showHeart,
            modifier = Modifier.align(Alignment.Center),
        )

        if (failed) {
            UnplayableOverlay(
                item = item,
                onSkip = onSkip,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        ReelOverlay(
            item = item,
            index = index,
            count = count,
            liked = liked,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

/**
 * Explains why a reel did not play, and offers the one useful action: move on.
 *
 * Manual rather than auto-skip: silently jumping on its own would be
 * disorienting, and a folder of broken files would race through the whole feed.
 */
@Composable
private fun UnplayableOverlay(
    item: ReelMedia,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(24.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = Color(0xFFFFC66D),
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.unplayable_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.7f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onSkip) {
            Text(stringResource(R.string.action_skip), color = Color.White)
        }
    }
}

@Composable
private fun HeartBurst(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(120)) +
            scaleIn(initialScale = 0.35f, animationSpec = tween(220)),
        exit = fadeOut(tween(220)) +
            scaleOut(targetScale = 1.4f, animationSpec = tween(220)),
    ) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = Color(0xFFFF2D55),
            modifier = Modifier.size(112.dp),
        )
    }
}

@Composable
private fun ReelOverlay(
    item: ReelMedia,
    index: Int,
    count: Int,
    liked: Boolean,
    modifier: Modifier = Modifier,
    scrubber: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.72f),
                ),
            )
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 12.dp, top = 56.dp, bottom = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (count > 0) {
                        stringResource(R.string.reel_position, item.folder, index + 1, count)
                    } else {
                        item.folder
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.name.substringBeforeLast('.'),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (scrubber != null) {
            Spacer(Modifier.height(4.dp))
            scrubber()
        }
    }
}

@Composable
private fun SpeedChip(speed: Float, onCycle: () -> Unit) {
    val label = if (speed == speed.toInt().toFloat()) "${speed.toInt()}×" else "$speed×"
    val description = stringResource(R.string.speed_description, label)
    Text(
        text = label,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                onClickLabel = stringResource(R.string.speed_change_label),
                onClick = onCycle,
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .semantics {
                contentDescription = description
            },
    )
}

/**
 * Thin, draggable progress line. Tap-to-pause lives on the page above it, so
 * this only claims horizontal drags. TalkBack reads it as a progress bar.
 */
@Composable
private fun Scrubber(
    progress: Float,
    onSeekStart: () -> Unit,
    onSeek: (Float) -> Unit,
    onSeekEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableIntStateOf(1) }
    val positionLabel = stringResource(R.string.playback_position)

    Box(
        modifier = modifier
            .height(24.dp)
            .progressSemantics(progress)
            .semantics { contentDescription = positionLabel }
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        onSeekStart()
                        onSeek((offset.x / widthPx).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onSeek((change.position.x / widthPx).coerceIn(0f, 1f))
                    },
                    onDragEnd = { onSeekEnd() },
                    onDragCancel = { onSeekEnd() },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(Color.White.copy(alpha = 0.3f)),
        )
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(Color.White),
        )
    }
}
