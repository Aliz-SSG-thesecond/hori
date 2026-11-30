package com.hori.app.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The handful of Material icons Hori needs that are not part of
 * `material-icons-core`.
 *
 * Pulling in `material-icons-extended` for these seven glyphs costs several
 * thousand generated classes, a lot of dex, and a noticeable chunk of every
 * build. Declaring them here keeps the icon surface small and explicit.
 *
 * Path data is the stock Material 24dp source; `Icon(tint = ...)` works exactly
 * as it does for the bundled icons because the fill is a plain [SolidColor].
 */
object HoriIcons {

    /** Filled folder, used in the folder rows. */
    val Folder: ImageVector by lazy { icon("Folder", FOLDER) }

    /** Outline folder, used in the empty state. */
    val FolderOpen: ImageVector by lazy { icon("FolderOpen", FOLDER_OPEN) }

    /** Filled bookmark: "this reel is saved". */
    val Bookmark: ImageVector by lazy { icon("Bookmark", BOOKMARK) }

    /** Outline bookmark: "save this reel". */
    val BookmarkBorder: ImageVector by lazy { icon("BookmarkBorder", BOOKMARK_BORDER) }

    /** Stacked bookmarks: the saved-groups library. */
    val Bookmarks: ImageVector by lazy { icon("Bookmarks", BOOKMARKS) }

    val VolumeUp: ImageVector by lazy { icon("VolumeUp", VOLUME_UP) }

    val VolumeOff: ImageVector by lazy { icon("VolumeOff", VOLUME_OFF) }
    val Collections: ImageVector by lazy {
        ImageVector.Builder(
            name = "Collections",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            addPath(
                pathData = addPathNodes(
                    "M22 16V4c0-1.1-.9-2-2-2H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12" +
                        "c1.1 0 2-.9 2-2zm-11-4l2.03 2.71L16 11l4 5H8l3-4z" +
                        "M2 6v14c0 1.1.9 2 2 2h14v-2H4V6H2z"
                ),
                fill = SolidColor(Color.Black),
            )
        }.build()
    }

}

private fun icon(name: String, pathData: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = addPathNodes(pathData),
            fill = SolidColor(Color.Black),
        )
    }.build()

private const val FOLDER =
    "M10 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8" +
        "c0-1.1-.9-2-2-2h-8l-2-2z"

private const val FOLDER_OPEN =
    "M20 6h-8l-2-2H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8" +
        "c0-1.1-.9-2-2-2zm0 12H4V8h16v10z"

private const val BOOKMARK =
    "M17 3H7c-1.1 0-1.99.9-1.99 2L5 21l7-3 7 3V5c0-1.1-.9-2-2-2z"

private const val BOOKMARK_BORDER =
    "M17 3H7c-1.1 0-1.99.9-1.99 2L5 21l7-3 7 3V5c0-1.1-.9-2-2-2zm0 15l-5-2.18L7 18V5h10v13z"

private const val BOOKMARKS =
    "M19 18l2 1V3c0-1.1-.9-2-2-2H8.99C7.89 1 7 1.9 7 3h10c1.1 0 2 .9 2 2v13z" +
        "M15 5H5c-1.1 0-2 .9-2 2v16l7-3 7 3V7c0-1.1-.9-2-2-2z"

private const val VOLUME_UP =
    "M3 9v6h4l5 5V4L7 9H3zm13.5 3c0-1.77-1.02-3.29-2.5-4.03v8.05" +
        "c1.48-.73 2.5-2.25 2.5-4.02zM14 3.23v2.06c2.89.86 5 3.54 5 6.71s-2.11 5.85-5 6.71v2.06" +
        "c4.01-.91 7-4.49 7-8.77s-2.99-7.86-7-8.77z"

private const val VOLUME_OFF =
    "M16.5 12c0-1.77-1.02-3.29-2.5-4.03v2.21l2.45 2.45c.03-.2.05-.41.05-.63zm2.5 0" +
        "c0 .94-.2 1.82-.54 2.64l1.51 1.51C20.63 14.91 21 13.5 21 12c0-4.28-2.99-7.86-7-8.77v2.06" +
        "c2.89.86 5 3.54 5 6.71zM4.27 3L3 4.27 7.73 9H3v6h4l5 5v-6.73l4.25 4.25" +
        "c-.67.52-1.42.93-2.25 1.18v2.06c1.38-.31 2.63-.95 3.69-1.81L19.73 21 21 19.73l-9-9L4.27 3z" +
        "M12 4L9.91 6.09 12 8.18V4z"
