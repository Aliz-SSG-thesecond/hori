package com.hori.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A user-created (or the built-in default) bucket of saved reels.
 *
 * [shuffleSeed] is chosen once when the group is created, so the group always
 * plays back in the same random-looking order. Pull-to-refresh re-validates
 * availability but never reorders.
 */
@Entity(tableName = "saved_groups")
data class SavedGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isDefault: Boolean = false,
    val shuffleSeed: Long,
    val createdAt: Long,
)
