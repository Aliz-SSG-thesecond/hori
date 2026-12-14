package com.hori.app.ui

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hori.app.HoriApp
import com.hori.app.data.MediaFilter
import com.hori.app.data.MediaSort
import com.hori.app.data.MediaScanner
import com.hori.app.data.PreferencesStore
import com.hori.app.data.ReelMedia
import com.hori.app.data.SavedGroup
import com.hori.app.data.SavedRepository
import com.hori.app.data.SourceFolder
import com.hori.app.data.WatchedRepository
import com.hori.app.data.orderKey
import com.hori.app.data.releaseReadAccess
import com.hori.app.data.treeDisplayName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import com.hori.app.data.deleteReelDocument
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * Single source of truth for both feeds:
 *
 * - the folders feed, derived by scanning the granted trees, and
 * - the library feed, reconstructed from saved snapshots in Room.
 *
 * The folder feed keeps the scan results and the shuffle seed separate. A
 * refresh bumps the seed (instant reshuffle of what is already on screen) and,
 * independently, kicks off a background rescan, so the gesture never blocks on
 * disk I/O.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReelsViewModel(app: Application) : AndroidViewModel(app) {

    private val appContext = app.applicationContext
    private val store = PreferencesStore(app)
    private val scanner = MediaScanner(app)
    private val saved: SavedRepository = (app as HoriApp).savedRepository
    private val watchedRepo: WatchedRepository = (app as HoriApp).watchedRepository

    private val scanTrigger = MutableStateFlow(System.nanoTime())
    private val seed = MutableStateFlow(System.nanoTime())
    private val _scanning = MutableStateFlow(false)
    private val _lastReelUri = MutableStateFlow<String?>(null)
    val lastReelUri: StateFlow<String?> = _lastReelUri

    private var persistReelJob: Job? = null

    init {
        viewModelScope.launch {
            val remembered = runCatching { store.lastReel.first() }.getOrNull()
            if (remembered != null && _lastReelUri.value == null) {
                _lastReelUri.value = remembered
            }
        }
    }

    fun setLastReelUri(uri: String?) {
        _lastReelUri.value = uri
        persistReelJob?.cancel()
        persistReelJob = viewModelScope.launch {
            delay(REEL_PERSIST_DEBOUNCE_MS)
            store.setLastReel(uri)
        }
    }

    private val _refreshingGrace = MutableStateFlow(false)

    /**
     * Result of the previous scan pass. Used only when a scan is cut short by
     * the time budget, so a slow refresh doesn't drop items it already had.
     */
    private var carryOver: List<ReelMedia> = emptyList()
    /** Files deleted this session, hidden until the rescan agrees. */
    private val _deletedUris = MutableStateFlow<Set<String>>(emptySet())

    val scanning: StateFlow<Boolean> = _scanning

    val sources: StateFlow<List<SourceFolder>> = store.sources
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val muted: StateFlow<Boolean> = store.muted
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Which media kinds the feed shows. */
    val filter: StateFlow<MediaFilter> =
        store.filterKind.stateIn(viewModelScope, SharingStarted.Eagerly, MediaFilter.ALL)

    /** Playback order for the feed. */
    val sort: StateFlow<MediaSort> =
        store.sortMode.stateIn(viewModelScope, SharingStarted.Eagerly, MediaSort.RANDOM)

    /**
     * Granted folders whose access is gone (revoked by the user, or the grant
     * was never persisted). The UI offers a reconnect instead of silently
     * showing an empty or partial feed.
     */
    val lostFolders: StateFlow<List<SourceFolder>> =
        combine(sources, scanTrigger) { folders, _ -> folders }
            .map { folders ->
                val granted = withContext(Dispatchers.IO) {
                    runCatching {
                        appContext.contentResolver.persistedUriPermissions
                            .asSequence()
                            .filter { it.isReadPermission }
                            .map { it.uri.toString() }
                            .toHashSet()
                    }.getOrNull()
                }
                if (granted == null) emptyList() else folders.filterNot { it.uri in granted }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Reels the user double-tapped. */
    val liked: StateFlow<Set<String>> = store.liked
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** `null` while the first DataStore read is in flight, so routing can wait. */
    val onboarded: StateFlow<Boolean?> = store.onboarded
        .map { it as Boolean? }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * `null` until Room answers for the first time. Screens need that distinction:
     * an empty library and a library that has not loaded yet must not look alike.
     */
    val groups: StateFlow<List<SavedGroup>?> = saved.groups
        .map { it as List<SavedGroup>? }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Every uri that lives in at least one group; drives the save indicator. */
    val savedUris: StateFlow<Set<String>> = saved.savedUris
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** Reels the user has watched, for the grid badge. */
    val watched: StateFlow<Set<String>> = watchedRepo.watchedUris
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /**
     * Reels demoted below the unseen ones in the RANDOM feed. Holds only the
     * run that just ended, and is swapped in when a refresh rebuilds the order,
     * so marking a reel mid-watch never reshuffles the list under the user's
     * thumb. It used to hold every reel ever watched, which meant a well-used
     * library kept shuffling the same handful of never-opened reels.
     */
    private val watchedOrder = MutableStateFlow<Set<String>>(emptySet())

    /** Reels watched since the last refresh: the run that just ended. */
    private val watchedThisRound = MutableStateFlow<Set<String>>(emptySet())

    /** Guards against writing the same watched row repeatedly within a session. */
    private val markedThisSession = mutableSetOf<String>()

    private val scanned: StateFlow<List<ReelMedia>> =
        combine(sources, scanTrigger) { folders, _ -> folders }
            .flatMapLatest { folders ->
                if (folders.isEmpty()) {
                    carryOver = emptyList()
                    flowOf(emptyList())
                } else {
                    flow {
                        _scanning.value = true
                        // The first pass has nothing on screen yet, so stream as
                        // items are found. Every later scan runs alongside a
                        // refresh, where the previous feed is already visible:
                        // keep it up and swap once when the walk finishes.
                        // Streaming the re-walk re-sorts the whole feed on each
                        // 150 ms batch, which made the pager hop through a few
                        // shuffled reels before it settled on one.
                        val previous = carryOver
                        try {
                            if (previous.isEmpty()) {
                                scanner.scan(folders, previous).collect { batch ->
                                    carryOver = batch
                                    emit(batch)
                                }
                            } else {
                                val result = scanner.scan(folders, previous).last()
                                carryOver = result
                                emit(result)
                            }
                        } finally {
                            _scanning.value = false
                        }
                    }
                }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val media: StateFlow<List<ReelMedia>> =
        combine(
            scanned,
            seed,
            _deletedUris,
            store.filterKind,
            combine(store.sortMode, watchedOrder) { sortMode, visited -> sortMode to visited },
        ) { list, currentSeed, deleted, currentFilter, sortAndVisited ->
            val (currentSort, visited) = sortAndVisited
            sortFeed(
                items = list.filter { it.uri !in deleted && currentFilter.matches(it) },
                sort = currentSort,
                seed = currentSeed,
                visited = visited,
            )
        }
            // Sorting a large library is real work, and the scanner streams a new
            // batch every ~150 ms. Keep it off the main thread so a scan cannot
            // jank the feed the user is already swiping.
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * Orders the feed. Keys are decorated once per item instead of being
     * recomputed on every comparison (which is what `compareBy { orderKey(...) }`
     * does), so a big randomised library sorts with a single hash per item.
     */
    private fun sortFeed(
        items: List<ReelMedia>,
        sort: MediaSort,
        seed: Long,
        visited: Set<String>,
    ): List<ReelMedia> = when (sort) {
        MediaSort.RANDOM -> items
            .map { it to orderKey(it.uri, seed) }
            .sortedWith(
                compareBy<Pair<ReelMedia, Long>> { if (it.first.uri in visited) 1 else 0 }
                    .thenBy { it.second },
            )
            .map { it.first }

        MediaSort.NEWEST -> items.sortedByDescending { it.lastModified }
        MediaSort.OLDEST -> items.sortedBy { it.lastModified }
        MediaSort.NAME -> items
            .map { it to it.name.lowercase() }
            .sortedBy { it.second }
            .map { it.first }
    }


    val refreshing: StateFlow<Boolean> =
        combine(_refreshingGrace, scanning) { grace, isScanning -> grace || isScanning }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _refreshGeneration = MutableStateFlow(0L)
    /**
     * Increments when the feed must start over at the top: the initial order
     * landing, or a filter/sort change. The pager keys its state on it.
     */
    val refreshGeneration: StateFlow<Long> = _refreshGeneration

    private val _reshuffleTick = MutableStateFlow(0L)
    /**
     * Increments on every accepted refresh. The feed keeps its page index and
     * drops its scroll anchor, so the reel in front changes without any
     * vertical movement.
     */
    val reshuffleTick: StateFlow<Long> = _reshuffleTick

    init {
        // Rebuild the pager once the first order has settled, so it starts on
        // the remembered reel. Nothing is demoted on launch: a fresh shuffle of
        // the whole library is the point, and lastReelUri already resumes the
        // reel the user was last watching.
        viewModelScope.launch { _refreshGeneration.value += 1 }
    }

    /**
     * Guards against machine-gun taps. Without this, every tap restarts the
     * scan flow and cancels the walk it just began, so the list never settles
     * and the pager flickers.
     */
    private var lastRefreshAt = 0L

    private val groupTrigger = MutableStateFlow(0L)
    private val _groupRefreshing = MutableStateFlow(false)
    val groupRefreshing: StateFlow<Boolean> = _groupRefreshing

    fun addSource(treeUri: Uri) {
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) { appContext.treeDisplayName(treeUri) }
            store.addSource(SourceFolder(uri = treeUri.toString(), name = name))
            // Re-scan and re-check grants even when the tree was already known,
            // which is what the reconnect flow uses to clear a revoked folder.
            scanTrigger.value = System.nanoTime()
        }
    }

    fun removeSource(folder: SourceFolder) {
        viewModelScope.launch {
            // Saved items and watched marks from this tree lose their grant, so
            // they go too.
            saved.deleteUnderTree(folder.uri)
            watchedRepo.forgetUnderTree(folder.uri)
            store.removeSource(folder.uri)
            appContext.releaseReadAccess(folder.uri.toUri())
        }
    }

    /** How many saved items would be orphaned by removing [folder]. */
    suspend fun savedCountInFolder(folder: SourceFolder): Int =
        saved.countInTree(folder.uri).toInt()

    fun setMuted(muted: Boolean) {
        viewModelScope.launch { store.setMuted(muted) }
    }

    fun setFilter(filter: MediaFilter) {
        if (this.filter.value == filter) return
        viewModelScope.launch { store.setFilterKind(filter) }
        resetFeedStart()
    }

    fun setSort(sort: MediaSort) {
        if (this.sort.value == sort) return
        viewModelScope.launch { store.setSortMode(sort) }
        resetFeedStart()
    }

    /** A reorder means the old position is meaningless, so start at the top. */
    private fun resetFeedStart() {
        setLastReelUri(null)
        _refreshGeneration.value += 1
    }

    /** Double-tap on a reel. Persisted so likes survive a restart. */
    fun toggleLike(item: ReelMedia) {
        viewModelScope.launch { store.toggleLiked(item.uri) }
    }

    /**
     * Records that [item] has been watched. Once per reel per session, so the
     * database is not rewritten on every dwell.
     */
    fun markWatched(item: ReelMedia) {
        // Remember this run's reels even when the database already has them, so
        // the refresh that ends this run can demote them.
        watchedThisRound.value = watchedThisRound.value + item.uri
        if (!markedThisSession.add(item.uri)) return
        viewModelScope.launch { watchedRepo.mark(item.uri) }
    }

    /** Drops the watched mark for a file that has been deleted. */
    private suspend fun markWatchedCleanup(uri: String) {
        markedThisSession.remove(uri)
        watchedThisRound.value = watchedThisRound.value - uri
        watchedRepo.forget(uri)
    }

    fun completeOnboarding() {
        viewModelScope.launch { store.setOnboarded(true) }
    }

    /** Reshuffle immediately, then rescan the folders in the background. */
    fun refresh() {
        val now = System.currentTimeMillis()
        if (now - lastRefreshAt < REFRESH_COOLDOWN_MS) return
        lastRefreshAt = now

        // Demote only the run that just ended, then start a fresh round. Using
        // the whole watched history meant every reel ever seen sat below the
        // unseen ones, so a library that had been watched through kept looping
        // over the same few skipped reels.
        watchedOrder.value = watchedThisRound.value
        watchedThisRound.value = emptySet()
        seed.value = System.nanoTime()
        scanTrigger.value = System.nanoTime()
        // Reshuffle in place: the pager keeps its index and drops the anchor
        // that would otherwise chase the old reel to its new position.
        _reshuffleTick.value += 1

        // Kept true for the whole cooldown, so the button shows its busy state
        // and stays disabled for exactly as long as taps are ignored.
        _refreshingGrace.value = true
        viewModelScope.launch {
            delay(REFRESH_COOLDOWN_MS)
            _refreshingGrace.value = false
        }
    }
    /** Outcome of the last delete attempt, collected for the toast. */
    private val _deleteEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    val deleteEvents: SharedFlow<Boolean> = _deleteEvents.asSharedFlow()

    /**
     * Deletes the file behind [item] from the device. The UI only removes it
     * when the provider actually reports success; a cloud provider that does
     * not support deletion leaves the reel in place.
     */
    fun deleteMedia(item: ReelMedia) {
        viewModelScope.launch {
            val deleted = appContext.deleteReelDocument(item.uri.toUri())
            if (deleted) {
                // Hide it now and drop every reference that still points at the
                // file. Deliberately no rescan here: restarting the walk re-emits
                // from its small first batch, which collapses `media` for a
                // moment and clamps the pager back a few reels instead of
                // landing on the next one. `_deletedUris` hides the item for the
                // rest of the session, and the next real scan (refresh, restart)
                // simply will not find the file.
                _deletedUris.value = _deletedUris.value + item.uri
                availabilityCache.remove(item.uri)
                carryOver = carryOver.filterNot { it.uri == item.uri }
                store.setLiked(item.uri, liked = false)
                saved.deleteUri(item.uri)
                markWatchedCleanup(item.uri)
            }
            _deleteEvents.tryEmit(deleted)
        }
    }

    // --- saved groups ---

    suspend fun toggleSaved(item: ReelMedia, groupId: Long) = saved.toggle(item, groupId)

    suspend fun createGroupAndSave(name: String, item: ReelMedia) {
        val id = saved.createGroup(name)
        saved.setSaved(item, groupId = id, saved = true)
    }

    suspend fun loadMemberships(uri: String): Set<Long> = saved.memberships(uri)

    fun renameGroup(id: Long, name: String) {
        viewModelScope.launch { saved.renameGroup(id, name) }
    }

    fun deleteGroup(id: Long) {
        viewModelScope.launch { saved.deleteGroup(id) }
    }

    /**
     * The library feed for [groupId]: saved snapshots ordered by the group's
     * fixed shuffle seed, with items whose files have vanished hidden.
     */
    fun groupMedia(groupId: Long): Flow<List<ReelMedia>> =
        groupTrigger
            .flatMapLatest {
                combine(saved.group(groupId), saved.items(groupId)) { group, items ->
                    val groupSeed = group?.shuffleSeed ?: 0L
                    items
                        .map { it to orderKey(it.uri, groupSeed) }
                        .sortedBy { it.second }
                        .map { it.first }
                }
            }
            .map { sorted ->
                // Checking availability is one ContentResolver query per file.
                // Doing them serially made opening a large group crawl, so run a
                // bounded number in parallel and keep the original order.
                val available = withContext(Dispatchers.IO) {
                    coroutineScope {
                        val permits = Semaphore(AVAILABILITY_CONCURRENCY)
                        sorted.map { item ->
                            async {
                                permits.withPermit {
                                    if (isAvailable(item.uri)) item else null
                                }
                            }
                        }.awaitAll().filterNotNull()
                    }
                }
                _groupRefreshing.value = false
                available
            }

    fun refreshGroup() {
        availabilityCache.clear()
        _groupRefreshing.value = true
        groupTrigger.value = System.nanoTime()
    }

    /** Session cache so re-collecting a group does not re-query every file. */
    private val availabilityCache = ConcurrentHashMap<String, Boolean>()

    private suspend fun isAvailable(uri: String): Boolean {
        availabilityCache[uri]?.let { return it }
        val available = withContext(Dispatchers.IO) {
            runCatching {
                appContext.contentResolver.query(
                    uri.toUri(),
                    arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID),
                    null,
                    null,
                    null,
                )?.use { it.moveToFirst() } ?: false
            }.getOrDefault(false)
        }
        availabilityCache[uri] = available
        return available
    }

    private companion object {
        /**
         * Short enough to feel instant, long enough that a second tap cannot
         * cancel the scan the first one started.
         */
        const val REFRESH_COOLDOWN_MS = 1_200L

        /** How many saved files are probed at once when opening a group. */
        const val AVAILABILITY_CONCURRENCY = 8

        /** Coalesces rapid position writes from swipes into one disk write. */
        const val REEL_PERSIST_DEBOUNCE_MS = 600L
    }
}
