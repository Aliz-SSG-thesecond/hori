package com.hori.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Read/write side of watched tracking.
 *
 * The feed needs two views of the same data:
 * - a live set for the grid badges, and
 * - a frozen snapshot for ordering, so marking a reel while watching never
 *   shuffles the list out from under the user.
 */
class WatchedRepository(private val dao: WatchedDao) {

    val watchedUris: Flow<Set<String>> =
        dao.observeUris().map { it.toSet() }

    suspend fun mark(uri: String) {
        dao.mark(WatchedItemEntity(uri = uri, watchedAt = System.currentTimeMillis()))
    }

    suspend fun forget(uri: String) = dao.forget(uri)

    suspend fun forgetUnderTree(treeUri: String) =
        dao.forgetUnderPrefix(treeUri.documentPrefix())
}
