package com.example.ui

import androidx.lifecycle.ViewModel
import com.google.firebase.auth.FirebaseAuth
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.session.MediaController
import com.example.AppContainer
import com.example.data.local.DownloadedVideoEntity
import com.example.data.local.GoatubeSettings
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistVideoEntity
import com.example.data.local.PlaylistWithVideos
import com.example.data.local.SavedChannelEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.ChannelInfo
import com.example.data.model.FeedCategory
import com.example.data.model.VideoComment
import com.example.data.model.VideoItem
import com.example.data.repository.ApiResult
import com.example.playback.PlaybackUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs

data class GoogleAccountUiState(
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val loading: Boolean = false,
    val error: String? = null
)

sealed interface FeedUiState {
    data object Loading : FeedUiState
    data object MissingApiKey : FeedUiState
    data class Error(val message: String) : FeedUiState
    data class Success(
        val videos: List<VideoItem>,
        val nextPageToken: String? = null,
        val isLoadingMore: Boolean = false
    ) : FeedUiState
}

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data object MissingApiKey : SearchUiState
    data class Error(val message: String) : SearchUiState
    data class Success(
        val query: String,
        val videos: List<VideoItem>,
        val nextPageToken: String? = null
    ) : SearchUiState
}

data class PlayerDetailUiState(
    val selectedVideo: VideoItem? = null,
    val isExpanded: Boolean = false,
    val isResolvingStream: Boolean = false,
    val downloadableStreamUrl: String? = null,
    val candidateDownloadUrls: List<String> = emptyList(),
    val channelInfo: ChannelInfo? = null,
    val relatedVideos: List<VideoItem> = emptyList(),
    val queueVideos: List<VideoItem> = emptyList(),
    val queueTitle: String? = null,
    val comments: List<VideoComment> = emptyList(),
    val isCommentsLoading: Boolean = false,
    val isFullscreen: Boolean = false,
    val statusMessage: String? = null
)

class GoatubeViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _googleAccount = MutableStateFlow(
        FirebaseAuth.getInstance().currentUser?.let {
            GoogleAccountUiState(it.displayName, it.email, it.photoUrl?.toString())
        } ?: GoogleAccountUiState()
    )
    val googleAccount: StateFlow<GoogleAccountUiState> = _googleAccount.asStateFlow()

    // Short-lived YouTube OAuth token. It is intentionally kept in memory only.
    private val _youtubeAccessToken = MutableStateFlow<String?>(null)
    val youtubeAccessToken: StateFlow<String?> = _youtubeAccessToken.asStateFlow()

    fun setYouTubeAccessToken(token: String?) {
        _youtubeAccessToken.value = token
    }

    fun setGoogleAccount(name: String?, email: String?, photoUrl: String?) {
        _googleAccount.value = GoogleAccountUiState(name, email, photoUrl)
    }

    fun setGoogleAccountLoading(loading: Boolean) {
        _googleAccount.update { it.copy(loading = loading, error = null) }
    }

    fun setGoogleAccountError(message: String?) {
        _googleAccount.update { it.copy(loading = false, error = message) }
    }

    fun clearGoogleAccount() {
        _googleAccount.value = GoogleAccountUiState()
        _youtubeAccessToken.value = null
    }

    private val youTubeRepository = container.youTubeRepository
    private val downloadManager = container.offlineDownloadManager
    private val database = container.database
    private val playlistDao = database.playlistDao()
    private val preferencesRepository = container.preferencesRepository
    val playbackConnection = container.playbackConnection

    private val _selectedCategory = MutableStateFlow(FeedCategory.TRENDING)
    val selectedCategory: StateFlow<FeedCategory> = _selectedCategory.asStateFlow()

    private val _feedState = MutableStateFlow<FeedUiState>(FeedUiState.Loading)
    val feedState: StateFlow<FeedUiState> = _feedState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _playerDetail = MutableStateFlow(PlayerDetailUiState())
    val playerDetail: StateFlow<PlayerDetailUiState> = _playerDetail.asStateFlow()

    private val _selectedPlaylistId = MutableStateFlow<String?>(null)
    val selectedPlaylistId: StateFlow<String?> = _selectedPlaylistId.asStateFlow()

    private val _playlistPickerVideo = MutableStateFlow<VideoItem?>(null)
    val playlistPickerVideo: StateFlow<VideoItem?> = _playlistPickerVideo.asStateFlow()

    val playbackState: StateFlow<PlaybackUiState> = playbackConnection.uiState
    val mediaController: StateFlow<MediaController?> = playbackConnection.controller

    val allDownloads: StateFlow<List<DownloadedVideoEntity>> = downloadManager.allDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalStorageBytes: StateFlow<Long> = downloadManager.totalStorageBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = database.watchHistoryDao()
        .observeWatchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscriptions: StateFlow<List<SavedChannelEntity>> = database.savedChannelDao()
        .observeSubscriptions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistsWithVideos: StateFlow<List<PlaylistWithVideos>> = playlistDao
        .observePlaylistsWithVideos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchLaterVideoIds: StateFlow<Set<String>> = playlistDao
        .observeVideoIdsInPlaylist(PlaylistEntity.WATCH_LATER_ID)
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    @Suppress("OPT_IN_USAGE")
    val selectedPlaylistDetail: StateFlow<PlaylistWithVideos?> = _selectedPlaylistId
        .flatMapLatest { id ->
            if (id.isNullOrBlank()) flowOf(null)
            else playlistDao.observePlaylistWithVideos(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    @Suppress("OPT_IN_USAGE")
    val playlistIdsForPickerVideo: StateFlow<Set<String>> = _playlistPickerVideo
        .flatMapLatest { video ->
            if (video == null) flowOf(emptySet())
            else playlistDao.observePlaylistIdsForVideo(video.id).map { it.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    @Suppress("OPT_IN_USAGE")
    val playlistIdsForCurrentVideo: StateFlow<Set<String>> = _playerDetail
        .flatMapLatest { detail ->
            val videoId = detail.selectedVideo?.id
            if (videoId.isNullOrBlank()) flowOf(emptySet())
            else playlistDao.observePlaylistIdsForVideo(videoId).map { it.toSet() }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val settings: StateFlow<GoatubeSettings> = preferencesRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GoatubeSettings())

    @Suppress("OPT_IN_USAGE")
    val isSubscribedToCurrent: StateFlow<Boolean> = _playerDetail
        .flatMapLatest { detail ->
            val channelId = detail.selectedVideo?.channelId
            if (channelId.isNullOrBlank()) flowOf(false)
            else database.savedChannelDao().observeIsSubscribed(channelId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    @Suppress("OPT_IN_USAGE")
    val currentVideoDownload: StateFlow<DownloadedVideoEntity?> = _playerDetail
        .flatMapLatest { detail ->
            val id = detail.selectedVideo?.id
            if (id.isNullOrBlank()) flowOf(null)
            else downloadManager.observeDownload(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private var openVideoJob: Job? = null

    init {
        playbackConnection.connectIfNeeded()
        viewModelScope.launch {
            playlistDao.insertPlaylistIgnore(
                PlaylistEntity(
                    playlistId = PlaylistEntity.WATCH_LATER_ID,
                    name = "Watch Later",
                    description = "Videos saved to watch anytime",
                    isSystemWatchLater = true
                )
            )
        }
        loadFeed(FeedCategory.TRENDING)
    }

    fun selectCategory(category: FeedCategory) {
        if (_selectedCategory.value == category && _feedState.value is FeedUiState.Success) return
        _selectedCategory.value = category
        loadFeed(category)
    }

    fun refreshFeed() {
        loadFeed(_selectedCategory.value)
    }

    private fun loadFeed(category: FeedCategory) {
        viewModelScope.launch {
            _feedState.value = FeedUiState.Loading
            when (val result = youTubeRepository.fetchFeed(category)) {
                is ApiResult.MissingApiKey -> _feedState.value = FeedUiState.MissingApiKey
                is ApiResult.Error -> _feedState.value = FeedUiState.Error(result.message)
                is ApiResult.Success -> _feedState.value = FeedUiState.Success(
                    videos = result.data,
                    nextPageToken = result.nextPageToken
                )
            }
        }
    }

    fun loadMoreFeed() {
        val current = _feedState.value as? FeedUiState.Success ?: return
        val token = current.nextPageToken ?: return
        if (current.isLoadingMore) return

        viewModelScope.launch {
            _feedState.value = current.copy(isLoadingMore = true)
            when (val result = youTubeRepository.fetchFeed(_selectedCategory.value, token)) {
                is ApiResult.Success -> {
                    val combined = (current.videos + result.data).distinctBy { it.id }
                    _feedState.value = FeedUiState.Success(
                        videos = combined,
                        nextPageToken = result.nextPageToken,
                        isLoadingMore = false
                    )
                }
                else -> _feedState.value = current.copy(isLoadingMore = false)
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            _searchState.value = SearchUiState.Idle
        }
    }

    fun submitSearch(rawQuery: String = _searchQuery.value) {
        val query = rawQuery.trim()
        _searchQuery.value = query
        if (query.isEmpty()) return

        viewModelScope.launch {
            _searchState.value = SearchUiState.Loading
            when (val result = youTubeRepository.searchVideos(query)) {
                is ApiResult.MissingApiKey -> _searchState.value = SearchUiState.MissingApiKey
                is ApiResult.Error -> _searchState.value = SearchUiState.Error(result.message)
                is ApiResult.Success -> _searchState.value = SearchUiState.Success(
                    query = query,
                    videos = result.data,
                    nextPageToken = result.nextPageToken
                )
            }
        }
    }

    fun openVideo(
        video: VideoItem,
        startPositionMs: Long = 0L,
        queueVideos: List<VideoItem> = emptyList(),
        queueTitle: String? = null
    ) {
        openVideoJob?.cancel()
        openVideoJob = viewModelScope.launch {
            _playerDetail.value = PlayerDetailUiState(
                selectedVideo = video,
                isExpanded = true,
                isResolvingStream = true,
                downloadableStreamUrl = video.directStreamUrl,
                queueVideos = queueVideos,
                queueTitle = queueTitle,
                isCommentsLoading = !video.id.startsWith("direct_")
            )

            // Save to watch history immediately
            database.watchHistoryDao().upsertHistory(
                WatchHistoryEntity(
                    videoId = video.id,
                    title = video.title,
                    channelTitle = video.channelTitle,
                    channelId = video.channelId,
                    thumbnailUrl = video.thumbnailUrl,
                    durationFormatted = video.durationFormatted,
                    viewCount = video.viewCount,
                    directStreamUrl = video.directStreamUrl,
                    lastPositionMs = startPositionMs
                )
            )

            // 1. Prefer offline downloaded file if present
            val completedDownload = downloadManager.getCompletedDownload(video.id)
            val speed = settings.value.preferredPlaybackSpeed
            if (completedDownload != null) {
                playbackConnection.playNative(
                    video = video,
                    streamOrFilePath = completedDownload.localFilePath,
                    isOfflineFile = true,
                    startPositionMs = startPositionMs,
                    speed = speed
                )
                _playerDetail.update {
                    it.copy(
                        isResolvingStream = false,
                        downloadableStreamUrl = completedDownload.sourceStreamUrl
                    )
                }
            } else if (!video.directStreamUrl.isNullOrBlank()) {
                playbackConnection.playNative(
                    video = video,
                    streamOrFilePath = video.directStreamUrl,
                    isOfflineFile = false,
                    startPositionMs = startPositionMs,
                    speed = speed
                )
                _playerDetail.update {
                    it.copy(
                        isResolvingStream = false,
                        downloadableStreamUrl = video.directStreamUrl
                    )
                }
            } else {
                // 2. Attempt clean stream resolution for native Media3 background playback + offline download
                val resolved = youTubeRepository.resolveStream(video.id)
                if (resolved?.playbackUrl != null) {
                    playbackConnection.playNative(
                        video = video,
                        streamOrFilePath = resolved.playbackUrl,
                        isOfflineFile = false,
                        startPositionMs = startPositionMs,
                        speed = speed,
                        candidates = resolved.playbackCandidates
                    )
                    _playerDetail.update {
                        it.copy(
                            isResolvingStream = false,
                            downloadableStreamUrl = resolved.downloadableMp4Url,
                            candidateDownloadUrls = resolved.candidateDownloadUrls
                        )
                    }
                } else {
                    playbackConnection.showPlaybackError(
                        video = video,
                        message = "Could not load video stream. Tap Retry or play a direct stream in Offline."
                    )
                    _playerDetail.update {
                        it.copy(
                            isResolvingStream = false,
                            downloadableStreamUrl = null,
                            candidateDownloadUrls = emptyList()
                        )
                    }
                }
            }

            // Hydrate channel, related videos, and comments in parallel
            launch {
                val channel = youTubeRepository.fetchChannelInfo(video.channelId)
                _playerDetail.update { it.copy(channelInfo = channel) }
            }
            launch {
                val related = youTubeRepository.fetchRelatedVideos(video)
                _playerDetail.update { it.copy(relatedVideos = related) }
            }
            launch {
                val comments = youTubeRepository.fetchComments(video.id)
                _playerDetail.update { it.copy(comments = comments, isCommentsLoading = false) }
            }
        }
    }

    fun openDownloadedVideo(entity: DownloadedVideoEntity) {
        val item = VideoItem(
            id = entity.videoId,
            title = entity.title,
            channelId = entity.channelId,
            channelTitle = entity.channelTitle,
            thumbnailUrl = entity.thumbnailUrl,
            durationFormatted = entity.durationFormatted,
            viewCount = entity.viewCount,
            directStreamUrl = entity.sourceStreamUrl
        )
        openVideo(item)
    }

    fun openHistoryVideo(entity: WatchHistoryEntity) {
        val item = VideoItem(
            id = entity.videoId,
            title = entity.title,
            channelId = entity.channelId,
            channelTitle = entity.channelTitle,
            thumbnailUrl = entity.thumbnailUrl,
            durationFormatted = entity.durationFormatted,
            viewCount = entity.viewCount,
            directStreamUrl = entity.directStreamUrl
        )
        openVideo(item, startPositionMs = entity.lastPositionMs)
    }

    // Playlist & Watch Later actions
    fun openPlaylistPicker(video: VideoItem) {
        _playlistPickerVideo.value = video
    }

    fun dismissPlaylistPicker() {
        _playlistPickerVideo.value = null
    }

    fun openPlaylistDetail(playlistId: String) {
        _selectedPlaylistId.value = playlistId
    }

    fun closePlaylistDetail() {
        _selectedPlaylistId.value = null
    }

    fun toggleWatchLater(video: VideoItem) {
        viewModelScope.launch {
            ensureWatchLaterExists()
            val exists = playlistDao.isVideoInPlaylist(PlaylistEntity.WATCH_LATER_ID, video.id)
            if (exists) {
                playlistDao.removeVideoFromPlaylist(PlaylistEntity.WATCH_LATER_ID, video.id)
            } else {
                playlistDao.addVideoToPlaylist(video.toPlaylistVideoEntity(PlaylistEntity.WATCH_LATER_ID))
            }
        }
    }

    fun toggleVideoInPlaylist(playlistId: String, video: VideoItem) {
        viewModelScope.launch {
            val exists = playlistDao.isVideoInPlaylist(playlistId, video.id)
            if (exists) {
                playlistDao.removeVideoFromPlaylist(playlistId, video.id)
            } else {
                playlistDao.addVideoToPlaylist(video.toPlaylistVideoEntity(playlistId))
            }
        }
    }

    fun createPlaylist(
        name: String,
        description: String = "",
        initialVideo: VideoItem? = null
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val newId = "pl_${UUID.randomUUID()}"
            playlistDao.upsertPlaylist(
                PlaylistEntity(
                    playlistId = newId,
                    name = cleanName,
                    description = description.trim(),
                    isSystemWatchLater = false
                )
            )
            if (initialVideo != null) {
                playlistDao.addVideoToPlaylist(initialVideo.toPlaylistVideoEntity(newId))
            }
        }
    }

    fun renamePlaylist(playlistId: String, newName: String, newDescription: String) {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            playlistDao.updatePlaylistInfo(playlistId, cleanName, newDescription.trim())
        }
    }

    fun deletePlaylist(playlistId: String) {
        if (playlistId == PlaylistEntity.WATCH_LATER_ID) return
        viewModelScope.launch {
            playlistDao.deletePlaylist(playlistId)
            if (_selectedPlaylistId.value == playlistId) {
                _selectedPlaylistId.value = null
            }
        }
    }

    fun removeVideoFromPlaylist(playlistId: String, videoId: String) {
        viewModelScope.launch {
            playlistDao.removeVideoFromPlaylist(playlistId, videoId)
        }
    }

    fun playPlaylist(playlist: PlaylistWithVideos, startVideoId: String? = null) {
        val ordered = playlist.orderedVideos
        if (ordered.isEmpty()) return
        val items = ordered.map { it.toVideoItem() }
        val target = if (startVideoId != null) {
            items.firstOrNull { it.id == startVideoId } ?: items.first()
        } else {
            items.first()
        }
        openVideo(
            video = target,
            queueVideos = items,
            queueTitle = playlist.playlist.name
        )
    }

    fun retryCurrentVideo() {
        val detail = _playerDetail.value
        val video = detail.selectedVideo ?: return
        openVideo(
            video = video,
            queueVideos = detail.queueVideos,
            queueTitle = detail.queueTitle
        )
    }

    fun playNextInQueue() {
        val detail = _playerDetail.value
        val current = detail.selectedVideo ?: return
        val list = if (detail.queueVideos.isNotEmpty()) detail.queueVideos else detail.relatedVideos
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == current.id }
        val next = when {
            idx >= 0 && idx + 1 < list.size -> list[idx + 1]
            idx == -1 -> list.first()
            else -> return
        }
        openVideo(
            video = next,
            queueVideos = detail.queueVideos,
            queueTitle = detail.queueTitle
        )
    }

    fun playPreviousInQueue() {
        val detail = _playerDetail.value
        val current = detail.selectedVideo ?: return
        val list = detail.queueVideos
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == current.id }
        if (idx > 0) {
            openVideo(
                video = list[idx - 1],
                queueVideos = detail.queueVideos,
                queueTitle = detail.queueTitle
            )
        }
    }

    private suspend fun ensureWatchLaterExists() {
        playlistDao.insertPlaylistIgnore(
            PlaylistEntity(
                playlistId = PlaylistEntity.WATCH_LATER_ID,
                name = "Watch Later",
                description = "Videos saved to watch anytime",
                isSystemWatchLater = true
            )
        )
    }

    fun collapsePlayer() {
        persistCurrentPosition()
        _playerDetail.update { it.copy(isExpanded = false, isFullscreen = false) }
    }

    fun expandPlayer() {
        _playerDetail.update { it.copy(isExpanded = true) }
    }

    fun toggleFullscreen() {
        _playerDetail.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun dismissPlayer() {
        persistCurrentPosition()
        playbackConnection.stopAndDismiss()
        _playerDetail.value = PlayerDetailUiState()
    }

    fun downloadActiveVideo() {
        val detail = _playerDetail.value
        val video = detail.selectedVideo ?: return
        val streamUrl = detail.downloadableStreamUrl ?: video.directStreamUrl
        if (!streamUrl.isNullOrBlank()) {
            downloadManager.enqueueDownload(video, streamUrl, detail.candidateDownloadUrls)
            _playerDetail.update { it.copy(statusMessage = "Downloading for offline playback…") }
            return
        }

        viewModelScope.launch {
            _playerDetail.update { it.copy(statusMessage = "Preparing offline stream…") }
            val resolved = youTubeRepository.resolveStream(video.id)
            val mp4 = resolved?.downloadableMp4Url
            if (!mp4.isNullOrBlank()) {
                _playerDetail.update {
                    it.copy(
                        downloadableStreamUrl = mp4,
                        candidateDownloadUrls = resolved.candidateDownloadUrls,
                        statusMessage = null
                    )
                }
                downloadManager.enqueueDownload(video, mp4, resolved.candidateDownloadUrls)
            } else {
                _playerDetail.update {
                    it.copy(statusMessage = "Direct MP4 stream unavailable for this video. Add direct MP4 URLs in Offline.")
                }
            }
        }
    }

    fun clearStatusMessage() {
        _playerDetail.update { it.copy(statusMessage = null) }
    }

    fun deleteDownload(videoId: String) {
        downloadManager.deleteDownload(videoId)
    }

    fun addDirectStream(title: String, url: String, downloadForOffline: Boolean) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        val cleanTitle = title.trim().ifBlank { "Custom Stream" }
        if (downloadForOffline) {
            val video = downloadManager.addDirectStreamDownload(cleanTitle, cleanUrl)
            openVideo(video)
        } else {
            val video = VideoItem(
                id = "direct_${abs(cleanUrl.hashCode())}",
                title = cleanTitle,
                channelId = "direct_stream",
                channelTitle = "Direct Stream",
                durationFormatted = "LIVE",
                directStreamUrl = cleanUrl
            )
            openVideo(video)
        }
    }

    fun toggleSubscribe(video: VideoItem) {
        if (video.channelId.isBlank()) return
        viewModelScope.launch {
            val subscribed = isSubscribedToCurrent.value
            if (subscribed) {
                database.savedChannelDao().unsubscribe(video.channelId)
            } else {
                val info = _playerDetail.value.channelInfo
                database.savedChannelDao().subscribe(
                    SavedChannelEntity(
                        channelId = video.channelId,
                        title = video.channelTitle,
                        avatarUrl = info?.avatarUrl ?: video.channelAvatarUrl,
                        subscriberCount = info?.subscriberCount ?: 0L
                    )
                )
            }
        }
    }

    fun unsubscribeChannel(channelId: String) {
        viewModelScope.launch {
            database.savedChannelDao().unsubscribe(channelId)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            database.watchHistoryDao().clearHistory()
        }
    }

    fun setBackgroundPlayback(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBackgroundPlayback(enabled)
        }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoPlayNext(enabled)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        playbackConnection.setPlaybackSpeed(speed)
        viewModelScope.launch {
            preferencesRepository.setPlaybackSpeed(speed)
        }
    }

    fun onAppBackgrounded() {
        persistCurrentPosition()
        if (!settings.value.backgroundPlaybackEnabled) {
            playbackConnection.pauseForBackgroundRestriction()
        }
    }

    private fun persistCurrentPosition() {
        val videoId = _playerDetail.value.selectedVideo?.id ?: return
        val position = playbackConnection.currentPositionSnapshot()
        if (position > 0L) {
            viewModelScope.launch {
                database.watchHistoryDao().updatePosition(videoId, position)
            }
        }
    }

    private fun VideoItem.toPlaylistVideoEntity(playlistId: String): PlaylistVideoEntity {
        return PlaylistVideoEntity(
            playlistId = playlistId,
            videoId = id,
            title = title,
            channelTitle = channelTitle,
            channelId = channelId,
            thumbnailUrl = thumbnailUrl,
            durationFormatted = durationFormatted,
            viewCount = viewCount,
            directStreamUrl = directStreamUrl
        )
    }

    private fun PlaylistVideoEntity.toVideoItem(): VideoItem {
        return VideoItem(
            id = videoId,
            title = title,
            channelId = channelId,
            channelTitle = channelTitle,
            thumbnailUrl = thumbnailUrl,
            durationFormatted = durationFormatted,
            viewCount = viewCount,
            directStreamUrl = directStreamUrl
        )
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return GoatubeViewModel(container) as T
        }
    }
}
