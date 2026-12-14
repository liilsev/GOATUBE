package com.example.data.model

data class VideoItem(
    val id: String,
    val title: String,
    val channelId: String,
    val channelTitle: String,
    val channelAvatarUrl: String? = null,
    val description: String = "",
    val thumbnailUrl: String = "",
    val durationIso: String = "",
    val durationFormatted: String = "0:00",
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val publishedAt: String = "",
    val categoryId: String = "0",
    val directStreamUrl: String? = null
)

data class VideoComment(
    val id: String,
    val authorName: String,
    val authorAvatarUrl: String? = null,
    val text: String,
    val likeCount: Long,
    val publishedAt: String
)

data class ChannelInfo(
    val id: String,
    val title: String,
    val avatarUrl: String? = null,
    val subscriberCount: Long = 0L,
    val videoCount: Long = 0L
)

enum class DownloadStatus(val value: String) {
    QUEUED("QUEUED"),
    DOWNLOADING("DOWNLOADING"),
    COMPLETED("COMPLETED"),
    FAILED("FAILED");

    companion object {
        fun fromValue(value: String): DownloadStatus =
            entries.firstOrNull { it.value == value } ?: FAILED
    }
}

enum class FeedCategory(val label: String, val youtubeCategoryId: String?) {
    TRENDING("All", null),
    MUSIC("Music", "10"),
    GAMING("Gaming", "20"),
    TECH("Science & Tech", "28"),
    SPORTS("Sports", "17"),
    EDUCATION("Education", "27"),
    ENTERTAINMENT("Entertainment", "24")
}
