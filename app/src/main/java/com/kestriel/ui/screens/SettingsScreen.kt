package com.kestriel.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.kestriel.BuildConfig
import com.kestriel.KestrielApp
import com.kestriel.extract.UpdateResult
import com.kestriel.ui.theme.CustomThemeDefaults
import com.kestriel.ui.theme.ThemeWorlds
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

    var savedMsg by remember { mutableStateOf("") }
    var updating by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(space.screen),
        verticalArrangement = Arrangement.spacedBy(space.sm),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Theme, download target, and yt-dlp.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        Text(
            "CMYK worlds · 60 base / 30 support / 10 accent",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
            ThemeWorlds.all.forEach { world ->
                FilterChip(
                    selected = settings.theme == world.id ||
                        (world.id == "lambo" && settings.theme in setOf("dark", "system")) ||
                        (world.id == "egg" && settings.theme == "light"),
                    onClick = {
                        scope.launch { app.container.settings.patch { it.copy(theme = world.id) } }
                    },
                    label = { Text(world.label) },
                )
            }
            FilterChip(
                selected = settings.theme == "custom",
                onClick = {
                    scope.launch {
                        app.container.settings.patch { cur ->
                            if (cur.color60.isBlank()) {
                                cur.copy(
                                    theme = "custom",
                                    color60 = CustomThemeDefaults.color60,
                                    color30 = CustomThemeDefaults.color30,
                                    color10 = CustomThemeDefaults.color10,
                                )
                            } else {
                                cur.copy(theme = "custom")
                            }
                        }
                    }
                },
                label = { Text("Custom") },
            )
        }

        if (settings.theme == "custom") {
            var c60 by remember(settings.color60) {
                mutableStateOf(settings.color60.ifBlank { CustomThemeDefaults.color60 })
            }
            var c30 by remember(settings.color30) {
                mutableStateOf(settings.color30.ifBlank { CustomThemeDefaults.color30 })
            }
            var c10 by remember(settings.color10) {
                mutableStateOf(settings.color10.ifBlank { CustomThemeDefaults.color10 })
            }
            Text(
                "CMYK as C,M,Y,K (0–100) or #RRGGBB",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = c60,
                onValueChange = { c60 = it },
                label = { Text("60% base") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = c30,
                onValueChange = { c30 = it },
                label = { Text("30% support") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = c10,
                onValueChange = { c10 = it },
                label = { Text("10% accent") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    scope.launch {
                        app.container.settings.patch {
                            it.copy(
                                theme = "custom",
                                color60 = c60.trim(),
                                color30 = c30.trim(),
                                color10 = c10.trim(),
                            )
                        }
                        savedMsg = "Custom CMYK applied"
                    }
                },
            ) { Text("Apply custom") }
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

        Text("Extractor (yt-dlp)", style = MaterialTheme.typography.titleMedium)
        Text(
            "Social sites (X, Instagram, TikTok, …) are resolved on-device with yt-dlp. " +
                "Update the engine when extractions start failing — sites change often.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = {
                if (updating) return@Button
                scope.launch {
                    updating = true
                    savedMsg = "Updating yt-dlp…"
                    when (val r = app.container.extractor.updateEngine()) {
                        is UpdateResult.Ok -> savedMsg = "yt-dlp updated"
                        is UpdateResult.Failed -> savedMsg = "Update failed: ${r.message}"
                    }
                    updating = false
                }
            },
            enabled = !updating,
        ) {
            Text(if (updating) "Updating…" else "Update yt-dlp engine")
        }
        if (savedMsg.isNotBlank()) {
            Text(
                savedMsg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Text("About", style = MaterialTheme.typography.titleMedium)
        Text(
            "Kestriel ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})\n" +
                "Offline-first media player & downloader.\n" +
                "On-device yt-dlp · Media3 · AES-GCM vault · no cloud account.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "GPL-3.0 · Single-user · Your library, your device, your vault.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
