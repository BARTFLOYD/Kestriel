package com.kestriel.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "media_items")
data class MediaEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val mime: String,
    val size: Long,
    val durationMs: Long,
    val uri: String,
    val addedAt: Long,
    val lastPlayedAt: Long,
    val positionMs: Long,
    val favorite: Boolean,
    val source: String,
)
