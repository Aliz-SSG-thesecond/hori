package com.hori.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One reel the user has actually watched.
 *
 * Kept in its own table rather than in preferences: the set grows with the
 * library, and rewriting a large preference blob on every mark would be both
 * slow and wasteful. [watchedAt] lets a future pass order repeats by least
 * recently watched instead of a plain yes/no.
 */
@Entity(tableName = "watched_items")
data class WatchedItemEntity(
    @PrimaryKey val uri: String,
    val watchedAt: Long,
)
