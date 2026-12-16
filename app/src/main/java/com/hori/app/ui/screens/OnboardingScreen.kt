package com.hori.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hori.app.R
import com.hori.app.data.ReelMedia
import com.hori.app.data.SourceFolder
import com.hori.app.ui.components.FolderRow
import com.hori.app.ui.components.rememberFolderPicker

@Composable
fun OnboardingScreen(
    folders: List<SourceFolder>,
    media: List<ReelMedia>,
    scanning: Boolean,
    onAddFolder: (android.net.Uri) -> Unit,
    onRemoveFolder: (SourceFolder) -> Unit,
    onStart: () -> Unit,
) {
    val pickFolder = rememberFolderPicker(onAddFolder)
    val hasFolders = folders.isNotEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.onboarding_tagline),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.onboarding_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(24.dp))

        if (hasFolders) {
            folders.forEach { folder ->
                FolderRow(
                    name = folder.name,
                    subtitle = countLabel(media, folder),
                    onRemove = { onRemoveFolder(folder) },
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(4.dp))
        }

        if (hasFolders) {
            OutlinedButton(
                onClick = pickFolder,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.width(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_another_folder))
            }
        } else {
            Button(
                onClick = pickFolder,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.choose_folder))
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onStart,
            enabled = hasFolders,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (scanning) {
                    stringResource(R.string.scanning_now)
                } else {
                    stringResource(R.string.start_watching)
                },
            )
        }

        Spacer(Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.onboarding_privacy),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Folders are labelled by their own directory name during the scan, so a count
 * lookup by name is enough here - and stays honest for nested folders.
 */
@Composable
private fun countLabel(media: List<ReelMedia>, folder: SourceFolder): String {
    val count = media.count { it.folder == folder.name }
    return if (count == 0) stringResource(R.string.folder_empty) else count.toString()
}
