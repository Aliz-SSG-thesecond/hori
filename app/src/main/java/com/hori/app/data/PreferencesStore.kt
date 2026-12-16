package com.hori.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.horiDataStore: DataStore<Preferences> by preferencesDataStore(name = "hori_prefs")

/**
 * Small persisted state: the chosen folders, playback preferences and likes.
 *
 * Folders are stored as newline separated `uri \t name` pairs. That avoids an
 * ordering-losing StringSet and keeps the file human readable.
 */
class PreferencesStore(context: Context) {

    private val appContext = context.applicationContext

    private val sourcesKey = stringPreferencesKey("sources")
    private val mutedKey = booleanPreferencesKey("muted")
    private val onboardedKey = booleanPreferencesKey("onboarded")
    private val likedKey = stringSetPreferencesKey("liked")
    private val lastReelKey = stringPreferencesKey("last_reel")
    private val filterKey = stringPreferencesKey("filter_kind")
    private val sortKey = stringPreferencesKey("sort_mode")

    private val data: Flow<Preferences> =
        appContext.horiDataStore.data.catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }

    val sources: Flow<List<SourceFolder>> = data.map { decodeSources(it[sourcesKey]) }

    /** Muted on first run so the app never blasts audio unexpectedly. */
    val muted: Flow<Boolean> = data.map { it[mutedKey] ?: true }

    /** `false` until the user has picked at least one folder and continued. */
    val onboarded: Flow<Boolean> = data.map { it[onboardedKey] ?: false }

    /** Reels the user double-tapped. */
    val liked: Flow<Set<String>> = data.map { it[likedKey] ?: emptySet() }

    /** Uri of the reel that was on screen when the app last closed. */
    val lastReel: Flow<String?> = data.map { it[lastReelKey] }

    /** Which media kinds the feed shows. */
    val filterKind: Flow<MediaFilter> = data.map { MediaFilter.fromStorage(it[filterKey]) }

    /** Playback order for the feed. */
    val sortMode: Flow<MediaSort> = data.map { MediaSort.fromStorage(it[sortKey]) }

    suspend fun addSource(folder: SourceFolder) {
        appContext.horiDataStore.edit { prefs ->
            val current = decodeSources(prefs[sourcesKey])
            if (current.none { it.uri == folder.uri }) {
                prefs[sourcesKey] = encodeSources(current + folder)
            }
        }
    }

    suspend fun removeSource(uri: String) {
        appContext.horiDataStore.edit { prefs ->
            val current = decodeSources(prefs[sourcesKey])
            val remaining = current.filterNot { it.uri == uri }
            if (remaining.size != current.size) {
                prefs[sourcesKey] = encodeSources(remaining)
            }
        }
    }

    suspend fun setMuted(muted: Boolean) {
        appContext.horiDataStore.edit { it[mutedKey] = muted }
    }

    suspend fun setOnboarded(value: Boolean) {
        appContext.horiDataStore.edit { it[onboardedKey] = value }
    }

    suspend fun toggleLiked(uri: String) {
        appContext.horiDataStore.edit { prefs ->
            val current = prefs[likedKey] ?: emptySet()
            prefs[likedKey] = if (uri in current) current - uri else current + uri
        }
    }
    suspend fun setLastReel(uri: String?) {
        appContext.horiDataStore.edit { prefs ->
            if (uri == null) prefs.remove(lastReelKey) else prefs[lastReelKey] = uri
        }
    }

    suspend fun setFilterKind(filter: MediaFilter) {
        appContext.horiDataStore.edit { it[filterKey] = filter.storageValue }
    }

    suspend fun setSortMode(sort: MediaSort) {
        appContext.horiDataStore.edit { it[sortKey] = sort.storageValue }
    }

    /** Clears the like flag for a file that has been deleted. */
    suspend fun setLiked(uri: String, liked: Boolean) {
        appContext.horiDataStore.edit { prefs ->
            val current = prefs[likedKey] ?: emptySet()
            val next = if (liked) current + uri else current - uri
            if (next != current) prefs[likedKey] = next
        }
    }

    private fun decodeSources(raw: String?): List<SourceFolder> =
        raw.orEmpty()
            .lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val tab = line.indexOf('\t')
                if (tab <= 0) {
                    null
                } else {
                    SourceFolder(
                        uri = line.substring(0, tab),
                        name = line.substring(tab + 1),
                    )
                }
            }
            .toList()

    private fun encodeSources(sources: List<SourceFolder>): String =
        sources.joinToString(separator = "\n") { folder ->
            "${folder.uri}\t${folder.name.replace('\n', ' ').replace('\t', ' ')}"
        }
}
