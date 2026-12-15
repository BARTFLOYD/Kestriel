package com.kestriel.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_items")
data class VaultEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val mime: String,
    val size: Long,
    val durationMs: Long,
    val sealPath: String,
    val addedAt: Long,
    val lastPlayedAt: Long,
    val positionMs: Long,
    val favorite: Boolean,
)
