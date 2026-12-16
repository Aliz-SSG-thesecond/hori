package com.hori.app.playback

import android.content.Context
import android.view.ViewGroup
import androidx.media3.ui.PlayerView

/**
 * Reuses a small number of [PlayerView]s across pages.
 *
 * The pager composes a couple of neighbour pages, and each one used to inflate
 * its own PlayerView (and therefore its own SurfaceView). Swiping a lot churned
 * through surfaces, which is expensive to create and keeps the decoders busy.
 * Recycling keeps the surface count bounded while each page still detaches the
 * player on release.
 */
class PlayerViewPool(private val context: Context) {
    private val idle = ArrayDeque<PlayerView>()

    fun acquire(): PlayerView = idle.removeLastOrNull() ?: build()

    fun release(view: PlayerView) {
        view.setPlayer(null)
        (view.parent as? ViewGroup)?.removeView(view)
        if (idle.size < MAX_IDLE) {
            idle.addLast(view)
        }
    }

    fun releaseAll() {
        idle.clear()
    }

    private fun build(): PlayerView = PlayerView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        useController = false
        setBackgroundColor(android.graphics.Color.BLACK)
    }

    private companion object {
        const val MAX_IDLE = 2
    }
}
