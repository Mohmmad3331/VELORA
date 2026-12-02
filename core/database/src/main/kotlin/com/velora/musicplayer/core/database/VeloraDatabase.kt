package com.velora.musicplayer.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class, FavoriteEntity::class, PlaylistEntity::class,
        PlaylistTrackEntity::class, PlayStatEntity::class,
        LyricsEntity::class, SmartPlaylistEntity::class, IgnoredFolderEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class VeloraDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun statsDao(): StatsDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun smartPlaylistDao(): SmartPlaylistDao
    abstract fun ignoredFolderDao(): IgnoredFolderDao
    abstract fun backupDao(): BackupDao
    abstract fun insightsDao(): InsightsDao

    companion object {
        fun create(context: Context): VeloraDatabase =
            Room.databaseBuilder(context.applicationContext, VeloraDatabase::class.java, "velora.db").build()
    }
}
