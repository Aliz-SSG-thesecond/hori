package com.hori.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Projection for the group list: name plus a cover thumbnail and item count. */
data class SavedGroupRow(
    val id: Long,
    val name: String,
    val isDefault: Boolean,
    val shuffleSeed: Long,
    val itemCount: Long,
    val coverUri: String?,
)

@Dao
interface SavedDao {

    @Query(
        """
        SELECT g.id, g.name, g.isDefault, g.shuffleSeed,
               (SELECT COUNT(*) FROM saved_items i WHERE i.groupId = g.id) AS itemCount,
               (SELECT i.uri FROM saved_items i WHERE i.groupId = g.id
                    ORDER BY i.savedAt DESC LIMIT 1) AS coverUri
        FROM saved_groups g
        ORDER BY g.isDefault DESC, g.createdAt ASC
        """,
    )
    fun observeGroups(): Flow<List<SavedGroupRow>>

    @Query("SELECT * FROM saved_groups WHERE id = :id LIMIT 1")
    fun observeGroup(id: Long): Flow<List<SavedGroupEntity>>

    @Query("SELECT * FROM saved_groups WHERE isDefault = 1 LIMIT 1")
    suspend fun defaultGroup(): SavedGroupEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertGroup(group: SavedGroupEntity): Long

    @Query("UPDATE saved_groups SET name = :name WHERE id = :id")
    suspend fun renameGroup(id: Long, name: String)

    /** The default group can never be deleted; the clause makes that a no-op. */
    @Query("DELETE FROM saved_groups WHERE id = :id AND isDefault = 0")
    suspend fun deleteGroup(id: Long)

    @Query("SELECT * FROM saved_items WHERE groupId = :groupId ORDER BY savedAt DESC")
    fun observeItems(groupId: Long): Flow<List<SavedItemEntity>>

    @Query("SELECT DISTINCT uri FROM saved_items")
    fun observeSavedUris(): Flow<List<String>>

    @Query("SELECT groupId FROM saved_items WHERE uri = :uri")
    suspend fun groupIdsFor(uri: String): List<Long>

    @Query("SELECT EXISTS(SELECT 1 FROM saved_items WHERE groupId = :groupId AND uri = :uri)")
    suspend fun isSaved(groupId: Long, uri: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: SavedItemEntity)

    @Query("DELETE FROM saved_items WHERE groupId = :groupId AND uri = :uri")
    suspend fun deleteItem(groupId: Long, uri: String)
    /** Removes every save that points at [uri], across all groups. */
    @Query("DELETE FROM saved_items WHERE uri = :uri")
    suspend fun deleteByUri(uri: String)

    // `substr` instead of `LIKE` so wildcard characters inside a uri can't
    // accidentally widen the match.
    @Query("SELECT COUNT(*) FROM saved_items WHERE substr(uri, 1, length(:prefix)) = :prefix")
    suspend fun countUnderPrefix(prefix: String): Long

    @Query("DELETE FROM saved_items WHERE substr(uri, 1, length(:prefix)) = :prefix")
    suspend fun deleteUnderPrefix(prefix: String)
}
