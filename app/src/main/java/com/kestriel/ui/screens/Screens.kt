package com.kestriel.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.kestriel.KestrielApp
import com.kestriel.data.db.MediaEntity
import com.kestriel.library.MediaScanner
import com.kestriel.player.PlayerController
import com.kestriel.util.Format
import com.kestriel.ui.components.EmptyHint
import com.kestriel.ui.components.MediaListRow
import com.kestriel.ui.components.PlayerChrome
import com.kestriel.ui.theme.spacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    playerController: PlayerController,
) {
    val app = LocalContext.current.applicationContext as KestrielApp
    val media by app.container.library.observeMedia().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    val mediaPerms = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.any { it }) {
            scope.launch {
                scanning = true
                scanMessage = "Scanning MediaStore…"
                try {
                    val found = MediaScanner.scanMediaStore(context)
                    if (found.isNotEmpty()) {
                        app.container.library.upsertMediaAll(found)
                    }
                    scanMessage = if (found.isEmpty()) {
                        "No MediaStore media (or permission limited)"
                    } else {
                        "Imported ${found.size} from MediaStore"
                    }
                } catch (t: Throwable) {
                    scanMessage = t.message ?: "MediaStore scan failed"
                } finally {
                    scanning = false
                }
            }
        } else {
            scanMessage = "Media permission denied"
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            // ContentResolver binder calls must leave the main thread (ANR finding 1).
            val (name, size, mime) = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (_: SecurityException) {
                }
                val n = uri.lastPathSegment?.substringAfterLast('/') ?: "imported"
                val s = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                }.getOrDefault(0L)
                val m = context.contentResolver.getType(uri) ?: "application/octet-stream"
                Triple(n, s, m)
            }
            val kind = when {
                mime.startsWith("audio") -> "audio"
                mime.startsWith("video") -> "video"
                else -> "other"
            }
            app.container.library.upsertMedia(
                MediaEntity(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    kind = kind,
                    mime = mime,
                    size = size,
                    durationMs = 0,
                    uri = uri.toString(),
                    addedAt = System.currentTimeMillis(),
                    lastPlayedAt = 0,
                    positionMs = 0,
                    favorite = false,
                    source = "import",
                ),
            )
        }
    }

    Column(modifier.padding(MaterialTheme.spacing.screen), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
        Text("Library", style = MaterialTheme.typography.headlineMedium)
        val treePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree(),
        ) { treeUri: Uri? ->
            if (treeUri == null) return@rememberLauncherForActivityResult
            scope.launch {
                scanning = true
                scanMessage = "Scanning folder…"
                try {
                    val count = withContext(Dispatchers.IO) {
                        try {
                            context.contentResolver.takePersistableUriPermission(
                                treeUri,
                                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                            )
                        } catch (_: SecurityException) {
                        }
                        val found = MediaScanner.scanSafTree(context, treeUri)
                        if (found.isNotEmpty()) {
                            app.container.library.upsertMediaAll(found)
                        }
                        found.size
                    }
                    scanMessage = if (count == 0) {
                        "No media in folder tree"
                    } else {
                        "Imported $count from folder tree"
                    }
                } catch (t: Throwable) {
                    scanMessage = t.message ?: "Scan failed"
                } finally {
                    scanning = false
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
            Button(onClick = { picker.launch(arrayOf("audio/*", "video/*", "*/*")) }) {
                Text("Import file")
            }
            Button(onClick = { treePicker.launch(null) }, enabled = !scanning) {
                Text("Scan folder")
            }
            Button(
                onClick = {
                    val perms = if (android.os.Build.VERSION.SDK_INT >= 33) {
                        arrayOf(
                            android.Manifest.permission.READ_MEDIA_AUDIO,
                            android.Manifest.permission.READ_MEDIA_VIDEO,
                        )
                    } else {
                        arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                    mediaPerms.launch(perms)
                },
                enabled = !scanning,
            ) {
                Text("MediaStore")
            }
        }
        if (scanning) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Text(scanMessage.ifBlank { "Scanning…" }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search library") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        val libSettings by app.container.settings.settings.collectAsState(
            initial = com.kestriel.data.settings.AppSettings(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
            FilterChip(
                selected = favoritesOnly,
                onClick = { favoritesOnly = !favoritesOnly },
                label = { Text("Favorites") },
            )
            FilterChip(
                selected = libSettings.sortKey == "name",
                onClick = {
                    scope.launch {
                        app.container.settings.patch {
                            it.copy(sortKey = if (it.sortKey == "name") "added" else "name")
                        }
                    }
                },
                label = { Text(if (libSettings.sortKey == "name") "Sort: name" else "Sort: added") },
            )
            FilterChip(
                selected = libSettings.sortDir == "asc",
                onClick = {
                    scope.launch {
                        app.container.settings.patch {
                            it.copy(sortDir = if (it.sortDir == "asc") "desc" else "asc")
                        }
                    }
                },
                label = { Text(if (libSettings.sortDir == "asc") "Asc" else "Desc") },
            )
        }
        val visibleMedia = media
            .filter { item ->
                val q = query.trim()
                val matchQ = q.isEmpty() || item.name.contains(q, ignoreCase = true)
                val matchFav = !favoritesOnly || item.favorite
                matchQ && matchFav
            }
            .let { list ->
                val sorted = when (libSettings.sortKey) {
                    "name" -> list.sortedBy { it.name.lowercase() }
                    else -> list.sortedBy { it.addedAt }
                }
                if (libSettings.sortDir == "asc") sorted else sorted.reversed()
            }
        Text(
            if (media.isEmpty()) "No items yet. Import or download into the library."
            else "${visibleMedia.size} shown · ${media.size} total",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlayerChrome(
            controller = playerController,
            onPip = {
                (context as? android.app.Activity)?.let { act ->
                    if (act is com.kestriel.ui.MainActivity) act.enterPip()
                }
            },
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
            items(visibleMedia, key = { it.id }) { item ->
                MediaListRow(
                    title = item.name,
                    meta = "${item.kind} · ${Format.bytes(item.size)}" + if (item.favorite) " · ★" else "",
                    onClick = {
                        playerController.playUri(item.uri, item.name, item.positionMs)
                        scope.launch {
                            app.container.library.rememberPosition(
                                item.id,
                                item.positionMs,
                                item.durationMs,
                                System.currentTimeMillis(),
                            )
                        }
                    },
                    secondaryAction = "Seal" to {
                        scope.launch {
                            if (!app.container.vault.isUnlocked) {
                                scanMessage = "Unlock vault to seal"
                                return@launch
                            }
                            scanning = true
                            scanMessage = "Sealing…"
                            runCatching {
                                val bytes = withContext(Dispatchers.IO) {
                                    context.contentResolver.openInputStream(android.net.Uri.parse(item.uri))
                                        ?.use { it.readBytes() }
                                        ?: error("Cannot read item")
                                }
                                app.container.vault.sealBytes(
                                    name = item.name,
                                    mime = item.mime,
                                    kind = item.kind,
                                    plain = bytes,
                                )
                                scanMessage = "Sealed to vault: ${item.name}"
                            }.onFailure {
                                scanMessage = it.message ?: "Seal failed"
                            }
                            scanning = false
                        }
                    },
                    tertiaryAction = (if (item.favorite) "Unfav" else "Fav") to {
                        scope.launch {
                            app.container.library.setFavorite(item.id, !item.favorite)
                        }
                    },
                )
            }
        }
    }
}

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
                            ) { Text("Up") }
                            TextButton(
                                enabled = index < entries.lastIndex,
                                onClick = {
                                    scope.launch { app.container.library.reorderPlaylist(sid, index, index + 1) }
                                },
                            ) { Text("Down") }
                            TextButton(onClick = {
                                scope.launch { app.container.library.removeFromPlaylist(sid, entry.mediaId) }
                            }) { Text("Remove") }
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
@Composable
fun VaultScreen(
    modifier: Modifier = Modifier,
    playerController: PlayerController,
) {
    val activityContext = LocalContext.current
    val app = activityContext.applicationContext as KestrielApp
    val items by app.container.vault.items.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var unlocked by remember { mutableStateOf(app.container.vault.isUnlocked) }
    var opening by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .padding(MaterialTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
    ) {
        Text("Vault", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (unlocked) "Unlocked" else "Locked",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    runCatching {
                        app.container.vault.createVault(password.toCharArray())
                        unlocked = true
                        message = "Vault created and unlocked"
                        password = ""
                    }.onFailure { message = it.message ?: "Create failed" }
                }
            }) { Text("Create") }
            Button(onClick = {
                scope.launch {
                    runCatching {
                        app.container.vault.unlock(password.toCharArray())
                        unlocked = true
                        message = "Unlocked"
                        password = ""
                    }.onFailure { message = it.message ?: "Unlock failed" }
                }
            }) { Text("Unlock") }
            TextButton(onClick = {
                app.container.vault.lock()
                unlocked = false
                message = "Locked"
            }) { Text("Lock") }
        }
        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (items.isEmpty()) {
            Text(
                if (unlocked) "Vault is empty. Download with destination vault or seal from library."
                else "Unlock to see sealed items.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
            ) {
                items(items, key = { it.id }) { item ->
                    MediaListRow(
                        title = item.name,
                        meta = "${item.kind} · ${Format.bytes(item.size)}",
                        onClick = {
                            if (!unlocked || opening) return@MediaListRow
                            scope.launch {
                                opening = true
                                message = "Decrypting…"
                                runCatching {
                                    val pfd = app.container.vault.openReadableFd(item.id)
                                    playerController.playFd(pfd, item.name)
                                    message = "Playing (memfd or wiped open)"
                                }.onFailure {
                                    message = it.message ?: "Open failed"
                                }
                                opening = false
                            }
                        },
                        secondaryAction = "Delete" to {
                            scope.launch {
                                runCatching {
                                    app.container.vault.remove(item.id)
                                    message = "Deleted ${item.name}"
                                }.onFailure { message = it.message ?: "Delete failed" }
                            }
                        },
                    )
                }
            }
        }
        if (opening) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Text("Opening seal…", style = MaterialTheme.typography.bodySmall)
            }
        }
        PlayerChrome(
            controller = playerController,
            onPip = {
                (activityContext as? android.app.Activity)?.let { act ->
                    if (act is com.kestriel.ui.MainActivity) act.enterPip()
                }
            },
        )
    }
}

@Composable
fun DownloadsScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as KestrielApp
    val tasks by app.container.downloads.observe().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var filename by remember { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf("all") }

    Column(
        modifier
            .fillMaxSize()
            .padding(MaterialTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
    ) {
        Text("Downloads", style = MaterialTheme.typography.headlineMedium)
        TextButton(onClick = {
            scope.launch { app.container.downloads.clearTerminal() }
        }) { Text("Clear finished") }
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
            listOf("all", "downloading", "paused", "completed", "failed").forEach { s ->
                FilterChip(
                    selected = statusFilter == s,
                    onClick = { statusFilter = s },
                    label = { Text(s) },
                )
            }
        }
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("URL") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = filename,
            onValueChange = { filename = it },
            label = { Text("Filename (optional)") },
            modifier = Modifier.fillMaxWidth(),
        )
        val settings by app.container.settings.settings.collectAsState(
            initial = com.kestriel.data.settings.AppSettings(),
        )
        Text(
            "Destination: ${settings.destination}" +
                if (settings.destination == "vault" && !app.container.vault.isUnlocked) {
                    " (unlock vault or items will fail)"
                } else {
                    ""
                },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = {
            if (url.isBlank()) return@Button
            val name = filename.ifBlank {
                url.substringAfterLast('/').substringBefore('?').ifBlank { "download.bin" }
            }
            val dest = settings.destination.ifBlank { "library" }
            app.container.coordinator.enqueueAndPump(url.trim(), name, dest, "direct")
            url = ""
            filename = ""
        }) { Text("Enqueue") }
        val shownTasks = tasks.filter { statusFilter == "all" || it.status == statusFilter }
        if (tasks.isEmpty()) {
            EmptyHint("Queue empty. Paste an https URL to download into library or vault.")
        } else if (shownTasks.isEmpty()) {
            Text("No tasks match filter: \$statusFilter", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
                items(shownTasks, key = { it.id }) { task ->
                    val total = task.bytesTotal
                    val progress = if (total != null && total > 0) {
                        (task.bytesDone.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else null
                    MediaListRow(
                        title = task.filename,
                        meta = Format.bytes(task.bytesDone) + (total?.let { " / ${Format.bytes(it)}" } ?: "") + " · ${task.destination}",
                        progress = progress,
                        statusLabel = task.status,
                        primaryAction = "Pause" to { app.container.coordinator.pause(task.id) },
                        secondaryAction = "Resume" to { app.container.coordinator.resume(task.id) },
                        tertiaryAction = "Cancel" to { app.container.coordinator.cancel(task.id) },
                    )
                }
            }
        }
    }
}
