package com.hori.app.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Cache subdirectory holding files staged for a "share a copy". */
private const val OUTGOING_DIR = "outgoing"

/** Keep the staging directory small: at most this many files ... */
private const val MAX_CACHED_SHARES = 8

/** ... and at most this many bytes in total. */
private const val MAX_CACHE_BYTES = 512L * 1024 * 1024

/** Characters that are safe in a file name on every filesystem / receiver. */
private val UNSAFE_NAME_CHARS = Regex("[^A-Za-z0-9._-]")

/**
 * Hands a reel to another app through the system share sheet.
 *
 * The SAF document uri is passed as-is with a read grant, so nothing is copied:
 * sharing costs the same for a 4 MB photo and a 4 GB video. Apps that read via
 * `ContentResolver` (Telegram, WhatsApp, Gmail, Drive, ...) work out of the box.
 *
 * Use [shareReelCopy] for targets that cannot handle another provider's uri.
 */
fun Context.shareReel(item: ReelMedia) {
    val uri = item.uri.toUri()
    val mime = item.mimeType.ifBlank { defaultMimeFor(item) }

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

/**
 * Copies [item] into the app cache and shares the copy through a FileProvider.
 *
 * This is the compatibility fallback: it works even for targets that insist on
 * a real `file://`-style path or that mishandle another app's document uri. It
 * costs a full copy, which is why it is a separate, explicit action rather than
 * what the share button does by default.
 *
 * Returns `false` if the file could not be copied or no share target exists.
 */
suspend fun Context.shareReelCopy(item: ReelMedia): Boolean {
    val appContext = applicationContext

    val cached = withContext(Dispatchers.IO) {
        runCatching { appContext.copyToOutgoing(item) }.getOrNull()
    } ?: return false

    val uri = runCatching {
        FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", cached)
    }.getOrNull() ?: return false

    val mime = item.mimeType.ifBlank { defaultMimeFor(item) }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, item.name.substringBeforeLast('.'))
        clipData = ClipData.newUri(appContext.contentResolver, item.name, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    val starter = this
    return withContext(Dispatchers.Main) {
        runCatching {
            starter.startActivity(
                Intent.createChooser(send, "Share").apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
            )
            true
        }.getOrDefault(false)
    }
}

private fun defaultMimeFor(item: ReelMedia): String =
    if (item.kind == MediaKind.VIDEO) "video/*" else "image/*"

/** Streams the document into the staging directory and returns the new file. */
private fun Context.copyToOutgoing(item: ReelMedia): File {
    val dir = File(cacheDir, OUTGOING_DIR).apply { mkdirs() }
    pruneOutgoing(dir)

    // A known size lets us refuse up front instead of filling the cache with a
    // half-written file and then failing.
    if (item.sizeBytes > 0 && item.sizeBytes > dir.usableSpace) {
        error("Not enough free space to copy ${item.name}")
    }

    val safeName = item.name.replace(UNSAFE_NAME_CHARS, "_").ifBlank { "reel" }
    val target = File(dir, safeName)

    val input = contentResolver.openInputStream(item.uri.toUri())
        ?: error("Cannot open ${item.uri}")
    input.use { source ->
        target.outputStream().use { sink -> source.copyTo(sink) }
    }
    return target
}

/**
 * Keeps the staging directory bounded by count and total size, dropping the
 * oldest copies first. Runs before each copy, so the file being written is
 * never a deletion candidate.
 */
private fun pruneOutgoing(dir: File) {
    val files = dir.listFiles()?.sortedByDescending { it.lastModified() } ?: return
    var kept = 0
    var bytes = 0L
    for (file in files) {
        val size = file.length()
        if (kept < MAX_CACHED_SHARES && bytes + size <= MAX_CACHE_BYTES) {
            kept++
            bytes += size
        } else {
            file.delete()
        }
    }
}
