package com.example.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface YouTubeApiService {

    @GET("videos")
    suspend fun getTrendingVideos(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("chart") chart: String = "mostPopular",
        @Query("regionCode") regionCode: String = "US",
        @Query("maxResults") maxResults: Int = 25,
        @Query("videoCategoryId") videoCategoryId: String? = null,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YouTubeVideosResponse

    @GET("search")
    suspend fun searchVideos(
        @Query("part") part: String = "snippet",
        @Query("type") type: String = "video",
        @Query("maxResults") maxResults: Int = 25,
        @Query("q") query: String,
        @Query("relatedToVideoId") relatedToVideoId: String? = null,
        @Query("pageToken") pageToken: String? = null,
        @Query("key") apiKey: String
    ): YouTubeSearchResponse

    @GET("videos")
    suspend fun getVideosByIds(
        @Query("part") part: String = "snippet,contentDetails,statistics",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeVideosResponse

    @GET("channels")
    suspend fun getChannelsByIds(
        @Query("part") part: String = "snippet,statistics",
        @Query("id") ids: String,
        @Query("key") apiKey: String
    ): YouTubeChannelsResponse

    @GET("commentThreads")
    suspend fun getVideoComments(
        @Query("part") part: String = "snippet",
        @Query("videoId") videoId: String,
        @Query("maxResults") maxResults: Int = 20,
        @Query("order") order: String = "relevance",
        @Query("textFormat") textFormat: String = "plainText",
        @Query("key") apiKey: String
    ): YouTubeCommentsResponse

    // OAuth-protected account endpoints. Authorization must be "Bearer <access token>".
    @GET("channels")
    suspend fun getMyChannel(
        @Header("Authorization") authorization: String,
        @Query("part") part: String = "snippet,statistics,contentDetails",
        @Query("mine") mine: Boolean = true
    ): YouTubeChannelsResponse

    @GET("subscriptions")
    suspend fun getMySubscriptions(
        @Header("Authorization") authorization: String,
        @Query("part") part: String = "snippet,contentDetails",
        @Query("mine") mine: Boolean = true,
        @Query("maxResults") maxResults: Int = 50,
        @Query("pageToken") pageToken: String? = null
    ): YouTubeSubscriptionsResponse

    @GET("playlists")
    suspend fun getMyPlaylists(
        @Header("Authorization") authorization: String,
        @Query("part") part: String = "snippet,status,contentDetails",
        @Query("mine") mine: Boolean = true,
        @Query("maxResults") maxResults: Int = 50,
        @Query("pageToken") pageToken: String? = null
    ): YouTubePlaylistsResponse

    @GET("playlistItems")
    suspend fun getPlaylistItems(
        @Header("Authorization") authorization: String,
        @Query("part") part: String = "snippet,contentDetails",
        @Query("playlistId") playlistId: String,
        @Query("maxResults") maxResults: Int = 50,
        @Query("pageToken") pageToken: String? = null
    ): YouTubePlaylistItemsResponse

    @POST("playlists")
    suspend fun createPlaylist(
        @Header("Authorization") authorization: String,
        @Query("part") part: String = "snippet,status",
        @Body request: PlaylistInsertRequest
    ): YouTubePlaylistDto

    @POST("playlistItems")
    suspend fun addVideoToPlaylist(
        @Header("Authorization") authorization: String,
        @Query("part") part: String = "snippet",
        @Body request: PlaylistItemInsertRequest
    ): YouTubePlaylistItemDto

    @DELETE("playlistItems")
    suspend fun removeVideoFromPlaylist(
        @Header("Authorization") authorization: String,
        @Query("id") playlistItemId: String
    )

    @POST("videos/rate")
    suspend fun rateVideo(
        @Header("Authorization") authorization: String,
        @Query("id") videoId: String,
        @Query("rating") rating: String
    )

    @POST("commentThreads")
    suspend fun addComment(
        @Header("Authorization") authorization: String,
        @Query("part") part: String = "snippet",
        @Body request: CommentThreadInsertRequest
    ): CommentThreadDto

}
