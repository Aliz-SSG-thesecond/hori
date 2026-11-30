package com.hori.app.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/**
 * Hands a reel to another app through the system share sheet.
 *
 * The SAF document uri is passed as-is with a read grant, so nothing is copied:
 * sharing costs the same for a 4 MB photo and a 4 GB video. Apps that read via
 * `ContentResolver` (Telegram, WhatsApp, Gmail, Drive, ...) work out of the box.
 * The rare app that insists on a `file://` path would need a cache copy plus a
 * FileProvider; that fallback is not wired up yet.
 */
fun Context.shareReel(item: ReelMedia) {
    val uri = item.uri.toUri()
    val mime = item.mimeType.ifBlank {
        if (item.kind == MediaKind.VIDEO) "video/*" else "image/*"
    }

    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        // Some targets (mail, messaging) show this as the subject/caption.
        putExtra(Intent.EXTRA_SUBJECT, item.name.substringBeforeLast('.'))
        // A read grant only travels with the receiving intent if it is also in
        // the clip data, so set both.
        clipData = ClipData.newUri(contentResolver, item.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    startActivity(
        Intent.createChooser(send, "Share").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        },
    )
}
