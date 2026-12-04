package com.hori.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Storage for "this reel has been watched" marks. */
@Dao
interface WatchedDao {

    @Query("SELECT uri FROM watched_items")
    fun observeUris(): Flow<List<String>>

    /** Re-marking replaces the row, refreshing its timestamp. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun mark(item: WatchedItemEntity)

    @Query("DELETE FROM watched_items WHERE uri = :uri")
    suspend fun forget(uri: String)

    // `substr` instead of `LIKE` so wildcard characters inside a uri can't
    // widen the match when a whole folder is dropped.
    @Query("DELETE FROM watched_items WHERE substr(uri, 1, length(:prefix)) = :prefix")
    suspend fun forgetUnderPrefix(prefix: String)
}
