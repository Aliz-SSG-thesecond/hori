package com.hori.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [SavedGroupEntity::class, SavedItemEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class HoriDatabase : RoomDatabase() {
    abstract fun savedDao(): SavedDao
}
