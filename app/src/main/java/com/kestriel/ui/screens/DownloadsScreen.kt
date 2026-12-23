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

/** Status filter groups keep Hick ≤4 visible choices. */
private val statusFilters = listOf(
    "all" to "All",
    "active" to "Active",
    "completed" to "Done",
    "failed" to "Failed",
)

@Composable
fun DownloadsScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as KestrielApp
    val tasks by app.container.downloads.observe().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf("") }
    var filename by remember { mutableStateOf("") }
    var statusFilter by rememberSaveable { mutableStateOf("all") }
    val space = MaterialTheme.spacing

    Column(
        modifier
            .fillMaxSize()
            .padding(space.screen),
        verticalArrangement = Arrangement.spacedBy(space.xs),
    ) {
        Text("Downloads", style = MaterialTheme.typography.headlineMedium)

        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("URL") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = filename,
            onValueChange = { filename = it },
            label = { Text("Filename (optional)") },
            singleLine = true,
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
        }) {
            Text("Enqueue", style = MaterialTheme.typography.labelLarge)
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(space.xs),
            modifier = Modifier.fillMaxWidth(),
        ) {
            statusFilters.forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label) },
                )
            }
        }

        val shownTasks = tasks.filter { task ->
            when (statusFilter) {
                "all" -> true
                "active" -> task.status in setOf(
                    "waiting", "processing", "downloading", "paused",
                )
                "completed" -> task.status == "completed"
                "failed" -> task.status in setOf("failed", "cancelled")
                else -> true
            }
        }

        if (tasks.isEmpty()) {
            EmptyHint(
                title = "Queue is empty",
                body = "Paste an https URL above, or extract from Web.",
            )
        } else if (shownTasks.isEmpty()) {
            EmptyHint(
                title = "No matches",
                body = "Try another filter, or clear finished tasks.",
                actionLabel = "Show all",
                onAction = { statusFilter = "all" },
            )
        } else {
            if (tasks.any { it.status in setOf("completed", "failed", "cancelled") }) {
                TextButton(
                    onClick = {
                        scope.launch { app.container.downloads.clearTerminal() }
                    },
                ) {
                    Text("Clear finished", style = MaterialTheme.typography.labelLarge)
                }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(space.xs)) {
                items(shownTasks, key = { it.id }) { task ->
                    val total = task.bytesTotal
                    val progress = if (total != null && total > 0) {
                        (task.bytesDone.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else null
                    val statusLabel = task.status.replaceFirstChar { it.uppercase() }
                    MediaListRow(
                        title = task.filename,
                        meta = buildString {
                            append(Format.bytes(task.bytesDone))
                            total?.let {
                                append(" / ")
                                append(Format.bytes(it))
                            }
                            append(" · ")
                            append(task.destination)
                            if (task.connectionCount > 1) {
                                append(" · ")
                                append(task.connectionCount)
                                append(" conn")
                            }
                        },
                        progress = progress,
                        statusLabel = statusLabel,
                        primaryAction = when (task.status) {
                            "downloading", "processing", "waiting" ->
                                "Pause" to { app.container.coordinator.pause(task.id) }
                            "paused" ->
                                "Resume" to { app.container.coordinator.resume(task.id) }
                            else -> null
                        },
                        secondaryAction = when (task.status) {
                            "downloading", "processing", "waiting", "paused" ->
                                "Cancel" to { app.container.coordinator.cancel(task.id) }
                            else -> null
                        },
                    )
                }
            }
        }
    }
}
