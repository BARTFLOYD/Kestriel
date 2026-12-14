package com.kestriel.library

import com.kestriel.data.db.MediaDao
import com.kestriel.data.db.MediaEntity
import com.kestriel.data.db.PlaylistDao
import com.kestriel.data.db.PlaylistEntity
import com.kestriel.data.db.PlaylistEntryEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class LibraryRepository(
    private val mediaDao: MediaDao,
    private val playlistDao: PlaylistDao,
) {
    fun observeMedia(): Flow<List<MediaEntity>> = mediaDao.observeAll()
    fun observePlaylists(): Flow<List<PlaylistEntity>> = playlistDao.observePlaylists()
    fun observePlaylistEntries(playlistId: String): Flow<List<PlaylistEntryEntity>> =
        playlistDao.observeEntries(playlistId)

    suspend fun upsertMedia(entity: MediaEntity) = mediaDao.upsert(entity)

    suspend fun upsertMediaAll(entities: List<MediaEntity>) {
        if (entities.isEmpty()) return
        mediaDao.upsertAll(entities)
    }

    suspend fun removeMedia(id: String) = mediaDao.delete(id)

    suspend fun setFavorite(id: String, favorite: Boolean) {
        val row = mediaDao.get(id) ?: return
        mediaDao.update(row.copy(favorite = favorite))
    }

    suspend fun rememberPosition(id: String, positionMs: Long, durationMs: Long, playedAt: Long) {
        val row = mediaDao.get(id) ?: return
        mediaDao.update(
            row.copy(
                positionMs = positionMs,
                durationMs = if (durationMs > 0) durationMs else row.durationMs,
                lastPlayedAt = playedAt,
            ),
        )
    }

    suspend fun createPlaylist(name: String): String {
        val id = UUID.randomUUID().toString()
        playlistDao.upsertPlaylist(
            PlaylistEntity(id = id, name = name.trim(), createdAt = System.currentTimeMillis()),
        )
        return id
    }

    suspend fun renamePlaylist(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        playlistDao.upsertPlaylist(
            PlaylistEntity(id = id, name = trimmed, createdAt = System.currentTimeMillis()),
        )
    }

    suspend fun deletePlaylist(id: String) {
        playlistDao.clearEntries(id)
        playlistDao.deletePlaylist(id)
    }

    suspend fun addToPlaylist(playlistId: String, mediaId: String) {
        val existing = playlistDao.entriesOnce(playlistId)
        if (existing.any { it.mediaId == mediaId }) return
        val next = (existing.maxOfOrNull { it.position } ?: -1) + 1
        playlistDao.upsertEntry(
            PlaylistEntryEntity(playlistId = playlistId, mediaId = mediaId, position = next),
        )
    }

    suspend fun removeFromPlaylist(playlistId: String, mediaId: String) {
        playlistDao.deleteEntry(playlistId, mediaId)
        reindex(playlistId)
    }

    suspend fun reorderPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        val entries = playlistDao.entriesOnce(playlistId).sortedBy { it.position }.toMutableList()
        if (fromIndex !in entries.indices || toIndex !in entries.indices || fromIndex == toIndex) return
        val item = entries.removeAt(fromIndex)
        entries.add(toIndex, item)
        entries.forEachIndexed { index, entry ->
            playlistDao.upsertEntry(entry.copy(position = index))
        }
    }

    private suspend fun reindex(playlistId: String) {
        playlistDao.entriesOnce(playlistId)
            .sortedBy { it.position }
            .forEachIndexed { index, entry ->
                if (entry.position != index) {
                    playlistDao.upsertEntry(entry.copy(position = index))
                }
            }
    }
}
