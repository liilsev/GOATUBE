package com.example.data.remote

import com.example.BuildConfig

object YouTubeApiConfig {
    const val BASE_URL = "https://www.googleapis.com/youtube/v3/"

    val apiKey: String
        get() = BuildConfig.YOUTUBE_API_KEY.trim()

    fun hasValidApiKey(): Boolean {
        val key = apiKey
        return key.isNotBlank() &&
            key != "MY_YOUTUBE_API_KEY" &&
            !key.startsWith("MY_")
    }
}
