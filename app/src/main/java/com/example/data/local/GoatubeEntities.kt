package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "downloaded_videos")
data class DownloadedVideoEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    val durationFormatted: String,
    val viewCount: Long,
    val localFilePath: String,
    val sourceStreamUrl: String,
    val fileSizeBytes: Long,
    val downloadedBytes: Long,
    val status: String,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    val durationFormatted: String,
    val viewCount: Long,
    val directStreamUrl: String? = null,
    val lastPositionMs: Long = 0L,
    val watchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "subscribed_channels")
data class SavedChannelEntity(
    @PrimaryKey val channelId: String,
    val title: String,
    val avatarUrl: String? = null,
    val subscriberCount: Long = 0L,
    val subscribedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val playlistId: String,
    val name: String,
    val description: String = "",
    val isSystemWatchLater: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val WATCH_LATER_ID = "watch_later"
    }
}

@Entity(
    tableName = "playlist_videos",
    primaryKeys = ["playlistId", "videoId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["playlistId"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["playlistId"])]
)
data class PlaylistVideoEntity(
    val playlistId: String,
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val channelId: String,
    val thumbnailUrl: String,
    val durationFormatted: String,
    val viewCount: Long,
    val directStreamUrl: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithVideos(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "playlistId",
        entityColumn = "playlistId"
    )
    val videos: List<PlaylistVideoEntity>
) {
    val orderedVideos: List<PlaylistVideoEntity>
        get() = videos.sortedByDescending { it.addedAt }
}
