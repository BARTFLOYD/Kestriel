package com.kestriel.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.kestriel.KestrielApp
import com.kestriel.data.db.MediaEntity
import com.kestriel.library.MediaScanner
import com.kestriel.player.PlayerController
import com.kestriel.ui.components.EmptyHint
import com.kestriel.ui.components.MediaListRow
import com.kestriel.ui.components.PlayerChrome
import com.kestriel.ui.theme.spacing
import com.kestriel.util.Format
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
    val recent by app.container.library.observeRecent(12).collectAsState(initial = emptyList())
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
                        app.container.library.probeMissing(context, limit = 16)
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
            val mediaId = UUID.randomUUID().toString()
            app.container.library.upsertMedia(
                MediaEntity(
                    id = mediaId,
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
                    thumbnailPath = null,
                    extras = null,
                ),
            )
            try { app.container.library.probeAndUpdate(context, mediaId) } catch (_: Exception) { }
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
                            // Duration + thumbs for a bounded batch (rest on later probes).
                            app.container.library.probeMissing(context, limit = 16)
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
        Row(
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(onClick = { picker.launch(arrayOf("audio/*", "video/*", "*/*")) }) {
                Text("Import", style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = { treePicker.launch(null) }, enabled = !scanning) {
                Text("Folder", style = MaterialTheme.typography.labelLarge)
            }
            TextButton(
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
                Text("Device", style = MaterialTheme.typography.labelLarge)
            }
        }
        if (scanning) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(MaterialTheme.spacing.iconSm), strokeWidth = MaterialTheme.spacing.stroke)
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
            if (media.isEmpty()) "Library is empty"
            else "${visibleMedia.size} of ${media.size}",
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
        if (recent.isNotEmpty() && query.isBlank() && !favoritesOnly) {
            Text(
                "Recent",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
                recent.forEach { item ->
                    MediaListRow(
                        title = item.name,
                        meta = buildString {
                            append(item.kind)
                            append("  ")
                            append(Format.bytes(item.size))
                            if (item.durationMs > 0) {
                                append("  ")
                                append(Format.durationMs(item.durationMs))
                            }
                        },
                        thumbnailPath = item.thumbnailPath,
                        kind = item.kind,
                        onClick = {
                            playerController.playUri(item.uri, item.name, item.positionMs)
                            playerController.applyProbeExtras(item.extras)
                            scope.launch {
                                app.container.library.rememberPosition(
                                    item.id,
                                    item.positionMs,
                                    item.durationMs,
                                    System.currentTimeMillis(),
                                )
                            }
                        },
                    )
                }
            }
        }
        if (visibleMedia.isEmpty() && !scanning) {
            EmptyHint(
                title = if (media.isEmpty()) "Nothing here yet" else "No matches",
                body = if (media.isEmpty()) "Scan device media, pick a folder, or pull from Web."
                else "Try clearing search or the favorites filter.",
                actionLabel = if (media.isEmpty()) "Scan media" else null,
                onAction = if (media.isEmpty()) {
                    {
                        mediaPerms.launch(
                            arrayOf(
                                android.Manifest.permission.READ_MEDIA_VIDEO,
                                android.Manifest.permission.READ_MEDIA_AUDIO,
                                android.Manifest.permission.READ_EXTERNAL_STORAGE,
                            ),
                        )
                    }
                } else null,
            )
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
            items(visibleMedia, key = { it.id }) { item ->
                MediaListRow(
                    title = item.name,
                    meta = buildString {
                        append(item.kind)
                        append("  ")
                        append(Format.bytes(item.size))
                        if (item.durationMs > 0) {
                            append("  ")
                            append(Format.durationMs(item.durationMs))
                        }
                        if (item.favorite) append("  Favorite")
                    },
                    thumbnailPath = item.thumbnailPath,
                    kind = item.kind,
                    onClick = {
                        playerController.playUri(item.uri, item.name, item.positionMs)
                        playerController.applyProbeExtras(item.extras)
                        scope.launch {
                            app.container.library.rememberPosition(
                                item.id,
                                item.positionMs,
                                item.durationMs,
                                System.currentTimeMillis(),
                            )
                        }
                    },
                    primaryAction = (if (item.favorite) "Unfavorite" else "Favorite") to {
                        scope.launch {
                            app.container.library.setFavorite(item.id, !item.favorite)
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
                )
            }
        }
    }
}

