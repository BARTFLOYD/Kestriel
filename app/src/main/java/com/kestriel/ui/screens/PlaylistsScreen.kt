package com.kestriel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.kestriel.KestrielApp
import com.kestriel.ui.components.EmptyHint
import com.kestriel.ui.theme.spacing
import kotlinx.coroutines.launch

@Composable
fun PlaylistsScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as KestrielApp
    val lists by app.container.library.observePlaylists().collectAsState(initial = emptyList())
    val media by app.container.library.observeMedia().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val sid = selectedId
    val entryFlow = remember(sid) {
        if (sid == null) {
            kotlinx.coroutines.flow.flowOf(emptyList<com.kestriel.data.db.PlaylistEntryEntity>())
        } else {
            app.container.library.observePlaylistEntries(sid)
        }
    }
    val entries by entryFlow.collectAsState(initial = emptyList())
    var selectMode by rememberSaveable { mutableStateOf(false) }
    val selectedMediaIds = remember { mutableStateListOf<String>() }
    var pendingDeletePlaylist by remember { mutableStateOf<String?>(null) }
    var pendingDeleteName by remember { mutableStateOf("") }
    val space = MaterialTheme.spacing

    Column(
        modifier.padding(space.screen),
        verticalArrangement = Arrangement.spacedBy(space.xs),
    ) {
        Text("Playlists", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("New playlist") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                if (name.isNotBlank()) {
                    scope.launch {
                        app.container.library.createPlaylist(name)
                        name = ""
                    }
                }
            },
        ) {
            Text("Create", style = MaterialTheme.typography.labelLarge)
        }

        if (lists.isEmpty()) {
            EmptyHint(
                title = "No playlists yet",
                body = "Name one above and tap Create.",
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(space.xs)) {
                items(lists, key = { it.id }) { pl ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = space.minTouch),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            pl.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    selectedId = if (selectedId == pl.id) null else pl.id
                                    selectMode = false
                                    selectedMediaIds.clear()
                                },
                        )
                        TextButton(onClick = {
                            pendingDeletePlaylist = pl.id
                            pendingDeleteName = pl.name
                        }) {
                            Text("Delete", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (sid != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = space.minTouch),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Entries", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = {
                    selectMode = !selectMode
                    if (!selectMode) selectedMediaIds.clear()
                }) {
                    Text(
                        if (selectMode) "Done" else "Select",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            if (selectMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
                    TextButton(onClick = {
                        selectedMediaIds.clear()
                        entries.forEach { selectedMediaIds.add(it.mediaId) }
                    }) {
                        Text("Select all", style = MaterialTheme.typography.labelLarge)
                    }
                    if (selectedMediaIds.isNotEmpty()) {
                        TextButton(onClick = {
                            scope.launch {
                                selectedMediaIds.toList().forEach { mid ->
                                    app.container.library.removeFromPlaylist(sid, mid)
                                }
                                selectedMediaIds.clear()
                            }
                        }) {
                            Text(
                                "Remove (${selectedMediaIds.size})",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        TextButton(onClick = { selectedMediaIds.clear() }) {
                            Text("Clear", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            val mediaById = media.associateBy { it.id }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(space.xs)) {
                items(entries.size, key = { entries[it].rowId }) { index ->
                    val entry = entries[index]
                    val item = mediaById[entry.mediaId]
                    val checked = entry.mediaId in selectedMediaIds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = space.minTouch)
                            .clickable {
                                if (selectMode) {
                                    if (checked) selectedMediaIds.remove(entry.mediaId)
                                    else selectedMediaIds.add(entry.mediaId)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectMode) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on ->
                                    if (on) selectedMediaIds.add(entry.mediaId)
                                    else selectedMediaIds.remove(entry.mediaId)
                                },
                            )
                        }
                        Text(
                            item?.name ?: entry.mediaId,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (!selectMode) {
                            TextButton(
                                enabled = index > 0,
                                onClick = {
                                    scope.launch {
                                        app.container.library.reorderPlaylist(sid, index, index - 1)
                                    }
                                },
                            ) {
                                Text("Move up", style = MaterialTheme.typography.labelLarge)
                            }
                            TextButton(
                                enabled = index < entries.lastIndex,
                                onClick = {
                                    scope.launch {
                                        app.container.library.reorderPlaylist(sid, index, index + 1)
                                    }
                                },
                            ) {
                                Text("Move down", style = MaterialTheme.typography.labelLarge)
                            }
                            TextButton(onClick = {
                                scope.launch {
                                    app.container.library.removeFromPlaylist(sid, entry.mediaId)
                                }
                            }) {
                                Text("Remove", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
            Text("Add from library", style = MaterialTheme.typography.labelLarge)
            if (media.isEmpty()) {
                Text(
                    "Library is empty — import media first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                media.take(16).forEach { m ->
                    TextButton(onClick = {
                        scope.launch { app.container.library.addToPlaylist(sid, m.id) }
                    }) {
                        Text("+ ${m.name}", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }

    pendingDeletePlaylist?.let { id ->
        AlertDialog(
            onDismissRequest = {
                pendingDeletePlaylist = null
                pendingDeleteName = ""
            },
            title = { Text("Delete playlist") },
            text = { Text("Remove \"$pendingDeleteName\"? Entries are cleared; media files stay in the library.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        app.container.library.deletePlaylist(id)
                        if (selectedId == id) {
                            selectedId = null
                            selectMode = false
                            selectedMediaIds.clear()
                        }
                        pendingDeletePlaylist = null
                        pendingDeleteName = ""
                    }
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingDeletePlaylist = null
                    pendingDeleteName = ""
                }) {
                    Text("Cancel")
                }
            },
        )
    }
}
