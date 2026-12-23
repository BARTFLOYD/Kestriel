package com.kestriel.ui.screens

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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.kestriel.KestrielApp
import com.kestriel.player.PlayerController
import com.kestriel.ui.components.EmptyHint
import com.kestriel.ui.components.MediaListRow
import com.kestriel.ui.components.PlayerChrome
import com.kestriel.ui.theme.spacing
import com.kestriel.util.Format
import kotlinx.coroutines.launch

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
    var showCreate by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var pendingDeleteName by remember { mutableStateOf("") }
    val space = MaterialTheme.spacing

    Column(
        modifier
            .fillMaxSize()
            .padding(space.screen),
        verticalArrangement = Arrangement.spacedBy(space.xs),
    ) {
        Text("Vault", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (unlocked) "Unlocked" else "Locked",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )

        if (!unlocked) {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(space.xs)) {
                Button(onClick = {
                    scope.launch {
                        runCatching {
                            app.container.vault.unlock(password.toCharArray())
                            unlocked = true
                            message = "Unlocked"
                            password = ""
                            showCreate = false
                        }.onFailure { message = it.message ?: "Unlock failed" }
                    }
                }) {
                    Text("Unlock", style = MaterialTheme.typography.labelLarge)
                }
                TextButton(onClick = { showCreate = !showCreate }) {
                    Text(
                        if (showCreate) "Cancel create" else "Create vault",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            if (showCreate) {
                Text(
                    "Creates a new encrypted vault with this password. Existing vault is left alone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = {
                    scope.launch {
                        runCatching {
                            app.container.vault.createVault(password.toCharArray())
                            unlocked = true
                            message = "Vault created and unlocked"
                            password = ""
                            showCreate = false
                        }.onFailure { message = it.message ?: "Create failed" }
                    }
                }) {
                    Text("Confirm create", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            TextButton(onClick = {
                app.container.vault.lock()
                unlocked = false
                message = "Locked"
            }) {
                Text("Lock", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (items.isEmpty()) {
            EmptyHint(
                title = if (unlocked) "Nothing sealed yet" else "Vault locked",
                body = if (unlocked) {
                    "Seal a file from Library, or set download destination to Vault."
                } else {
                    "Enter password above, then Unlock."
                },
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(space.xs),
            ) {
                items(items, key = { it.id }) { item ->
                    MediaListRow(
                        title = item.name,
                        meta = "${item.kind}  ${Format.bytes(item.size)}",
                        onClick = {
                            if (!unlocked || opening) return@MediaListRow
                            scope.launch {
                                opening = true
                                message = "Decrypting…"
                                runCatching {
                                    val pfd = app.container.vault.openReadableFd(item.id)
                                    playerController.playFd(pfd, item.name)
                                    message = "Playing"
                                }.onFailure {
                                    message = it.message ?: "Open failed"
                                }
                                opening = false
                            }
                        },
                        secondaryAction = if (unlocked) {
                            "Delete" to {
                                pendingDeleteId = item.id
                                pendingDeleteName = item.name
                            }
                        } else null,
                    )
                }
            }
        }
        if (opening) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(space.xs),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(space.iconSm),
                    strokeWidth = space.stroke,
                )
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

    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = {
                pendingDeleteId = null
                pendingDeleteName = ""
            },
            title = { Text("Delete sealed item") },
            text = { Text("Remove \"$pendingDeleteName\" from the vault? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching {
                            app.container.vault.remove(id)
                            message = "Deleted $pendingDeleteName"
                        }.onFailure { message = it.message ?: "Delete failed" }
                        pendingDeleteId = null
                        pendingDeleteName = ""
                    }
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingDeleteId = null
                    pendingDeleteName = ""
                }) {
                    Text("Cancel")
                }
            },
        )
    }
}
