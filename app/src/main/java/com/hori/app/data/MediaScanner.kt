package com.hori.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn

/**
 * Walks the user's granted folders and streams playable media out as it finds
 * it.
 *
 * Notes on the design:
 * - Traversal order is preserved (depth-first, folders then files) instead of
 *   being re-sorted. The list is emitted append-only, so the pager never
 *   reorders items underneath the user while a scan is still running.
 * - Results are streamed in batches; there is deliberately no initial empty
 *   emission, so a refresh keeps the previous list on screen until the first
 *   real batch lands (no flash to the empty state).
 * - Child directory ids are collected first and recursed into after the cursor
 *   is closed. Holding one cursor open across a nested query is unreliable on
 *   some providers.
 * - Depth is capped because a granted tree can be the device root.
 * - The walk has a soft time budget. If it is hit, [carryOver] (the previous
 *   pass) is merged back in so a slow refresh never loses items it already had.
 */
class MediaScanner(private val context: Context) {

    fun scan(
        folders: List<SourceFolder>,
        carryOver: List<ReelMedia> = emptyList(),
    ): Flow<List<ReelMedia>> = channelFlow {
        val found = ArrayList<ReelMedia>(128)
        val seen = HashSet<String>()
        val budget = ScanBudget(startedAt = System.nanoTime(), maxNanos = MAX_SCAN_NANOS)

        // Emissions are time-throttled instead of "every N items". Each emission
        // makes the view model re-sort the whole list, so firing on every item
        // would be quadratic on a large tree. The first batch is deliberately
        // small so a reel appears quickly without collapsing the pager to a
        // single page on a refresh.
        var lastEmitAt = 0L
        var lastEmitSize = 0

        for (folder in folders) {
            if (budget.expired()) break
            val tree = folder.uri.toUri()
            val rootId = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull()
            if (rootId == null) continue

            walk(tree, rootId, folder.name, depth = 0, budget = budget) { media ->
                if (!seen.add(media.uri)) return@walk
                found += media

                val now = System.nanoTime()
                val firstBatch = lastEmitSize == 0 && found.size >= FIRST_BATCH_SIZE
                val due = lastEmitSize > 0 &&
                    now - lastEmitAt >= EMIT_INTERVAL_NANOS &&
                    found.size > lastEmitSize

                if (firstBatch || due) {
                    lastEmitAt = now
                    lastEmitSize = found.size
                    trySend(found.toList())
                }
            }
        }

        val result = if (budget.truncated) {
            val roots = folders.map { it.uri }
            val extras = carryOver.filter { old ->
                old.uri !in seen && roots.any { root -> old.uri.startsWith("$root/document/") }
            }
            found + extras
        } else {
            found
        }
        send(result.toList())
    }.flowOn(Dispatchers.IO)

    private suspend fun walk(
        tree: Uri,
        documentId: String,
        folderLabel: String,
        depth: Int,
        budget: ScanBudget,
        onFound: (ReelMedia) -> Unit,
    ) {
        if (depth > MAX_DEPTH || budget.expired()) return
        currentCoroutineContext().ensureActive()

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )

        val cursor = runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)
        }.getOrNull() ?: return

        val subdirectories = ArrayList<Pair<String, String>>()

        cursor.use { c ->
            val idColumn = c.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameColumn = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeColumn = c.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeColumn = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val modifiedColumn = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            if (idColumn < 0 || nameColumn < 0) return

            while (c.moveToNext()) {
                if (budget.expired()) return
                currentCoroutineContext().ensureActive()

                val id = c.getString(idColumn) ?: continue
                val name = c.getString(nameColumn) ?: continue
                val mime = if (mimeColumn >= 0) c.getString(mimeColumn).orEmpty() else ""

                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    subdirectories += id to name
                    continue
                }

                val kind = when {
                    mime.startsWith("video/") -> MediaKind.VIDEO
                    mime.startsWith("image/") -> MediaKind.IMAGE
                    else -> continue
                }

                // Skip dotfiles and provider-internal thumbs/caches.
                if (name.startsWith('.')) continue

                onFound(
                    ReelMedia(
                        uri = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(),
                        name = name,
                        folder = folderLabel,
                        kind = kind,
                        mimeType = mime,
                        sizeBytes = if (sizeColumn >= 0 && !c.isNull(sizeColumn)) {
                            c.getLong(sizeColumn)
                        } else {
                            0L
                        },
                        lastModified = if (modifiedColumn >= 0 && !c.isNull(modifiedColumn)) {
                            c.getLong(modifiedColumn)
                        } else {
                            0L
                        },
                    ),
                )
            }
        }

        for ((childId, childName) in subdirectories) {
            if (budget.expired()) return
            walk(tree, childId, childName.ifBlank { folderLabel }, depth + 1, budget, onFound)
        }
    }

    private class ScanBudget(startedAt: Long, maxNanos: Long) {
        private val deadline = startedAt + maxNanos
        var truncated: Boolean = false
            private set

        fun expired(): Boolean {
            if (!truncated && System.nanoTime() >= deadline) truncated = true
            return truncated
        }
    }

    private companion object {
        /**
         * Root is depth 0, so this allows 20 nested folder levels. Deep libraries
         * are common (Downloads/App/Project/Year/Month), and the soft time budget
         * below stops a pathological tree long before depth becomes a problem.
         */
        const val MAX_DEPTH = 20

        /** Small enough to show a reel fast, large enough not to flash the feed. */
        const val FIRST_BATCH_SIZE = 8

        /** Minimum gap between incremental emissions, so sorting stays cheap. */
        const val EMIT_INTERVAL_NANOS = 150_000_000L

        /** Soft cap so a giant granted tree cannot stall a refresh indefinitely. */
        const val MAX_SCAN_NANOS = 8_000_000_000L
    }
}
