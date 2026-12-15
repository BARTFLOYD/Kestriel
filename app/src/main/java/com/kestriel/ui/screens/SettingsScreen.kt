package com.kestriel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.kestriel.BuildConfig
import com.kestriel.KestrielApp
import com.kestriel.ui.theme.spacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val app = LocalContext.current.applicationContext as KestrielApp
    val settings by app.container.settings.settings.collectAsState(
        initial = com.kestriel.data.settings.AppSettings(),
    )
    val scope = rememberCoroutineScope()
    val space = MaterialTheme.spacing

    var cobaltUrl by remember(settings.cobaltUrl) { mutableStateOf(settings.cobaltUrl) }
    var cobaltKey by remember(settings.cobaltKey) { mutableStateOf(settings.cobaltKey) }
    var savedMsg by remember { mutableStateOf("") }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(space.screen),
        verticalArrangement = Arrangement.spacedBy(space.sm),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Appearance, downloads, and Cobalt.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
            listOf("dark" to "Dark", "light" to "Light", "system" to "System").forEach { (mode, label) ->
                FilterChip(
                    selected = settings.theme == mode,
                    onClick = {
                        scope.launch { app.container.settings.patch { it.copy(theme = mode) } }
                    },
                    label = { Text(label) },
                )
            }
        }

        Text("Downloads", style = MaterialTheme.typography.titleMedium)
        Text(
            "Default destination for new downloads",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
            listOf("library" to "Library", "vault" to "Vault").forEach { (dest, label) ->
                FilterChip(
                    selected = settings.destination == dest,
                    onClick = {
                        scope.launch { app.container.settings.patch { it.copy(destination = dest) } }
                    },
                    label = { Text(label) },
                )
            }
        }

        Text("Cobalt", style = MaterialTheme.typography.titleMedium)
        Text(
            "Self-hosted instance base URL (https). Optional API key is stored encrypted.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = cobaltUrl,
            onValueChange = { cobaltUrl = it },
            label = { Text("Cobalt URL") },
            placeholder = { Text("https://cobalt.example.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = cobaltKey,
            onValueChange = { cobaltKey = it },
            label = { Text("API key (optional)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = {
                scope.launch {
                    val trimmed = cobaltUrl.trim().trimEnd('/')
                    if (trimmed.isNotEmpty()) {
                        when (val c = com.kestriel.net.UrlSafety.checkCobaltBaseUrl(trimmed)) {
                            is com.kestriel.net.UrlSafety.Check.Reject -> {
                                savedMsg = "Cobalt URL rejected: ${c.reason}"
                                return@launch
                            }
                            com.kestriel.net.UrlSafety.Check.Ok -> Unit
                        }
                    }
                    app.container.settings.patch {
                        it.copy(cobaltUrl = trimmed, cobaltKey = cobaltKey.trim())
                    }
                    savedMsg = "Cobalt settings saved"
                }
            },
        ) { Text("Save Cobalt") }
        if (savedMsg.isNotBlank()) {
            Text(
                savedMsg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Text("Download destination", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
            listOf("library", "vault").forEach { dest ->
                FilterChip(
                    selected = settings.destination == dest,
                    onClick = {
                        scope.launch { app.container.settings.patch { it.copy(destination = dest) } }
                    },
                    label = { Text(dest) },
                )
            }
        }

        Text("Browser data", style = MaterialTheme.typography.titleMedium)
        Text(
            "History: ${settings.browserHistory.size} · Bookmarks: ${settings.browserBookmarks.size}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
            TextButton(onClick = {
                scope.launch {
                    app.container.settings.patch { it.copy(browserHistory = emptyList()) }
                    savedMsg = "History cleared"
                }
            }) { Text("Clear history") }
            TextButton(onClick = {
                scope.launch {
                    app.container.settings.patch { it.copy(browserBookmarks = emptyList()) }
                    savedMsg = "Bookmarks cleared"
                }
            }) { Text("Clear bookmarks") }
        }

        Text("About", style = MaterialTheme.typography.titleMedium)
        Text(
            "Kestriel ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.BUILD_TYPE}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Personal single-user app · GPL-3.0 · tablet-first",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("Playback defaults", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
            listOf(1f, 1.25f, 1.5f, 2f).forEach { r ->
                FilterChip(
                    selected = settings.rate == r,
                    onClick = {
                        scope.launch { app.container.settings.patch { it.copy(rate = r) } }
                    },
                    label = { Text("${r}×") },
                )
            }
        }
    }
}
