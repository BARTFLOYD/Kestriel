package com.kestriel.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<MediaEntity>>

    /** Recently played items (excludes never-played). */
    @Query(
        "SELECT * FROM media_items WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT :limit",
    )
    fun observeRecent(limit: Int = 40): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun get(id: String): MediaEntity?

    /** Items missing duration or thumbnail — candidates for background probe. */
    @Query(
        "SELECT * FROM media_items WHERE durationMs = 0 OR thumbnailPath IS NULL LIMIT :limit",
    )
    suspend fun needsProbe(limit: Int = 20): List<MediaEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaEntity>)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun delete(id: String)

    @Update
    suspend fun update(item: MediaEntity)
}
