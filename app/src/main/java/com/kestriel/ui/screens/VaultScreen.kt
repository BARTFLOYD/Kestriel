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
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs)) {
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
            com.kestriel.ui.components.EmptyHint(
                title = if (unlocked) "Vault is empty" else "Vault locked",
                body = if (unlocked) "Seal from the library or download with destination set to vault."
                else "Unlock with your password to browse sealed media.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.xs),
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
                CircularProgressIndicator(modifier = Modifier.size(MaterialTheme.spacing.iconSm), strokeWidth = MaterialTheme.spacing.stroke)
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

