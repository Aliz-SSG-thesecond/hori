package com.hori.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hori.app.R
import com.hori.app.data.ReelMedia
import com.hori.app.ui.icons.HoriIcons
import kotlinx.coroutines.launch

/**
 * Bottom sheet that lists the user's groups with a checkbox each (multi-
 * membership), highlights the default "Saved" group first, and offers an inline
 * "new group" field that creates the group and saves into it in one step.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveSheet(
    item: ReelMedia,
    save: SaveActions,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var memberships by remember(item.uri) { mutableStateOf<Set<Long>>(emptySet()) }
    var newName by remember { mutableStateOf("") }

    LaunchedEffect(item.uri) { memberships = save.loadMemberships(item.uri) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(stringResource(R.string.save_to), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))

            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                save.groups.forEach { group ->
                    val checked = group.id in memberships
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                memberships =
                                    if (checked) memberships - group.id else memberships + group.id
                                scope.launch { save.toggle(item, group.id) }
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (checked) {
                                HoriIcons.Bookmark
                            } else {
                                HoriIcons.BookmarkBorder
                            },
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = group.name,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${group.count}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(8.dp))
                        Checkbox(checked = checked, onCheckedChange = null)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(stringResource(R.string.new_group)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val name = newName.trim()
                    if (name.isNotEmpty()) {
                        scope.launch {
                            save.createGroupAndSave(name, item)
                            memberships = save.loadMemberships(item.uri)
                            newName = ""
                        }
                    }
                },
                enabled = newName.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.create_and_save))
            }
        }
    }
}
