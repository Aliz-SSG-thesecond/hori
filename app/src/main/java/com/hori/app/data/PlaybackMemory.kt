package com.hori.app.data

import java.util.concurrent.ConcurrentHashMap

/**
 * Session-scoped playback memory: where each reel was left, plus the speed the
 * user last picked for it.
 *
 * Kept in memory on purpose. Persisting thousands of positions would need
 * eviction, and resuming a reel from a session that ended days ago is rarely
 * what you want. Positions survive navigation and player recycling, which is
 * what the pager actually needs.
 */
object PlaybackMemory {
    private val positions = ConcurrentHashMap<String, Long>()
    private val speeds = ConcurrentHashMap<String, Float>()

    fun position(uri: String): Long? = positions[uri]?.takeIf { it > 0L }

    fun rememberPosition(uri: String, positionMs: Long) {
        if (positionMs > 0L) positions[uri] = positionMs else positions.remove(uri)
    }

    fun speed(uri: String): Float = speeds[uri] ?: 1f

    fun rememberSpeed(uri: String, speed: Float) {
        speeds[uri] = speed
    }
}
