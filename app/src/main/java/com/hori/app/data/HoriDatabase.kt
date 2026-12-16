package com.hori.app.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SavedGroupEntity::class,
        SavedItemEntity::class,
        WatchedItemEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class HoriDatabase : RoomDatabase() {
    abstract fun savedDao(): SavedDao
    abstract fun watchedDao(): WatchedDao

    companion object {
        /**
         * Version 2 adds the watched-items table. It is an additive migration,
         * so existing groups and saved reels survive the upgrade untouched.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `watched_items` (" +
                        "`uri` TEXT NOT NULL, " +
                        "`watchedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`uri`))",
                )
            }
        }
    }
}
