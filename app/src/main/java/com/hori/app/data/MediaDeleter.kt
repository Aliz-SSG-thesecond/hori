package com.hori.app.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Deletes the file behind a SAF document uri, permanently.
 *
 * This only works when the provider advertises
 * [DocumentsContract.Document.FLAG_SUPPORTS_DELETE]. The platform storage
 * provider does; some third-party providers (cloud drives, some OEM file
 * managers) do not, in which case this returns `false` instead of throwing.
 *
 * A `false` result means "the provider refused", not "the file is gone", so
 * callers must not remove anything from the UI unless this returns `true`.
 */
suspend fun Context.deleteReelDocument(uri: Uri): Boolean {
    val appContext = applicationContext
    return withContext(Dispatchers.IO) {
        runCatching {
            DocumentsContract.isDocumentUri(appContext, uri) &&
                DocumentsContract.deleteDocument(appContext.contentResolver, uri)
        }.getOrDefault(false)
    }
}
