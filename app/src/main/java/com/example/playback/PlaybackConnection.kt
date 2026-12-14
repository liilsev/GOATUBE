package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.VideoItem
import com.example.data.remote.PlaybackCandidate
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackUiState(
    val activeVideo: VideoItem? = null,
    val isNativeStream: Boolean = false,
    val isOfflineFile: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

class PlaybackConnection(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()

    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private var progressJob: Job? = null
    private var candidateStreams: List<PlaybackCandidate> = emptyList()
    private var currentCandidateIndex: Int = 0
    private var activeStartPositionMs: Long = 0L
    private var activeSpeed: Float = 1.0f

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressPolling() else progressJob?.cancel()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val ctrl = _controller.value
            _uiState.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = ctrl?.duration?.takeIf { d -> d > 0 } ?: it.durationMs,
                    bufferedPositionMs = ctrl?.bufferedPosition?.coerceAtLeast(0L) ?: it.bufferedPositionMs
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val state = _uiState.value
            val video = state.activeVideo
            val ctrl = _controller.value

            // Try next resolved native stream candidate (muxed MP4, HLS, or adaptive HD video+audio)
            if (video != null && !state.isOfflineFile && ctrl != null && currentCandidateIndex + 1 < candidateStreams.size) {
                try {
                    currentCandidateIndex++
                    val nextCandidate = candidateStreams[currentCandidateIndex]
                    _uiState.update { it.copy(isBuffering = true, errorMessage = null) }
                    val item = buildMediaItem(
                        video = video,
                        uri = Uri.parse(nextCandidate.videoUrl),
                        audioUrl = nextCandidate.audioUrl,
                        userAgent = nextCandidate.userAgent
                    )
                    ctrl.setMediaItem(item)
                    if (activeStartPositionMs > 0L) {
                        ctrl.seekTo(activeStartPositionMs)
                    }
                    ctrl.setPlaybackSpeed(activeSpeed)
                    ctrl.prepare()
                    ctrl.play()
                    return
                } catch (_: Exception) {
                    // Fall through to native error UI
                }
            }

            progressJob?.cancel()
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Unable to play this video stream"
                )
            }
        }
    }

    fun connectIfNeeded(onConnected: ((MediaController) -> Unit)? = null) {
        val existing = _controller.value
        if (existing != null && existing.isConnected) {
            onConnected?.invoke(existing)
            return
        }
        if (onConnected != null) {
            pendingActions.add(onConnected)
        }
        if (controllerFuture != null) return

        val sessionToken = SessionToken(
            context,
            ComponentName(context, GoatubePlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val mediaController = future.get()
                    mediaController.addListener(playerListener)
                    _controller.value = mediaController
                    val queued = pendingActions.toList()
                    pendingActions.clear()
                    queued.forEach { action -> action(mediaController) }
                } catch (e: Exception) {
                    pendingActions.clear()
                    _uiState.update { it.copy(errorMessage = e.localizedMessage ?: "Media service connection failed") }
                } finally {
                    controllerFuture = null
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun playNative(
        video: VideoItem,
        streamOrFilePath: String,
        isOfflineFile: Boolean,
        startPositionMs: Long = 0L,
        speed: Float = 1.0f,
        candidates: List<PlaybackCandidate> = emptyList()
    ) {
        val resolvedCandidates = if (isOfflineFile) {
            listOf(PlaybackCandidate(streamOrFilePath))
        } else {
            val baseList = if (candidates.any { it.videoUrl == streamOrFilePath }) {
                candidates
            } else {
                listOf(PlaybackCandidate(streamOrFilePath)) + candidates
            }
            baseList
                .filter { it.videoUrl.isNotBlank() }
                .distinctBy { Triple(it.videoUrl, it.audioUrl, it.userAgent) }
        }
        candidateStreams = resolvedCandidates
        currentCandidateIndex = 0
        activeStartPositionMs = startPositionMs
        activeSpeed = speed

        _uiState.value = PlaybackUiState(
            activeVideo = video,
            isNativeStream = true,
            isOfflineFile = isOfflineFile,
            isBuffering = true,
            playbackSpeed = speed,
            errorMessage = null
        )

        connectIfNeeded { ctrl ->
            val primary = resolvedCandidates.firstOrNull() ?: return@connectIfNeeded
            val uri = if (isOfflineFile) {
                Uri.fromFile(File(primary.videoUrl))
            } else {
                Uri.parse(primary.videoUrl)
            }
            val item = buildMediaItem(video, uri, primary.audioUrl, primary.userAgent)
            ctrl.setMediaItem(item)
            if (startPositionMs > 0L) {
                ctrl.seekTo(startPositionMs)
            }
            ctrl.setPlaybackSpeed(speed)
            ctrl.prepare()
            ctrl.play()
        }
    }

    fun showPlaybackError(video: VideoItem, message: String) {
        progressJob?.cancel()
        candidateStreams = emptyList()
        currentCandidateIndex = 0
        _controller.value?.stop()
        _controller.value?.clearMediaItems()
        _uiState.value = PlaybackUiState(
            activeVideo = video,
            isNativeStream = true,
            isOfflineFile = false,
            isPlaying = false,
            isBuffering = false,
            playbackSpeed = activeSpeed,
            errorMessage = message
        )
    }

    fun togglePlayPause() {
        val ctrl = _controller.value ?: return
        if (ctrl.playbackState == Player.STATE_ENDED) {
            ctrl.seekTo(0L)
            ctrl.play()
        } else if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
            ctrl.play()
        }
    }

    fun pauseForBackgroundRestriction() {
        val ctrl = _controller.value ?: return
        if (ctrl.isPlaying) ctrl.pause()
    }

    fun seekTo(positionMs: Long) {
        val ctrl = _controller.value ?: return
        val maxDur = ctrl.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = positionMs.coerceIn(0L, maxDur)
        ctrl.seekTo(target)
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    fun seekBy(deltaMs: Long) {
        val ctrl = _controller.value ?: return
        val maxDur = ctrl.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (ctrl.currentPosition + deltaMs).coerceIn(0L, maxDur)
        ctrl.seekTo(target)
        _uiState.update { it.copy(currentPositionMs = target) }
    }

    fun setPlaybackSpeed(speed: Float) {
        activeSpeed = speed
        _controller.value?.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun stopAndDismiss() {
        progressJob?.cancel()
        candidateStreams = emptyList()
        currentCandidateIndex = 0
        _controller.value?.stop()
        _controller.value?.clearMediaItems()
        _uiState.value = PlaybackUiState()
    }

    fun currentPositionSnapshot(): Long = _controller.value?.currentPosition ?: 0L

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val ctrl = _controller.value
                if (ctrl != null) {
                    _uiState.update {
                        it.copy(
                            currentPositionMs = ctrl.currentPosition.coerceAtLeast(0L),
                            bufferedPositionMs = ctrl.bufferedPosition.coerceAtLeast(0L),
                            durationMs = ctrl.duration.takeIf { d -> d > 0 } ?: it.durationMs
                        )
                    }
                }
                delay(400L)
            }
        }
    }

    private fun buildMediaItem(
        video: VideoItem,
        uri: Uri,
        audioUrl: String? = null,
        userAgent: String? = null
    ): MediaItem {
        val extras = if (!audioUrl.isNullOrBlank() || !userAgent.isNullOrBlank()) {
            Bundle().apply {
                if (!audioUrl.isNullOrBlank()) {
                    putString(GoatubePlaybackService.EXTRA_AUDIO_URL, audioUrl)
                }
                if (!userAgent.isNullOrBlank()) {
                    putString(GoatubePlaybackService.EXTRA_USER_AGENT, userAgent)
                }
            }
        } else {
            null
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(video.title)
            .setArtist(video.channelTitle)
            .setArtworkUri(video.thumbnailUrl.takeIf { it.isNotBlank() }?.let { Uri.parse(it) })
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(video.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }
}
