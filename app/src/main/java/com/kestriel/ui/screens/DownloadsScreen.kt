package com.kestriel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.kestriel.KestrielApp
import com.kestriel.ui.components.EmptyHint
import com.kestriel.ui.components.MediaListRow
import com.kestriel.ui.theme.spacing
import com.kestriel.util.Format
import kotlinx.coroutines.launch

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
            EmptyHint(
                title = "Nothing in the queue",
                body = "Paste an https URL below to download into the library or vault.",
            )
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
                        meta = buildString {
                            append(Format.bytes(task.bytesDone))
                            total?.let { append(" / "); append(Format.bytes(it)) }
                            append("  "); append(task.destination)
                            if (task.connectionCount > 1) {
                                append("  "); append(task.connectionCount); append(" conn")
                            }
                        },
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
