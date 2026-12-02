package com.hori.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Room-backed store for saved groups and their items.
 *
 * Saves are snapshots: everything needed to display a group is copied in at
 * save time, so group playback never depends on the folders still being around.
 */
class SavedRepository(
    private val db: HoriDatabase,
    private val dao: SavedDao,
) {

    val groups: Flow<List<SavedGroup>> =
        dao.observeGroups().map { rows -> rows.map { it.toDomain() } }

    val savedUris: Flow<Set<String>> =
        dao.observeSavedUris().map { it.toSet() }

    fun group(id: Long): Flow<SavedGroupEntity?> =
        dao.observeGroup(id).map { it.firstOrNull() }

    fun items(groupId: Long): Flow<List<ReelMedia>> =
        dao.observeItems(groupId).map { rows -> rows.mapNotNull { it.toReelMedia() } }

    suspend fun memberships(uri: String): Set<Long> = dao.groupIdsFor(uri).toSet()

    suspend fun ensureDefaultGroup() {
        if (dao.defaultGroup() == null) {
            dao.insertGroup(
                SavedGroupEntity(
                    name = DEFAULT_GROUP_NAME,
                    isDefault = true,
                    shuffleSeed = System.nanoTime(),
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    suspend fun setSaved(item: ReelMedia, groupId: Long, saved: Boolean) {
        if (saved) {
            dao.insertItem(item.toEntity(groupId))
        } else {
            dao.deleteItem(groupId, item.uri)
        }
    }

    suspend fun toggle(item: ReelMedia, groupId: Long) {
        db.withTransaction {
            if (dao.isSaved(groupId, item.uri)) {
                dao.deleteItem(groupId, item.uri)
            } else {
                dao.insertItem(item.toEntity(groupId))
            }
        }
    }

    suspend fun createGroup(name: String): Long {
        val clean = sanitize(name)
        require(clean.isNotEmpty()) { "Group name must not be blank" }
        return dao.insertGroup(
            SavedGroupEntity(
                name = clean,
                isDefault = false,
                shuffleSeed = System.nanoTime(),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun renameGroup(id: Long, name: String) {
        val clean = sanitize(name)
        if (clean.isNotEmpty()) dao.renameGroup(id, clean)
    }

    suspend fun deleteGroup(id: Long) = dao.deleteGroup(id)

    /** Number of saved items that came from the given SAF tree. */
    suspend fun countInTree(treeUri: String): Long =
        dao.countUnderPrefix(treeUri.documentPrefix())

    /** Drops every saved item that came from the given SAF tree. */
    suspend fun deleteUnderTree(treeUri: String) =
        dao.deleteUnderPrefix(treeUri.documentPrefix())

    /** Drops every saved reference to a file that no longer exists. */
    suspend fun deleteUri(uri: String) = dao.deleteByUri(uri)

    private fun sanitize(name: String): String = name.trim().replace('\n', ' ').take(MAX_GROUP_NAME)

    companion object {
        const val DEFAULT_GROUP_NAME = "Saved"
        private const val MAX_GROUP_NAME = 48
    }
}

private fun SavedGroupRow.toDomain(): SavedGroup = SavedGroup(
    id = id,
    name = name,
    isDefault = isDefault,
    shuffleSeed = shuffleSeed,
    count = itemCount.toInt(),
    coverUri = coverUri,
)

private fun ReelMedia.toEntity(groupId: Long): SavedItemEntity = SavedItemEntity(
    groupId = groupId,
    uri = uri,
    name = name,
    folder = folder,
    kind = kind.name,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    lastModified = lastModified,
    savedAt = System.currentTimeMillis(),
)

private fun SavedItemEntity.toReelMedia(): ReelMedia? {
    val mediaKind = runCatching { MediaKind.valueOf(kind) }.getOrNull() ?: return null
    return ReelMedia(
        uri = uri,
        name = name,
        folder = folder,
        kind = mediaKind,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        lastModified = lastModified,
    )
}
