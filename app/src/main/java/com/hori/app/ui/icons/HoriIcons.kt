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

    /** Filled heart: this reel is liked. */
    val Heart: ImageVector by lazy { icon("Heart", HEART) }

    /** Outline heart: tap to like. */
    val HeartOutline: ImageVector by lazy { icon("HeartOutline", HEART_OUTLINE) }

    /** Hamburger: opens the compact rail menu. */
    val Menu: ImageVector by lazy { icon("Menu", MENU) }

    /** Sliders: filter & sort options. */
    val Filter: ImageVector by lazy { icon("Filter", TUNE) }

    /** Four squares: the thumbnail grid / jump overview. */
    val Grid: ImageVector by lazy { icon("Grid", GRID) }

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

private const val HEART =
    "M12 21.35l-1.45-1.32C5.4 15.36 2 12.28 2 8.5 2 5.42 4.42 3 7.5 3" +
        "c1.74 0 3.41.81 4.5 2.09C13.09 3.81 14.76 3 16.5 3 19.58 3 22 5.42 22 8.5" +
        "c0 3.78-3.4 6.86-8.55 11.54L12 21.35z"

private const val HEART_OUTLINE =
    "M16.5 3c-1.74 0-3.41.81-4.5 2.09C10.91 3.81 9.24 3 7.5 3 4.42 3 2 5.42 2 8.5" +
        "c0 3.78 3.4 6.86 8.55 11.54L12 21.35l1.45-1.32C18.6 15.36 22 12.28 22 8.5" +
        " 22 5.42 19.58 3 16.5 3zm-4.4 15.55l-.1.1-.1-.1C7.14 14.24 4 11.39 4 8.5" +
        " 4 6.5 5.5 5 7.5 5c1.54 0 3.04.99 3.57 2.36h1.87C13.46 5.99 14.96 5 16.5 5" +
        "c2 0 3.5 1.5 3.5 3.5 0 2.89-3.14 5.74-7.9 10.05z"

private const val MENU =
    "M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z"

private const val TUNE =
    "M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7z" +
        "m14 4v-2H11v2h10zm-6-4h2V7h4V5h-4V3h-2v6z"

private const val GRID =
    "M3 3h8v8H3V3zm10 0h8v8h-8V3zM3 13h8v8H3v-8zm10 0h8v8h-8v-8z"
