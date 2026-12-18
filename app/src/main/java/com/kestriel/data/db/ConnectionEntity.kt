package com.kestriel.data.db

import androidx.room.Entity

/**
 * Per-connection byte ranges for multi-connection downloads (FileDownloader-style).
 * Primary key is (taskId, connectionIndex).
 */
@Entity(
    tableName = "download_connections",
    primaryKeys = ["taskId", "connectionIndex"],
)
data class ConnectionEntity(
    val taskId: String,
    val connectionIndex: Int,
    val startOffset: Long,
    val currentOffset: Long,
    val endOffset: Long,
)
