package com.velora.musicplayer.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class, FavoriteEntity::class, PlaylistEntity::class,
        PlaylistTrackEntity::class, PlayStatEntity::class,
        LyricsEntity::class, SmartPlaylistEntity::class, IgnoredFolderEntity::class,
        OnlineLyricsEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class VeloraDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun statsDao(): StatsDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun onlineLyricsDao(): OnlineLyricsDao
    abstract fun smartPlaylistDao(): SmartPlaylistDao
    abstract fun ignoredFolderDao(): IgnoredFolderDao
    abstract fun backupDao(): BackupDao
    abstract fun insightsDao(): InsightsDao

    companion object {
        fun create(context: Context): VeloraDatabase =
            Room.databaseBuilder(context.applicationContext, VeloraDatabase::class.java, "velora.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()

        /** v3: user-chosen playlist cover. */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `playlists` ADD COLUMN `coverTrackId` INTEGER")
            }
        }

        /** v2: adds the LRCLIB online-lyrics cache. Existing data is untouched. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `online_lyrics` (" +
                        "`songKey` TEXT NOT NULL, `found` INTEGER NOT NULL, `lrclibId` INTEGER, " +
                        "`trackName` TEXT NOT NULL, `artistName` TEXT NOT NULL, `albumName` TEXT, " +
                        "`durationSec` REAL, `plainLyrics` TEXT, `syncedLyrics` TEXT, " +
                        "`instrumental` INTEGER NOT NULL, `checkedAt` INTEGER NOT NULL, PRIMARY KEY(`songKey`))"
                )
            }
        }
    }
}
