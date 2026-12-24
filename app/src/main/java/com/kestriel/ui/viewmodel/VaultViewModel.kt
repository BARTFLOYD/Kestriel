package com.kestriel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kestriel.data.AppContainer
import com.kestriel.data.db.VaultEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Owns vault item list + unlock/create/lock/open/remove.
 * Password field and dialog flags stay in the Composable.
 */
class VaultViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val items: StateFlow<List<VaultEntity>> = container.vault.items
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _unlocked = MutableStateFlow(container.vault.isUnlocked)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private val _message = MutableStateFlow("")
    val message: StateFlow<String> = _message.asStateFlow()

    private val _opening = MutableStateFlow(false)
    val opening: StateFlow<Boolean> = _opening.asStateFlow()

    fun unlock(password: CharArray) {
        viewModelScope.launch {
            runCatching {
                container.vault.unlock(password)
                _unlocked.value = true
                _message.value = "Unlocked"
            }.onFailure {
                _message.value = it.message ?: "Unlock failed"
            }
        }
    }

    fun createVault(password: CharArray) {
        viewModelScope.launch {
            runCatching {
                container.vault.createVault(password)
                _unlocked.value = true
                _message.value = "Vault created and unlocked"
            }.onFailure {
                _message.value = it.message ?: "Create failed"
            }
        }
    }

    fun lock() {
        container.vault.lock()
        _unlocked.value = false
        _message.value = "Locked"
    }

    fun openForPlay(
        id: String,
        onOpened: (android.os.ParcelFileDescriptor, String) -> Unit,
    ) {
        if (!_unlocked.value || _opening.value) return
        viewModelScope.launch {
            _opening.value = true
            runCatching {
                val pfd = container.vault.openReadableFd(id)
                val name = items.value.firstOrNull { it.id == id }?.name ?: "vault"
                onOpened(pfd, name)
            }.onFailure {
                _message.value = it.message ?: "Open failed"
            }
            _opening.value = false
        }
    }

    fun remove(id: String) {
        viewModelScope.launch {
            runCatching {
                container.vault.remove(id)
                _message.value = "Removed"
            }.onFailure {
                _message.value = it.message ?: "Remove failed"
            }
        }
    }

    fun clearMessage() {
        _message.value = ""
    }
}
