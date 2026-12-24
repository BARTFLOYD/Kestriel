package com.kestriel.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kestriel.data.AppContainer
import com.kestriel.data.db.MediaEntity
import com.kestriel.library.MediaScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Owns library observation + scan/import actions.
 * UI filters (query, favoritesOnly) stay in the Composable with rememberSaveable.
 */
class LibraryViewModel(
    private val container: AppContainer,
) : ViewModel() {

    val media: StateFlow<List<MediaEntity>> = container.library
        .observeMedia()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recent: StateFlow<List<MediaEntity>> = container.library
        .observeRecent(12)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _scanMessage = MutableStateFlow("")
    val scanMessage: StateFlow<String> = _scanMessage.asStateFlow()

    fun scanMediaStore(context: Context) {
        viewModelScope.launch {
            _scanning.value = true
            _scanMessage.value = "Scanning MediaStore…"
            try {
                val found = withContext(Dispatchers.IO) {
                    MediaScanner.scanMediaStore(context)
                }
                if (found.isNotEmpty()) {
                    container.library.upsertMediaAll(found)
                    container.library.probeMissing(context, limit = 16)
                }
                _scanMessage.value = if (found.isEmpty()) {
                    "No MediaStore media (or permission limited)"
                } else {
                    "Imported ${found.size} from MediaStore"
                }
            } catch (t: Throwable) {
                _scanMessage.value = t.message ?: "MediaStore scan failed"
            } finally {
                _scanning.value = false
            }
        }
    }

    fun scanSafTree(context: Context, treeUri: Uri) {
        viewModelScope.launch {
            _scanning.value = true
            _scanMessage.value = "Scanning folder…"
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
                        container.library.upsertMediaAll(found)
                        container.library.probeMissing(context, limit = 16)
                    }
                    found.size
                }
                _scanMessage.value = if (count == 0) {
                    "No media in folder"
                } else {
                    "Imported $count from folder"
                }
            } catch (t: Throwable) {
                _scanMessage.value = t.message ?: "Folder scan failed"
            } finally {
                _scanning.value = false
            }
        }
    }

    fun importDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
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
            container.library.upsertMedia(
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
            runCatching { container.library.probeAndUpdate(context, mediaId) }
        }
    }

    fun setFavorite(id: String, favorite: Boolean) {
        viewModelScope.launch {
            container.library.setFavorite(id, favorite)
        }
    }

    fun removeMedia(id: String) {
        viewModelScope.launch {
            container.library.removeMedia(id)
        }
    }

    fun sealToVault(id: String, context: Context) {
        viewModelScope.launch {
            if (!container.vault.isUnlocked) {
                _scanMessage.value = "Unlock vault first"
                return@launch
            }
            runCatching {
                val entity = media.value.firstOrNull { it.id == id } ?: return@launch
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(Uri.parse(entity.uri))?.use { it.readBytes() }
                } ?: return@launch
                container.vault.sealBytes(
                    name = entity.name,
                    mime = entity.mime,
                    kind = entity.kind,
                    plain = bytes,
                )
                _scanMessage.value = "Sealed to vault"
            }.onFailure {
                _scanMessage.value = it.message ?: "Seal failed"
            }
        }
    }

    fun setPermissionDeniedMessage() {
        _scanMessage.value = "Media permission denied"
    }
}
