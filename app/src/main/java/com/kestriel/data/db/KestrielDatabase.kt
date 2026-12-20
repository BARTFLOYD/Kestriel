package com.kestriel.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MediaEntity::class,
        PlaylistEntity::class,
        PlaylistEntryEntity::class,
        VaultEntity::class,
        TaskEntity::class,
        ConnectionEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class KestrielDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun vaultDao(): VaultDao
    abstract fun taskDao(): TaskDao
    abstract fun connectionDao(): ConnectionDao

    companion object {
        @Volatile private var instance: KestrielDatabase? = null

        /**
         * v1 → v2: library thumbnails/extras + download resume validators.
         * Additive only; safe on existing rows (NULL defaults).
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE media_items ADD COLUMN thumbnailPath TEXT")
                db.execSQL("ALTER TABLE media_items ADD COLUMN extras TEXT")
                db.execSQL("ALTER TABLE download_tasks ADD COLUMN etag TEXT")
                db.execSQL("ALTER TABLE download_tasks ADD COLUMN lastModified TEXT")
            }
        }

        /**
         * v2 → v3: multi-connection download ranges.
         * Additive columns + new table; does not touch vault or playlists.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE download_tasks ADD COLUMN connectionCount INTEGER NOT NULL DEFAULT 1",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS download_connections (
                        taskId TEXT NOT NULL,
                        connectionIndex INTEGER NOT NULL,
                        startOffset INTEGER NOT NULL,
                        currentOffset INTEGER NOT NULL,
                        endOffset INTEGER NOT NULL,
                        PRIMARY KEY(taskId, connectionIndex)
                    )
                    """.trimIndent(),
                )
            }
        }

        fun get(context: Context): KestrielDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KestrielDatabase::class.java,
                    "kestriel.db",
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
