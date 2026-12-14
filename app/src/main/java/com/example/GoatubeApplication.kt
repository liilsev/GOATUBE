package com.example

import android.app.Application
import com.example.data.local.GoatubeDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.remote.StreamResolver
import com.example.data.remote.YouTubeApiConfig
import com.example.data.remote.YouTubeApiService
import com.example.data.repository.OfflineDownloadManager
import com.example.data.repository.YouTubeRepository
import com.example.playback.PlaybackConnection
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(application: Application) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    private val retrofit: Retrofit = Retrofit.Builder()
        .baseUrl(YouTubeApiConfig.BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    val youTubeApiService: YouTubeApiService = retrofit.create(YouTubeApiService::class.java)

    val streamResolver: StreamResolver = StreamResolver(okHttpClient, moshi)

    val database: GoatubeDatabase = GoatubeDatabase.getInstance(application)

    val youTubeRepository: YouTubeRepository = YouTubeRepository(
        apiService = youTubeApiService,
        streamResolver = streamResolver
    )

    val offlineDownloadManager: OfflineDownloadManager = OfflineDownloadManager(
        context = application,
        downloadedVideoDao = database.downloadedVideoDao(),
        baseClient = okHttpClient
    )

    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(application)

    val playbackConnection: PlaybackConnection = PlaybackConnection(application)
}

class GoatubeApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
