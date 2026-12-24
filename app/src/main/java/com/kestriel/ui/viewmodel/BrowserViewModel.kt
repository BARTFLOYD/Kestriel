package com.kestriel.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kestriel.data.AppContainer
import com.kestriel.data.settings.AppSettings
import com.kestriel.extract.ExtractChoice
import com.kestriel.extract.ExtractResult
import com.kestriel.net.UrlSafety
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Owns extract + confirm-enqueue side-effects for Browser.
 * Tab list, WebView refs, address bar remain in the Composable (UI-local).
 */
class BrowserViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _extractLoading = MutableStateFlow(false)
    val extractLoading: StateFlow<Boolean> = _extractLoading.asStateFlow()

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status.asStateFlow()

    private val _pendingMediaUrl = MutableStateFlow<String?>(null)
    val pendingMediaUrl: StateFlow<String?> = _pendingMediaUrl.asStateFlow()

    private val _pendingMediaName = MutableStateFlow("media.bin")
    val pendingMediaName: StateFlow<String> = _pendingMediaName.asStateFlow()

    private val _pendingChoices = MutableStateFlow<List<ExtractChoice>>(emptyList())
    val pendingChoices: StateFlow<List<ExtractChoice>> = _pendingChoices.asStateFlow()

    fun extract(pageUrl: String, cookies: String?) {
        if (_extractLoading.value) return
        when (val gate = UrlSafety.checkMediaUrl(pageUrl, resolveDns = false)) {
            is UrlSafety.Check.Reject -> {
                _status.value = "URL blocked: ${gate.reason}"
                return
            }
            UrlSafety.Check.Ok -> Unit
        }
        viewModelScope.launch {
            _extractLoading.value = true
            _status.value = "Extracting…"
            runCatching {
                when (val result = container.extractor.extract(pageUrl, cookies)) {
                    is ExtractResult.Choices -> {
                        _pendingChoices.value = result.items
                        _pendingMediaUrl.value = null
                        _status.value = "Pick a quality"
                    }
                    is ExtractResult.Direct -> {
                        _pendingChoices.value = emptyList()
                        _pendingMediaUrl.value = result.url
                        _pendingMediaName.value =
                            result.filename?.ifBlank { null } ?: "media.mp4"
                        _status.value = "Confirm to enqueue"
                    }
                    is ExtractResult.Error -> {
                        _status.value = "Extract failed: ${result.message}"
                        _pendingChoices.value = emptyList()
                        _pendingMediaUrl.value = null
                    }
                }
            }.onFailure {
                _status.value = "Extract failed: ${it.message ?: "unknown error"}"
            }
            _extractLoading.value = false
        }
    }

    fun setPendingSniff(url: String, name: String) {
        when (val gate = UrlSafety.checkMediaUrl(url, resolveDns = false)) {
            is UrlSafety.Check.Reject -> {
                _status.value = "Blocked: ${gate.reason}"
                return
            }
            UrlSafety.Check.Ok -> Unit
        }
        _pendingMediaUrl.value = url
        _pendingMediaName.value = name.ifBlank { "sniffed.mp4" }
        _pendingChoices.value = emptyList()
        _status.value = "Confirm sniffed URL"
    }

    fun selectChoice(item: ExtractChoice, index: Int) {
        val label = item.label.ifBlank { "choice-$index" }
        val name = if (label.contains('.')) label else "$label.${item.ext ?: "mp4"}"
        _pendingMediaUrl.value = item.url
        _pendingMediaName.value = name
        _pendingChoices.value = emptyList()
        _status.value = "Confirm media URL to enqueue"
    }

    fun confirmEnqueue(url: String, name: String, source: String) {
        val dest = settings.value.destination.ifBlank { "library" }
        container.coordinator.enqueueAndPump(
            url = url,
            filename = name,
            destination = dest,
            source = source,
            resolvedUrl = url,
        )
        clearPending()
        _status.value = "Enqueued → $dest"
    }

    fun cancelPending() {
        clearPending()
        _status.value = "Cancelled"
    }

    fun dismissChoices() {
        _pendingChoices.value = emptyList()
        _status.value = "Dismissed"
    }

    fun clearPending() {
        _pendingMediaUrl.value = null
        _pendingChoices.value = emptyList()
        _pendingMediaName.value = "media.bin"
    }

    fun pushHistory(url: String) {
        viewModelScope.launch {
            container.settings.pushBrowserHistory(url)
        }
    }

    fun setStatus(msg: String) {
        _status.value = msg
    }
}
