package com.kestriel.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playlist_entries")
data class PlaylistEntryEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val playlistId: String,
    val mediaId: String,
    val position: Int,
)
