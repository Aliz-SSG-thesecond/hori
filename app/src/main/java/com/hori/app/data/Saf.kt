package com.hori.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/**
 * Prefix shared by every document uri under a granted tree, i.e. the tree uri
 * with a trailing slash and the provider's `/document/` path segment.
 *
 * Document uris are `treeUri + "/document/" + documentId`, so matching on this
 * prefix is how saved rows and scanned reels are attributed back to a folder.
 */
fun String.documentPrefix(): String = trimEnd('/') + "/document/"

/**
 * Best-effort human readable folder name for a SAF tree uri.
 * Providers are not required to answer the query, so fall back to the uri itself.
 */
fun Context.treeDisplayName(treeUri: Uri): String {
    val fromProvider = runCatching {
        val documentId = DocumentsContract.getTreeDocumentId(treeUri)
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        contentResolver.query(
            documentUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    return fromProvider?.takeIf { it.isNotBlank() }
        ?: treeUri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')
        ?: "Folder"
}

/**
 * Persists read access across restarts. Must be called with the uri returned by
 * ACTION_OPEN_DOCUMENT_TREE while its grant is still live.
 */
fun Context.persistReadAccess(treeUri: Uri): Boolean =
    runCatching {
        contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        true
    }.getOrDefault(false)

/** Drops a grant when the user removes a folder. Safe if nothing was held. */
fun Context.releaseReadAccess(treeUri: Uri) {
    runCatching {
        contentResolver.releasePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
