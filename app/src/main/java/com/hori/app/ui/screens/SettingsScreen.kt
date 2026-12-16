package com.hori.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hori.app.BuildConfig
import com.hori.app.R
import com.hori.app.data.AppLanguage
import com.hori.app.data.LocaleSettings
import com.hori.app.data.ReelMedia
import com.hori.app.data.SourceFolder
import com.hori.app.data.documentPrefix
import com.hori.app.ui.components.FolderRow
import com.hori.app.ui.components.rememberFolderPicker
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    folders: List<SourceFolder>,
    media: List<ReelMedia>,
    scanning: Boolean,
    muted: Boolean,
    onAddFolder: (Uri) -> Unit,
    onRemoveFolder: (SourceFolder) -> Unit,
    onToggleMuted: (Boolean) -> Unit,
    onRescan: () -> Unit,
    onCountSaved: suspend (SourceFolder) -> Int,
    lostFolders: Set<String> = emptySet(),
    onBack: () -> Unit,
) {
    val pickFolder = rememberFolderPicker(onAddFolder)
    val scope = rememberCoroutineScope()

    var removeTarget by remember { mutableStateOf<SourceFolder?>(null) }
    var savedInTarget by remember { mutableStateOf<Int?>(null) }
    var licensesOpen by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val currentLanguage = remember { LocaleSettings.selected(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            SectionLabel(stringResource(R.string.section_folders))

            if (folders.isEmpty()) {
                Text(
                    text = stringResource(R.string.folders_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
            }

            folders.forEach { folder ->
                FolderEntry(
                    folder = folder,
                    media = media,
                    countSaved = onCountSaved,
                    lost = folder.uri in lostFolders,
                    onReconnect = pickFolder,
                    onRemove = {
                        removeTarget = folder
                        savedInTarget = null
                        scope.launch {
                            savedInTarget = runCatching { onCountSaved(folder) }.getOrNull()
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
            }

            Spacer(Modifier.height(4.dp))
            OutlinedButton(
                onClick = pickFolder,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_folder))
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (scanning) {
                    stringResource(R.string.settings_scanning)
                } else {
                    stringResource(R.string.settings_items_found, media.size)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(28.dp))
            SectionLabel(stringResource(R.string.section_playback))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = muted,
                        role = Role.Switch,
                        onValueChange = onToggleMuted,
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.start_muted),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.start_muted_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = muted,
                    onCheckedChange = null,
                )
            }

            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = onRescan,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.refresh_reshuffle))
            }

            Spacer(Modifier.height(28.dp))
            SectionLabel(stringResource(R.string.section_language))

            AppLanguage.values().forEach { language ->
                LanguageRow(
                    label = when (language) {
                        AppLanguage.SYSTEM -> stringResource(R.string.language_system)
                        AppLanguage.ENGLISH -> stringResource(R.string.language_english)
                        AppLanguage.PERSIAN -> stringResource(R.string.language_persian)
                    },
                    selected = language == currentLanguage,
                    onClick = {
                        if (language != currentLanguage) {
                            LocaleSettings.setSelected(context, language)
                            context.findActivity()?.recreate()
                        }
                    },
                )
            }

            Spacer(Modifier.height(28.dp))
            SectionLabel(stringResource(R.string.section_about))

            Text(
                text = stringResource(R.string.about_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.about_remove_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { licensesOpen = true }) {
                Text(stringResource(R.string.licenses))
            }

            Spacer(Modifier.height(40.dp))
        }
    }

    removeTarget?.let { folder ->
        val saved = savedInTarget
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(stringResource(R.string.remove_folder_title, folder.name)) },
            text = {
                when {
                    saved == null -> Text(
                        stringResource(R.string.remove_folder_checking),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    saved == 0 -> Text(stringResource(R.string.remove_folder_body))
                    else -> {
                        val reels = if (saved == 1) {
                            stringResource(R.string.saved_reels_one)
                        } else {
                            stringResource(R.string.saved_reels_many, saved)
                        }
                        Text(stringResource(R.string.remove_folder_body_saved, reels))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = saved != null,
                    onClick = {
                        onRemoveFolder(folder)
                        removeTarget = null
                    },
                ) { Text(stringResource(R.string.action_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { removeTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (licensesOpen) {
        AlertDialog(
            onDismissRequest = { licensesOpen = false },
            title = { Text(stringResource(R.string.licenses_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.licenses_body))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.licenses_list),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { licensesOpen = false }) {
                    Text(stringResource(R.string.action_done))
                }
            },
        )
    }
}

@Composable
private fun FolderEntry(
    folder: SourceFolder,
    media: List<ReelMedia>,
    countSaved: suspend (SourceFolder) -> Int,
    lost: Boolean,
    onReconnect: () -> Unit,
    onRemove: () -> Unit,
) {
    val prefix = remember(folder.uri) { folder.uri.documentPrefix() }
    val itemCount = remember(media, prefix) { media.count { it.uri.startsWith(prefix) } }
    val savedCount by produceState<Int?>(initialValue = null, key1 = folder.uri) {
        value = try {
            countSaved(folder)
        } catch (t: Throwable) {
            null
        }
    }

    val base = if (itemCount == 1) {
        stringResource(R.string.folder_items_one)
    } else {
        stringResource(R.string.folder_items_many, itemCount)
    }
    val saved = savedCount
    val subtitle = when {
        lost -> stringResource(R.string.folder_access_lost)
        saved != null && saved > 0 -> stringResource(R.string.folder_saved_suffix, base, saved)
        else -> base
    }

    FolderRow(
        name = folder.name,
        subtitle = subtitle,
        onRemove = onRemove,
        onClick = if (lost) onReconnect else null,
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(bottom = 10.dp)
            .semantics { heading() },
    )
}

@Composable
private fun LanguageRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
