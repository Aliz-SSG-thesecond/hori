package com.hori.app.data

enum class MediaKind { VIDEO, IMAGE }

/**
 * One playable entry in the reel feed: a video or a still image discovered in
 * one of the user's chosen folders.
 *
 * [uri] is a document uri under the granted SAF tree, so it is directly
 * consumable by ExoPlayer and Coil without any extra permission.
 */
data class ReelMedia(
    val uri: String,
    val name: String,
    val folder: String,
    val kind: MediaKind,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
)

/** A user-granted folder, persisted as its tree uri + display name. */
data class SourceFolder(
    val uri: String,
    val name: String,
)

/**
 * A saved bucket shown in the library. [count] and [coverUri] are derived from
 * the items currently stored in the group.
 */
data class SavedGroup(
    val id: Long,
    val name: String,
    val isDefault: Boolean,
    val shuffleSeed: Long,
    val count: Int,
    val coverUri: String?,
)
