package com.example.data.repository

import com.example.data.model.ChannelInfo
import com.example.data.model.FeedCategory
import com.example.data.model.VideoComment
import com.example.data.model.VideoItem
import com.example.data.remote.ResolvedStream
import com.example.data.remote.StreamResolver
import com.example.data.remote.YouTubeApiConfig
import com.example.data.remote.YouTubeApiService
import com.example.data.remote.YouTubeVideoDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DecimalFormat
import kotlin.math.ln
import kotlin.math.pow

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val nextPageToken: String? = null) : ApiResult<T>
    data object MissingApiKey : ApiResult<Nothing>
    data class Error(val message: String) : ApiResult<Nothing>
}

class YouTubeRepository(
    private val apiService: YouTubeApiService,
    private val streamResolver: StreamResolver
) {

    suspend fun fetchFeed(
        category: FeedCategory,
        pageToken: String? = null
    ): ApiResult<List<VideoItem>> = withContext(Dispatchers.IO) {
        if (!YouTubeApiConfig.hasValidApiKey()) {
            return@withContext ApiResult.MissingApiKey
        }
        try {
            val response = apiService.getTrendingVideos(
                videoCategoryId = category.youtubeCategoryId,
                pageToken = pageToken,
                apiKey = YouTubeApiConfig.apiKey
            )
            val videos = mapAndHydrateChannels(response.items)
            ApiResult.Success(videos, response.nextPageToken)
        } catch (e: Exception) {
            ApiResult.Error(e.localizedMessage ?: "Failed to load GOATUBE feed")
        }
    }

    suspend fun searchVideos(
        query: String,
        pageToken: String? = null
    ): ApiResult<List<VideoItem>> = withContext(Dispatchers.IO) {
        if (!YouTubeApiConfig.hasValidApiKey()) {
            return@withContext ApiResult.MissingApiKey
        }
        try {
            val searchResponse = apiService.searchVideos(
                query = query,
                pageToken = pageToken,
                apiKey = YouTubeApiConfig.apiKey
            )
            val videoIds = searchResponse.items.mapNotNull { it.id?.videoId }.distinct()
            if (videoIds.isEmpty()) {
                return@withContext ApiResult.Success(emptyList(), null)
            }
            val detailsResponse = apiService.getVideosByIds(
                ids = videoIds.joinToString(","),
                apiKey = YouTubeApiConfig.apiKey
            )
            val hydrated = mapAndHydrateChannels(detailsResponse.items)
            ApiResult.Success(hydrated, searchResponse.nextPageToken)
        } catch (e: Exception) {
            ApiResult.Error(e.localizedMessage ?: "Search failed")
        }
    }

    suspend fun fetchRelatedVideos(video: VideoItem): List<VideoItem> = withContext(Dispatchers.IO) {
        if (!YouTubeApiConfig.hasValidApiKey()) return@withContext emptyList()
        try {
            val query = video.title.split(" ").take(3).joinToString(" ").ifBlank { video.channelTitle }
            val searchResponse = apiService.searchVideos(
                query = query,
                maxResults = 12,
                apiKey = YouTubeApiConfig.apiKey
            )
            val ids = searchResponse.items
                .mapNotNull { it.id?.videoId }
                .filter { it != video.id }
                .distinct()
            if (ids.isEmpty()) return@withContext emptyList()
            val details = apiService.getVideosByIds(
                ids = ids.joinToString(","),
                apiKey = YouTubeApiConfig.apiKey
            )
            mapAndHydrateChannels(details.items)
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchChannelInfo(channelId: String): ChannelInfo? = withContext(Dispatchers.IO) {
        if (!YouTubeApiConfig.hasValidApiKey() || channelId.isBlank()) return@withContext null
        try {
            val response = apiService.getChannelsByIds(
                ids = channelId,
                apiKey = YouTubeApiConfig.apiKey
            )
            val dto = response.items.firstOrNull() ?: return@withContext null
            ChannelInfo(
                id = dto.id,
                title = dto.snippet?.title.orEmpty(),
                avatarUrl = dto.snippet?.thumbnails?.bestUrl(),
                subscriberCount = dto.statistics?.subscriberCount?.toLongOrNull() ?: 0L,
                videoCount = dto.statistics?.videoCount?.toLongOrNull() ?: 0L
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchComments(videoId: String): List<VideoComment> = withContext(Dispatchers.IO) {
        if (!YouTubeApiConfig.hasValidApiKey() || videoId.startsWith("direct_")) return@withContext emptyList()
        try {
            val response = apiService.getVideoComments(
                videoId = videoId,
                apiKey = YouTubeApiConfig.apiKey
            )
            response.items.mapNotNull { thread ->
                val comment = thread.snippet?.topLevelComment
                val snippet = comment?.snippet ?: return@mapNotNull null
                VideoComment(
                    id = comment.id,
                    authorName = snippet.authorDisplayName,
                    authorAvatarUrl = snippet.authorProfileImageUrl,
                    text = snippet.textOriginal.ifBlank { snippet.textDisplay },
                    likeCount = snippet.likeCount,
                    publishedAt = snippet.publishedAt
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    // Signed-in YouTube account data. These calls require the matching user-granted OAuth scope.
    suspend fun fetchAccountChannel(accessToken: String): YouTubeChannelDto? =
        withContext(Dispatchers.IO) {
            apiService.getMyChannel("Bearer $accessToken").items.firstOrNull()
        }

    suspend fun fetchAccountSubscriptions(
        accessToken: String,
        pageToken: String? = null
    ): YouTubeSubscriptionsResponse = withContext(Dispatchers.IO) {
        apiService.getMySubscriptions("Bearer $accessToken", pageToken = pageToken)
    }

    suspend fun fetchAccountPlaylists(
        accessToken: String,
        pageToken: String? = null
    ): YouTubePlaylistsResponse = withContext(Dispatchers.IO) {
        apiService.getMyPlaylists("Bearer $accessToken", pageToken = pageToken)
    }

    suspend fun fetchAccountPlaylistItems(
        accessToken: String,
        playlistId: String,
        pageToken: String? = null
    ): YouTubePlaylistItemsResponse = withContext(Dispatchers.IO) {
        apiService.getPlaylistItems(
            authorization = "Bearer $accessToken",
            playlistId = playlistId,
            pageToken = pageToken
        )
    }

    suspend fun createAccountPlaylist(
        accessToken: String,
        title: String,
        description: String,
        privacyStatus: String = "private"
    ): YouTubePlaylistDto = withContext(Dispatchers.IO) {
        apiService.createPlaylist(
            authorization = "Bearer $accessToken",
            request = PlaylistInsertRequest(
                snippet = PlaylistInsertSnippet(title = title, description = description),
                status = PlaylistInsertStatus(privacyStatus = privacyStatus)
            )
        )
    }

    suspend fun addVideoToAccountPlaylist(
        accessToken: String,
        playlistId: String,
        videoId: String
    ): YouTubePlaylistItemDto = withContext(Dispatchers.IO) {
        apiService.addVideoToPlaylist(
            authorization = "Bearer $accessToken",
            request = PlaylistItemInsertRequest(
                snippet = PlaylistItemInsertSnippet(
                    playlistId = playlistId,
                    resourceId = YouTubeResourceIdDto(kind = "youtube#video", videoId = videoId)
                )
            )
        )
    }

    suspend fun rateAccountVideo(
        accessToken: String,
        videoId: String,
        liked: Boolean
    ) = withContext(Dispatchers.IO) {
        apiService.rateVideo(
            authorization = "Bearer $accessToken",
            videoId = videoId,
            rating = if (liked) "like" else "none"
        )
    }

    suspend fun commentOnAccountVideo(
        accessToken: String,
        videoId: String,
        text: String
    ): CommentThreadDto = withContext(Dispatchers.IO) {
        apiService.addComment(
            authorization = "Bearer $accessToken",
            request = CommentThreadInsertRequest(
                snippet = CommentThreadInsertSnippet(
                    videoId = videoId,
                    topLevelComment = CommentInsertDto(
                        snippet = CommentInsertSnippet(textOriginal = text)
                    )
                )
            )
        )
    }

    suspend fun resolveStream(videoId: String): ResolvedStream? =
        streamResolver.resolveForVideo(videoId)

    private suspend fun mapAndHydrateChannels(dtos: List<YouTubeVideoDto>): List<VideoItem> {
        val channelIds = dtos.mapNotNull { it.snippet?.channelId?.takeIf { id -> id.isNotBlank() } }.distinct()
        val channelAvatars: Map<String, String> = if (channelIds.isNotEmpty()) {
            try {
                apiService.getChannelsByIds(
                    ids = channelIds.take(50).joinToString(","),
                    apiKey = YouTubeApiConfig.apiKey
                ).items.associate { it.id to (it.snippet?.thumbnails?.bestUrl() ?: "") }
            } catch (_: Exception) {
                emptyMap()
            }
        } else {
            emptyMap()
        }

        return dtos.map { dto ->
            val snippet = dto.snippet
            val durationIso = dto.contentDetails?.duration.orEmpty()
            VideoItem(
                id = dto.id,
                title = snippet?.title.orEmpty(),
                channelId = snippet?.channelId.orEmpty(),
                channelTitle = snippet?.channelTitle.orEmpty(),
                channelAvatarUrl = channelAvatars[snippet?.channelId]?.takeIf { it.isNotBlank() },
                description = snippet?.description.orEmpty(),
                thumbnailUrl = snippet?.thumbnails?.bestUrl().orEmpty(),
                durationIso = durationIso,
                durationFormatted = formatIsoDuration(durationIso),
                viewCount = dto.statistics?.viewCount?.toLongOrNull() ?: 0L,
                likeCount = dto.statistics?.likeCount?.toLongOrNull() ?: 0L,
                publishedAt = snippet?.publishedAt.orEmpty(),
                categoryId = snippet?.categoryId ?: "0"
            )
        }
    }

    companion object {
        fun formatIsoDuration(iso: String): String {
            if (!iso.startsWith("PT") && !iso.startsWith("P")) return "0:00"
            val regex = Regex("PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?")
            val match = regex.find(iso) ?: return "0:00"
            val hours = match.groupValues[1].toIntOrNull() ?: 0
            val minutes = match.groupValues[2].toIntOrNull() ?: 0
            val seconds = match.groupValues[3].toIntOrNull() ?: 0
            return if (hours > 0) {
                String.format("%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format("%d:%02d", minutes, seconds)
            }
        }

        fun formatCompactCount(count: Long): String {
            if (count < 1000) return count.toString()
            val exp = (ln(count.toDouble()) / ln(1000.0)).toInt().coerceAtMost(3)
            val suffix = charArrayOf('K', 'M', 'B')[exp - 1]
            val value = count / 1000.0.pow(exp.toDouble())
            val df = DecimalFormat(if (value < 10) "0.0" else "#")
            return "${df.format(value)}$suffix"
        }

        fun formatRelativeDate(isoDate: String): String {
            if (isoDate.length < 10) return ""
            return isoDate.substring(0, 10)
        }

        fun formatFileSize(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val kb = bytes / 1024.0
            val mb = kb / 1024.0
            val gb = mb / 1024.0
            return when {
                gb >= 1.0 -> String.format("%.2f GB", gb)
                mb >= 1.0 -> String.format("%.1f MB", mb)
                else -> String.format("%.0f KB", kb)
            }
        }
    }
}
