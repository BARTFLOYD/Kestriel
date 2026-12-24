package com.kestriel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kestriel.data.AppContainer
import com.kestriel.data.db.TaskEntity
import com.kestriel.data.settings.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Owns download queue observation + coordinator actions.
 * URL/filename draft fields and status filter stay in the Composable.
 */
class DownloadsViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val tasks: StateFlow<List<TaskEntity>> = container.downloads
        .observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<AppSettings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val vaultUnlocked: Boolean
        get() = container.vault.isUnlocked

    fun enqueue(url: String, filename: String, destination: String, source: String = "direct") {
        val name = filename.ifBlank {
            url.substringAfterLast('/').substringBefore('?').ifBlank { "download.bin" }
        }
        val dest = destination.ifBlank { "library" }
        container.coordinator.enqueueAndPump(url.trim(), name, dest, source)
    }

    fun pause(id: String) = container.coordinator.pause(id)

    fun resume(id: String) = container.coordinator.resume(id)

    fun cancel(id: String) = container.coordinator.cancel(id)

    fun clearFinished() {
        viewModelScope.launch {
            container.downloads.clearTerminal()
        }
    }
}
