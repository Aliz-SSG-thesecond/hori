package com.hori.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * A snapshot of one reel saved into a group.
 *
 * The display fields are copied in, so a group can be rendered without walking
 * the original folder again. [uri] is the SAF document uri and stays the
 * identity of the item; if the underlying file disappears the item is hidden
 * from playback (see `ReelsViewModel.groupMedia`) but kept in the database.
 *
 * The composite key allows the same reel to belong to several groups.
 */
@Entity(
    tableName = "saved_items",
    primaryKeys = ["groupId", "uri"],
    foreignKeys = [
        ForeignKey(
            entity = SavedGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("uri")],
)
data class SavedItemEntity(
    val groupId: Long,
    val uri: String,
    val name: String,
    val folder: String,
    val kind: String,
    val mimeType: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val savedAt: Long,
)
