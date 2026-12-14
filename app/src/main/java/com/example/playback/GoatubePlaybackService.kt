package com.example.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.data.remote.StreamResolver

class GoatubePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        fun createHttpFactory(ua: String) = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setUserAgent(ua)

        val defaultFactory = DefaultMediaSourceFactory(
            DefaultDataSource.Factory(this, createHttpFactory(StreamResolver.ANDROID_USER_AGENT))
        )

        var customDrmProvider: DrmSessionManagerProvider? = null
        var customLoadPolicy: LoadErrorHandlingPolicy? = null

        val mergingAwareFactory = object : MediaSource.Factory {
            override fun setDrmSessionManagerProvider(
                drmSessionManagerProvider: DrmSessionManagerProvider
            ): MediaSource.Factory {
                customDrmProvider = drmSessionManagerProvider
                defaultFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
                return this
            }

            override fun setLoadErrorHandlingPolicy(
                loadErrorHandlingPolicy: LoadErrorHandlingPolicy
            ): MediaSource.Factory {
                customLoadPolicy = loadErrorHandlingPolicy
                defaultFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
                return this
            }

            override fun getSupportedTypes(): IntArray = defaultFactory.supportedTypes

            override fun createMediaSource(mediaItem: MediaItem): MediaSource {
                val customUa = mediaItem.mediaMetadata.extras?.getString(EXTRA_USER_AGENT)
                    ?.takeIf { it.isNotBlank() }
                val activeFactory = if (customUa != null) {
                    DefaultMediaSourceFactory(
                        DefaultDataSource.Factory(this@GoatubePlaybackService, createHttpFactory(customUa))
                    ).apply {
                        customDrmProvider?.let { setDrmSessionManagerProvider(it) }
                        customLoadPolicy?.let { setLoadErrorHandlingPolicy(it) }
                    }
                } else {
                    defaultFactory
                }

                val primarySource = activeFactory.createMediaSource(mediaItem)
                val audioUrl = mediaItem.mediaMetadata.extras?.getString(EXTRA_AUDIO_URL)
                if (!audioUrl.isNullOrBlank()) {
                    val audioItem = MediaItem.fromUri(Uri.parse(audioUrl))
                    val audioSource = activeFactory.createMediaSource(audioItem)
                    return MergingMediaSource(primarySource, audioSource)
                }
                return primarySource
            }
        }

        val player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mergingAwareFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_AUDIO_URL = "goatube_audio_url"
        const val EXTRA_USER_AGENT = "goatube_user_agent"
    }
}
