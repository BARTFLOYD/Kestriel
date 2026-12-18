package com.kestriel.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface ConnectionDao {
    @Query("SELECT * FROM download_connections WHERE taskId = :taskId ORDER BY connectionIndex ASC")
    suspend fun forTask(taskId: String): List<ConnectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<ConnectionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: ConnectionEntity)

    @Query("DELETE FROM download_connections WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: String)
}
