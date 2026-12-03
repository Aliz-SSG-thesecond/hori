package com.hori.app.data

/** Which reels the feed shows. */
enum class MediaFilter {
    ALL,
    VIDEOS,
    PHOTOS;

    fun matches(item: ReelMedia): Boolean = when (this) {
        ALL -> true
        VIDEOS -> item.kind == MediaKind.VIDEO
        PHOTOS -> item.kind == MediaKind.IMAGE
    }

    val storageValue: String
        get() = when (this) {
            ALL -> "all"
            VIDEOS -> "video"
            PHOTOS -> "image"
        }

    companion object {
        fun fromStorage(raw: String?): MediaFilter = when (raw) {
            "video" -> VIDEOS
            "image" -> PHOTOS
            else -> ALL
        }
    }
}

/** Playback order for the feed. */
enum class MediaSort {
    RANDOM,
    NEWEST,
    OLDEST,
    NAME;

    val storageValue: String
        get() = when (this) {
            RANDOM -> "random"
            NEWEST -> "newest"
            OLDEST -> "oldest"
            NAME -> "name"
        }

    companion object {
        fun fromStorage(raw: String?): MediaSort = when (raw) {
            "newest" -> NEWEST
            "oldest" -> OLDEST
            "name" -> NAME
            else -> RANDOM
        }
    }
}
