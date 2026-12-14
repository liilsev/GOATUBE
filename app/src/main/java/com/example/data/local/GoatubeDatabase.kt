package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DownloadedVideoEntity::class,
        WatchHistoryEntity::class,
        SavedChannelEntity::class,
        PlaylistEntity::class,
        PlaylistVideoEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class GoatubeDatabase : RoomDatabase() {
    abstract fun downloadedVideoDao(): DownloadedVideoDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun savedChannelDao(): SavedChannelDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var INSTANCE: GoatubeDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlists` (
                        `playlistId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `isSystemWatchLater` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist_videos` (
                        `playlistId` TEXT NOT NULL,
                        `videoId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `channelTitle` TEXT NOT NULL,
                        `channelId` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL,
                        `durationFormatted` TEXT NOT NULL,
                        `viewCount` INTEGER NOT NULL,
                        `directStreamUrl` TEXT,
                        `addedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `videoId`),
                        FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`playlistId`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playlist_videos_playlistId` ON `playlist_videos` (`playlistId`)"
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `playlists` (`playlistId`, `name`, `description`, `isSystemWatchLater`, `createdAt`)
                    VALUES ('watch_later', 'Watch Later', 'Videos saved to watch anytime', 1, ${System.currentTimeMillis()})
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): GoatubeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    GoatubeDatabase::class.java,
                    "goatube_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
