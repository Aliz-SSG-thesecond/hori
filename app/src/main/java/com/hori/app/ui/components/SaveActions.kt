package com.hori.app.ui.components

import com.hori.app.data.ReelMedia
import com.hori.app.data.SavedGroup

/**
 * Everything the save sheet needs, bundled so the same UI can be driven from
 * the folders feed or the library feed. Likes ride along here too, so adding
 * them did not require a second parameter threaded through every screen.
 */
class SaveActions(
    val groups: List<SavedGroup>,
    val savedUris: Set<String>,
    val likedUris: Set<String>,
    val toggle: suspend (ReelMedia, Long) -> Unit,
    val createGroupAndSave: suspend (String, ReelMedia) -> Unit,
    val loadMemberships: suspend (String) -> Set<Long>,
    val toggleLike: (ReelMedia) -> Unit,
)
