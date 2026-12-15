package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class YouTubeVideosResponse(
    val items: List<YouTubeVideoDto> = emptyList(),
    val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeVideoDto(
    val id: String = "",
    val snippet: VideoSnippetDto? = null,
    val contentDetails: VideoContentDetailsDto? = null,
    val statistics: VideoStatisticsDto? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchResponse(
    val items: List<YouTubeSearchItemDto> = emptyList(),
    val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSearchItemDto(
    val id: SearchIdDto? = null,
    val snippet: VideoSnippetDto? = null
)

@JsonClass(generateAdapter = true)
data class SearchIdDto(
    val kind: String? = null,
    val videoId: String? = null,
    val channelId: String? = null
)

@JsonClass(generateAdapter = true)
data class VideoSnippetDto(
    val publishedAt: String = "",
    val channelId: String = "",
    val title: String = "",
    val description: String = "",
    val channelTitle: String = "",
    val categoryId: String? = null,
    val thumbnails: ThumbnailsDto? = null
)

@JsonClass(generateAdapter = true)
data class ThumbnailsDto(
    val default: ThumbnailUrlDto? = null,
    val medium: ThumbnailUrlDto? = null,
    val high: ThumbnailUrlDto? = null,
    val standard: ThumbnailUrlDto? = null,
    val maxres: ThumbnailUrlDto? = null
) {
    fun bestUrl(): String =
        maxres?.url ?: standard?.url ?: high?.url ?: medium?.url ?: default?.url ?: ""
}

@JsonClass(generateAdapter = true)
data class ThumbnailUrlDto(
    val url: String = "",
    val width: Int? = null,
    val height: Int? = null
)

@JsonClass(generateAdapter = true)
data class VideoContentDetailsDto(
    val duration: String = ""
)

@JsonClass(generateAdapter = true)
data class VideoStatisticsDto(
    val viewCount: String? = null,
    val likeCount: String? = null,
    val commentCount: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelsResponse(
    val items: List<YouTubeChannelDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeChannelDto(
    val id: String = "",
    val snippet: ChannelSnippetDto? = null,
    val statistics: ChannelStatisticsDto? = null
)

@JsonClass(generateAdapter = true)
data class ChannelSnippetDto(
    val title: String = "",
    val thumbnails: ThumbnailsDto? = null
)

@JsonClass(generateAdapter = true)
data class ChannelStatisticsDto(
    val subscriberCount: String? = null,
    val videoCount: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeCommentsResponse(
    val items: List<CommentThreadDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CommentThreadDto(
    val id: String = "",
    val snippet: CommentThreadSnippetDto? = null
)

@JsonClass(generateAdapter = true)
data class CommentThreadSnippetDto(
    val topLevelComment: TopLevelCommentDto? = null
)

@JsonClass(generateAdapter = true)
data class TopLevelCommentDto(
    val id: String = "",
    val snippet: CommentSnippetDto? = null
)

@JsonClass(generateAdapter = true)
data class CommentSnippetDto(
    val authorDisplayName: String = "",
    val authorProfileImageUrl: String? = null,
    val textDisplay: String = "",
    val textOriginal: String = "",
    val likeCount: Long = 0L,
    val publishedAt: String = ""
)

// Piped & Invidious stream resolution DTOs (used for direct Media3 ExoPlayer streaming & offline download)
@JsonClass(generateAdapter = true)
data class PipedStreamsResponse(
    val title: String? = null,
    val hls: String? = null,
    val dash: String? = null,
    val proxyUrl: String? = null,
    @Json(name = "videoStreams") val videoStreams: List<PipedStreamItem> = emptyList(),
    @Json(name = "audioStreams") val audioStreams: List<PipedStreamItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PipedStreamItem(
    val url: String? = null,
    val format: String? = null,
    val quality: String? = null,
    val mimeType: String? = null,
    val videoOnly: Boolean? = null,
    val bitrate: Long? = null
)

@JsonClass(generateAdapter = true)
data class InvidiousVideoResponse(
    val title: String? = null,
    val hlsUrl: String? = null,
    val dashUrl: String? = null,
    val error: String? = null,
    val formatStreams: List<InvidiousFormatStream> = emptyList(),
    val adaptiveFormats: List<InvidiousFormatStream> = emptyList()
)

@JsonClass(generateAdapter = true)
data class InvidiousFormatStream(
    val url: String? = null,
    val itag: String? = null,
    val type: String? = null,
    val quality: String? = null,
    val qualityLabel: String? = null,
    val container: String? = null,
    val bitrate: String? = null
)

@JsonClass(generateAdapter = true)
data class PipedInstanceEntry(
    val name: String? = null,
    @Json(name = "api_url") val apiUrl: String? = null
)

@JsonClass(generateAdapter = true)
data class InnerTubePlayerResponse(
    val playabilityStatus: InnerTubePlayabilityStatus? = null,
    val streamingData: InnerTubeStreamingData? = null
)

@JsonClass(generateAdapter = true)
data class InnerTubePlayabilityStatus(
    val status: String? = null
)

@JsonClass(generateAdapter = true)
data class InnerTubeStreamingData(
    val hlsManifestUrl: String? = null,
    val dashManifestUrl: String? = null,
    val formats: List<InnerTubeFormatItem> = emptyList(),
    val adaptiveFormats: List<InnerTubeFormatItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class InnerTubeFormatItem(
    val url: String? = null,
    val mimeType: String? = null,
    val height: Int? = null,
    val bitrate: Long? = null
)


// OAuth-backed YouTube account and creator API models.
@JsonClass(generateAdapter = true)
data class YouTubeSubscriptionsResponse(
    val items: List<YouTubeSubscriptionDto> = emptyList(),
    val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSubscriptionDto(
    val id: String = "",
    val snippet: YouTubeSubscriptionSnippetDto? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeSubscriptionSnippetDto(
    val title: String = "",
    val description: String = "",
    val resourceId: YouTubeResourceIdDto? = null,
    val thumbnails: ThumbnailsDto? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeResourceIdDto(
    val kind: String? = null,
    val channelId: String? = null,
    val videoId: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistsResponse(
    val items: List<YouTubePlaylistDto> = emptyList(),
    val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistDto(
    val id: String = "",
    val snippet: YouTubePlaylistSnippetDto? = null,
    val status: YouTubePlaylistStatusDto? = null,
    val contentDetails: YouTubePlaylistContentDetailsDto? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistSnippetDto(
    val title: String = "",
    val description: String = "",
    val thumbnails: ThumbnailsDto? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistStatusDto(
    val privacyStatus: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistContentDetailsDto(
    val itemCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistItemsResponse(
    val items: List<YouTubePlaylistItemDto> = emptyList(),
    val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistItemDto(
    val id: String = "",
    val snippet: YouTubePlaylistItemSnippetDto? = null
)

@JsonClass(generateAdapter = true)
data class YouTubePlaylistItemSnippetDto(
    val title: String = "",
    val playlistId: String = "",
    val resourceId: YouTubeResourceIdDto? = null,
    val thumbnails: ThumbnailsDto? = null
)

@JsonClass(generateAdapter = true)
data class PlaylistInsertRequest(
    val snippet: PlaylistInsertSnippet,
    val status: PlaylistInsertStatus
)

@JsonClass(generateAdapter = true)
data class PlaylistInsertSnippet(
    val title: String,
    val description: String = ""
)

@JsonClass(generateAdapter = true)
data class PlaylistInsertStatus(
    val privacyStatus: String = "private"
)

@JsonClass(generateAdapter = true)
data class PlaylistItemInsertRequest(
    val snippet: PlaylistItemInsertSnippet
)

@JsonClass(generateAdapter = true)
data class PlaylistItemInsertSnippet(
    val playlistId: String,
    val resourceId: YouTubeResourceIdDto
)

@JsonClass(generateAdapter = true)
data class CommentThreadInsertRequest(
    val snippet: CommentThreadInsertSnippet
)

@JsonClass(generateAdapter = true)
data class CommentThreadInsertSnippet(
    val videoId: String,
    val topLevelComment: CommentInsertDto
)

@JsonClass(generateAdapter = true)
data class CommentInsertDto(
    val snippet: CommentInsertSnippet
)

@JsonClass(generateAdapter = true)
data class CommentInsertSnippet(
    val textOriginal: String
)
