package com.kestriel.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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

    Column(modifier.padding(MaterialTheme.spacing.screen), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
        Text("Playlists", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("New playlist") },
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
            Text("Create")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
            items(lists, key = { it.id }) { pl ->
                Row(
                    Modifier.fillMaxWidth(),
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
                    TextButton(onClick = { pendingDeletePlaylist = pl.id }) { Text("Delete") }
                }
            }
        }
        if (sid != null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Entries", style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = {
                    selectMode = !selectMode
                    if (!selectMode) selectedMediaIds.clear()
                }) {
                    Text(if (selectMode) "Done" else "Select")
                }
            }
            if (selectMode) {
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
                    TextButton(onClick = {
                        selectedMediaIds.clear()
                        entries.forEach { selectedMediaIds.add(it.mediaId) }
                    }) { Text("Select all") }
                    if (selectedMediaIds.isNotEmpty()) {
                        TextButton(onClick = {
                            scope.launch {
                                selectedMediaIds.toList().forEach { mid ->
                                    app.container.library.removeFromPlaylist(sid, mid)
                                }
                                selectedMediaIds.clear()
                            }
                        }) { Text("Remove (${selectedMediaIds.size})") }
                        TextButton(onClick = { selectedMediaIds.clear() }) { Text("Clear") }
                    }
                }
            }
            val mediaById = media.associateBy { it.id }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
                items(entries.size, key = { entries[it].rowId }) { index ->
                    val entry = entries[index]
                    val item = mediaById[entry.mediaId]
                    val checked = entry.mediaId in selectedMediaIds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (selectMode) {
                                    if (checked) selectedMediaIds.remove(entry.mediaId)
                                    else selectedMediaIds.add(entry.mediaId)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectMode) {
                            androidx.compose.material3.Checkbox(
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
                                    scope.launch { app.container.library.reorderPlaylist(sid, index, index - 1) }
                                },
                            ) { Text("↑", style = MaterialTheme.typography.labelLarge) }
                            TextButton(
                                enabled = index < entries.lastIndex,
                                onClick = {
                                    scope.launch { app.container.library.reorderPlaylist(sid, index, index + 1) }
                                },
                            ) { Text("↓", style = MaterialTheme.typography.labelLarge) }
                            TextButton(onClick = {
                                scope.launch { app.container.library.removeFromPlaylist(sid, entry.mediaId) }
                            }) { Text("Remove", style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
            }
            Text("Add from library", style = MaterialTheme.typography.labelLarge)
            media.take(16).forEach { m ->
                TextButton(onClick = {
                    scope.launch { app.container.library.addToPlaylist(sid, m.id) }
                }) { Text("+ ${m.name}") }
            }
        }
    }
}
