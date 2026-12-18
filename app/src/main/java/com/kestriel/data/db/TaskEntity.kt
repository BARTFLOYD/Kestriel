package com.kestriel.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "download_tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val url: String,
    val filename: String,
    val status: String,
    val destination: String,
    val source: String,
    val bytesDone: Long,
    val bytesTotal: Long?,
    val error: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val resolvedUrl: String?,
    val resumeSupported: Boolean?,
    /** HTTP ETag when the server sent one — used for stronger resume validation. */
    val etag: String? = null,
    /** HTTP Last-Modified when present. */
    val lastModified: String? = null,
    /** Parallel range connections used (1 = single stream). */
    val connectionCount: Int = 1,
)
