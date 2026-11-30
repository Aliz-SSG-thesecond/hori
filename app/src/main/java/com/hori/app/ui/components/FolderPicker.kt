package com.hori.app.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.hori.app.data.persistReadAccess

/**
 * Opens the system folder picker and persists read access to the chosen tree.
 * Returns a `() -> Unit` to launch it, so callers can drop it into a button.
 */
@Composable
fun rememberFolderPicker(onPicked: (Uri) -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentOnPicked by rememberUpdatedState(onPicked)

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            // Without this the grant dies with the process and every reel
            // becomes unreadable after a restart.
            context.persistReadAccess(uri)
            currentOnPicked(uri)
        }
    }

    return remember(launcher) {
        { launcher.launch(null) }
    }
}
