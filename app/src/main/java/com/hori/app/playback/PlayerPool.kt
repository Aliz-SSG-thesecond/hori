package com.hori.app.playback

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer

/**
 * A small lease-based pool of ExoPlayers.
 *
 * Why a pool instead of one shared player: swapping media items on a single
 * player blanks the surface for a beat and forces a fresh decoder on every
 * swipe. One player per composed page keeps neighbours prepared, so a swipe
 * lands on an already-rendered frame.
 *
 * Why leasing instead of `index % N`: while a fling settles the pager can hold
 * more pages than the steady-state window, which makes index maths collide and
 * two pages end up sharing a player. Leasing keeps ownership unambiguous.
 *
 * The idle side is capped: a long fling composes a burst of pages that all
 * dispose, and without a cap every one of them would park a full ExoPlayer
 * (decoders included) in memory for the rest of the session.
 */
class PlayerPool(context: Context) {

    private val appContext = context.applicationContext
    private val idle = ArrayDeque<ExoPlayer>()
    private val leased = mutableSetOf<ExoPlayer>()

    fun acquire(): ExoPlayer {
        val player = idle.removeFirstOrNull() ?: build()
        leased += player
        return player
    }

    fun release(player: ExoPlayer) {
        if (!leased.remove(player)) return
        player.pause()
        player.stop()
        player.clearMediaItems()
        player.setPlaybackSpeed(1f)
        player.volume = 0f
        idle.addLast(player)
        // Only the steady-state window is worth keeping warm; anything beyond it
        // is a fling artefact and should give its codecs back.
        while (idle.size > MAX_IDLE) {
            idle.removeFirst().release()
        }
    }

    fun releaseAll() {
        leased.forEach { it.release() }
        idle.forEach { it.release() }
        leased.clear()
        idle.clear()
    }

    private fun build(): ExoPlayer =
        ExoPlayer.Builder(appContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            // Local files need none of the streaming defaults (50s of buffer,
            // 2.5s before playback). Tight, shallow buffers start faster and
            // hold far less memory, which matters when three players coexist.
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        /* minBufferMs = */ 2_000,
                        /* maxBufferMs = */ 10_000,
                        /* bufferForPlaybackMs = */ 500,
                        /* bufferForPlaybackAfterRebufferMs = */ 1_000,
                    )
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build(),
            )
            .build()

    private companion object {
        /**
         * Only one parked player. The pager already keeps the current page and
         * its neighbour leased; anything else lingering in the idle deque was a
         * fling artefact that cost a decoder for the rest of the session.
         */
        const val MAX_IDLE = 1
    }
}
