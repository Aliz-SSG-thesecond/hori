package com.hori.app

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.hori.app.data.HoriDatabase
import com.hori.app.data.SavedRepository
import com.hori.app.data.WatchedRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Registers the video-frame decoder so Coil can produce poster thumbnails for
 * reels. Those thumbnails are what the pager shows while a player is still
 * preparing, which is what makes swiping feel instant.
 *
 * Also owns the app-wide Room database and the saved-groups repository, so the
 * feed and the library screens share one source of truth without a DI setup.
 * Both are `lazy`, so nothing Room-related touches `onCreate`.
 */
class HoriApp : Application(), ImageLoaderFactory {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: HoriDatabase by lazy {
        Room.databaseBuilder(this, HoriDatabase::class.java, "hori.db")
            .addMigrations(HoriDatabase.MIGRATION_1_2)
            .build()
    }

    val savedRepository: SavedRepository by lazy {
        SavedRepository(database, database.savedDao())
    }

    val watchedRepository: WatchedRepository by lazy {
        WatchedRepository(database.watchedDao())
    }

    override fun onCreate() {
        super.onCreate()
        // The library always has a default "Saved" group to save into.
        appScope.launch { savedRepository.ensureDefaultGroup() }
    }

    override fun newImageLoader(): ImageLoader {
        // Posters only matter for the three composed pages. On a low-RAM device a
        // fifth of the heap is competing with three ExoPlayers' decoders, so back
        // off to something the device can actually afford.
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryCachePercent = if (activityManager.isLowRamDevice) 0.08 else 0.15

        return ImageLoader.Builder(this)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(150)
            .memoryCache(
                MemoryCache.Builder(this)
                    .maxSizePercent(memoryCachePercent)
                    .build(),
            )
            .diskCache(
                DiskCache.Builder()
                    .directory(cacheDir.resolve("hori_image_cache"))
                    .maxSizeBytes(192L * 1024 * 1024)
                    .build(),
            )
            .build()
    }
}
