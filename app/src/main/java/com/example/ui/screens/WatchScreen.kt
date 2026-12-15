package com.example.ui.screens

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadedVideoEntity
import com.example.data.local.PlaylistEntity
import com.example.data.model.DownloadStatus
import com.example.data.model.VideoComment
import com.example.data.model.VideoItem
import com.example.data.repository.YouTubeRepository
import com.example.playback.PlaybackUiState
import com.example.ui.PlayerDetailUiState
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.VideoCard
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YtBlackOnWhite
import com.example.ui.theme.YtBlue
import com.example.ui.theme.YtDivider
import com.example.ui.theme.YtRed
import com.example.ui.theme.YtWhitePill
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun WatchScreen(
    detailState: PlayerDetailUiState,
    playbackState: PlaybackUiState,
    mediaController: MediaController?,
    downloadEntity: DownloadedVideoEntity?,
    isSubscribed: Boolean,
    backgroundPlaybackEnabled: Boolean,
    downloadedIds: Set<String>,
    watchLaterIds: Set<String>,
    savedPlaylistIdsForCurrent: Set<String>,
    onCollapse: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onRetryPlayback: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onDownloadClick: () -> Unit,
    onDeleteDownload: (String) -> Unit,
    onToggleSubscribe: (VideoItem) -> Unit,
    onToggleBackgroundPlayback: (Boolean) -> Unit,
    onToggleWatchLater: (VideoItem) -> Unit,
    onOpenPlaylistPicker: (VideoItem) -> Unit,
    onOpenRelatedVideo: (VideoItem) -> Unit,
    onOpenQueueVideo: (VideoItem) -> Unit,
    onDismissStatusMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val video = detailState.selectedVideo ?: return
    var showDescription by remember(video.id) { mutableStateOf(false) }
    var commentsExpanded by remember(video.id) { mutableStateOf(false) }
    var showControls by remember(video.id) { mutableStateOf(true) }
    var likedLocally by remember(video.id) { mutableStateOf(false) }
    val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    val isCurrentInWatchLater = savedPlaylistIdsForCurrent.contains(PlaylistEntity.WATCH_LATER_ID)
    val customPlaylistSaveCount = savedPlaylistIdsForCurrent.count { it != PlaylistEntity.WATCH_LATER_ID }

    val activeQueue = if (detailState.queueVideos.isNotEmpty()) detailState.queueVideos else detailState.relatedVideos
    val currentIdx = activeQueue.indexOfFirst { it.id == video.id }
    val hasPrev = detailState.queueVideos.isNotEmpty() && currentIdx > 0
    val hasNext = activeQueue.isNotEmpty() && (currentIdx == -1 || currentIdx + 1 < activeQueue.size)

    // Auto-hide controls while native video plays
    LaunchedEffect(showControls, playbackState.isPlaying, playbackState.isNativeStream) {
        if (showControls && playbackState.isNativeStream && playbackState.isPlaying) {
            delay(3500L)
            showControls = false
        }
    }

    BackHandler {
        if (detailState.isFullscreen) {
            onToggleFullscreen()
        } else {
            onCollapse()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianBg, Color(0xFF101827), ObsidianBg)))
            .let { if (!detailState.isFullscreen) it.statusBarsPadding() else it }
    ) {
        // Top native video viewport (16:9 edge-to-edge, pure Media3 ExoPlayer)
        Box(
            modifier = if (detailState.isFullscreen) {
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            }
        ) {
            if (video.thumbnailUrl.isNotBlank() &&
                (detailState.isResolvingStream ||
                    playbackState.errorMessage != null ||
                    mediaController == null ||
                    (playbackState.isBuffering && playbackState.currentPositionMs == 0L))
            ) {
                AsyncImage(
                    model = video.thumbnailUrl,
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            when {
                detailState.isResolvingStream -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("watch_loading_spinner")
                        )
                    }
                }

                playbackState.errorMessage != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.ErrorOutline,
                                contentDescription = "Playback error",
                                tint = ErrorRed,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = playbackState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onRetryPlayback,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = YtWhitePill,
                                    contentColor = YtBlackOnWhite
                                ),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("watch_retry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                mediaController != null -> {
                    NativeMedia3PlayerSurface(
                        controller = mediaController,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                showControls = !showControls
                            }
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showControls || !playbackState.isPlaying || playbackState.isBuffering,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        NativePlayerControlsOverlay(
                            playbackState = playbackState,
                            isFullscreen = detailState.isFullscreen,
                            hasPrevious = hasPrev,
                            hasNext = hasNext,
                            onCollapse = {
                                if (detailState.isFullscreen) onToggleFullscreen() else onCollapse()
                            },
                            onToggleFullscreen = onToggleFullscreen,
                            onTogglePlayPause = onTogglePlayPause,
                            onSeekTo = onSeekTo,
                            onSeekBy = onSeekBy,
                            onSkipPrevious = onSkipPrevious,
                            onSkipNext = onSkipNext,
                            onCycleSpeed = {
                                val nextIdx = (speedOptions.indexOf(playbackState.playbackSpeed) + 1) % speedOptions.size
                                onSelectSpeed(speedOptions[nextIdx])
                            },
                            onBackgroundTap = { showControls = false }
                        )
                    }
                }
            }

            // Minimal top bar during Loading / Error states
            if (detailState.isResolvingStream || playbackState.errorMessage != null || mediaController == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (detailState.isFullscreen) onToggleFullscreen() else onCollapse()
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .testTag("watch_collapse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ExpandMore,
                            contentDescription = "Minimize player",
                            tint = Color.White
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (playbackState.errorMessage != null && !video.id.startsWith("direct_")) {
                            IconButton(
                                onClick = onRetryPlayback,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .testTag("watch_refresh_stream_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh stream",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .testTag("watch_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (detailState.isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = "Toggle fullscreen",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        if (!detailState.isFullscreen) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                if (detailState.statusMessage != null) {
                    item {
                        Surface(
                            color = ObsidianSurfaceContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .clickable { onDismissStatusMessage() }
                        ) {
                            Text(
                                text = detailState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = YtBlue,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // 1. YouTube Title + Compact Stats "...more"
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDescription = !showDescription }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = video.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                lineHeight = 25.sp
                            ),
                            color = TextPrimary,
                            maxLines = if (showDescription) 5 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val meta = buildList {
                            if (video.viewCount > 0L) add("${YouTubeRepository.formatCompactCount(video.viewCount)} views")
                            val date = YouTubeRepository.formatRelativeDate(video.publishedAt)
                            if (date.isNotBlank()) add(date)
                        }.joinToString("  ")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (meta.isNotBlank()) "$meta  " else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = if (showDescription) "Show less" else "...more",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                        }

                        AnimatedVisibility(visible = showDescription && video.description.isNotBlank()) {
                            Surface(
                                color = ObsidianSurfaceContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp)
                            ) {
                                Text(
                                    text = video.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary.copy(alpha = 0.9f),
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }

                // 2. YouTube Channel Bar (Avatar + Name + Subs inline + White Subscribe Pill)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelAvatar(
                            avatarUrl = detailState.channelInfo?.avatarUrl ?: video.channelAvatarUrl,
                            channelName = video.channelTitle,
                            sizeDp = 36
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = video.channelTitle,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                val subs = detailState.channelInfo?.subscriberCount ?: 0L
                                if (subs > 0L) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = YouTubeRepository.formatCompactCount(subs),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                        if (video.channelId.isNotBlank() && video.channelId != "direct_stream") {
                            Surface(
                                shape = CircleShape,
                                color = if (isSubscribed) ObsidianSurfaceHigh else YtWhitePill,
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleSubscribe(video) }
                                    .testTag("watch_subscribe_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isSubscribed) {
                                        Icon(
                                            imageVector = Icons.Filled.NotificationsActive,
                                            contentDescription = null,
                                            tint = TextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = if (isSubscribed) "Subscribed" else "Subscribe",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSubscribed) TextPrimary else YtBlackOnWhite
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. YouTube Compact Action Pills Row
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Like Pill
                        item {
                            val totalLikes = video.likeCount + if (likedLocally) 1L else 0L
                            YtActionPill(
                                icon = if (likedLocally) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                label = if (totalLikes > 0L) YouTubeRepository.formatCompactCount(totalLikes) else "Like",
                                active = likedLocally,
                                onClick = { likedLocally = !likedLocally }
                            )
                        }

                        // Save to Playlist Pill
                        item {
                            YtActionPill(
                                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                                label = if (customPlaylistSaveCount > 0) "Saved ($customPlaylistSaveCount)" else "Save",
                                active = customPlaylistSaveCount > 0,
                                onClick = { onOpenPlaylistPicker(video) },
                                modifier = Modifier.testTag("watch_save_playlist_button")
                            )
                        }

                        // Watch Later Pill
                        item {
                            YtActionPill(
                                icon = if (isCurrentInWatchLater) Icons.Filled.WatchLater else Icons.Outlined.WatchLater,
                                label = if (isCurrentInWatchLater) "In Watch Later" else "Watch later",
                                active = isCurrentInWatchLater,
                                onClick = { onToggleWatchLater(video) },
                                modifier = Modifier.testTag("watch_later_button")
                            )
                        }

                        // Download Pill
                        item {
                            val dlStatus = downloadEntity?.let { DownloadStatus.fromValue(it.status) }
                            val isSaved = dlStatus == DownloadStatus.COMPLETED
                            val isDownloading = dlStatus == DownloadStatus.DOWNLOADING || dlStatus == DownloadStatus.QUEUED
                            val dlLabel = when {
                                isSaved -> "Downloaded"
                                isDownloading && (downloadEntity?.fileSizeBytes ?: 0L) > 0L -> {
                                    val pct = ((downloadEntity!!.downloadedBytes * 100) / downloadEntity.fileSizeBytes).toInt()
                                    "Downloading $pct%"
                                }
                                isDownloading -> "Downloading…"
                                else -> "Download"
                            }
                            YtActionPill(
                                icon = if (isSaved) Icons.Filled.CheckCircle else Icons.Filled.Download,
                                label = dlLabel,
                                active = isSaved,
                                onClick = {
                                    if (isSaved) onDeleteDownload(video.id) else onDownloadClick()
                                },
                                modifier = Modifier.testTag("watch_download_button")
                            )
                        }

                        // Background Audio Pill
                        item {
                            YtActionPill(
                                icon = Icons.Filled.Headphones,
                                label = if (backgroundPlaybackEnabled) "BG Play On" else "BG Play Off",
                                active = backgroundPlaybackEnabled,
                                onClick = { onToggleBackgroundPlayback(!backgroundPlaybackEnabled) },
                                modifier = Modifier.testTag("watch_background_toggle")
                            )
                        }

                        // Speed Cycle Pill
                        if (playbackState.isNativeStream) {
                            item {
                                YtActionPill(
                                    icon = Icons.Filled.Speed,
                                    label = "${playbackState.playbackSpeed}x",
                                    active = playbackState.playbackSpeed != 1.0f,
                                    onClick = {
                                        val nextIdx = (speedOptions.indexOf(playbackState.playbackSpeed) + 1) % speedOptions.size
                                        onSelectSpeed(speedOptions[nextIdx])
                                    }
                                )
                            }
                        }
                    }
                }

                // 4. YouTube Comments Preview Box (#212121 rounded 12.dp container)
                if (!video.id.startsWith("direct_")) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianSurfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { commentsExpanded = !commentsExpanded }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Comments",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = TextPrimary
                                        )
                                        if (detailState.comments.isNotEmpty()) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${detailState.comments.size}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (commentsExpanded) "Collapse" else "View all",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                when {
                                    detailState.isCommentsLoading -> {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = TextSecondary
                                            )
                                        }
                                    }

                                    detailState.comments.isEmpty() -> {
                                        Text(
                                            text = "No comments yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }

                                    !commentsExpanded -> {
                                        val topComment = detailState.comments.first()
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            ChannelAvatar(
                                                avatarUrl = topComment.authorAvatarUrl,
                                                channelName = topComment.authorName,
                                                sizeDp = 24
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = topComment.text,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    else -> {
                                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                            detailState.comments.take(10).forEach { comment ->
                                                CommentRow(comment)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Active Playlist Queue Strip (when playing from Watch Later or custom Playlist)
                if (detailState.queueVideos.size > 1) {
                    item {
                        Surface(
                            color = ObsidianSurfaceContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                                        contentDescription = null,
                                        tint = TextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "${detailState.queueTitle ?: "Queue"} · ${detailState.queueVideos.size} videos",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(detailState.queueVideos, key = { "q_${it.id}" }) { queued ->
                                        val isCurrent = queued.id == video.id
                                        Column(
                                            modifier = Modifier
                                                .width(156.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onOpenQueueVideo(queued) }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(88.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(ObsidianSurfaceHigh)
                                            ) {
                                                if (queued.thumbnailUrl.isNotBlank()) {
                                                    AsyncImage(
                                                        model = queued.thumbnailUrl,
                                                        contentDescription = queued.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                if (isCurrent) {
                                                    Surface(
                                                        color = Color.Black.copy(alpha = 0.78f),
                                                        shape = RoundedCornerShape(4.dp),
                                                        modifier = Modifier
                                                            .align(Alignment.BottomStart)
                                                            .padding(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "PLAYING",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = YtRed,
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = queued.title,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isCurrent) YtBlue else TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = queued.channelTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // 6. Up Next Edge-to-Edge Feed (identical to YouTube Watch Up Next)
                if (detailState.relatedVideos.isNotEmpty()) {
                    item {
                        HorizontalDivider(color = YtDivider, thickness = 0.5.dp)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    items(detailState.relatedVideos, key = { it.id }) { related ->
                        VideoCard(
                            video = related,
                            isDownloaded = downloadedIds.contains(related.id),
                            isInWatchLater = watchLaterIds.contains(related.id),
                            onToggleWatchLater = { onToggleWatchLater(related) },
                            onSaveToPlaylist = { onOpenPlaylistPicker(related) },
                            roundedThumbnail = false,
                            onClick = { onOpenRelatedVideo(related) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YtActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = if (active) YtWhitePill.copy(alpha = 0.18f) else ObsidianSurfaceHigh,
        modifier = modifier
            .height(34.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (active && icon == Icons.Outlined.WatchLater) Icons.Filled.Check else icon,
                contentDescription = label,
                tint = if (active) YtBlue else TextPrimary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun NativePlayerControlsOverlay(
    playbackState: PlaybackUiState,
    isFullscreen: Boolean,
    hasPrevious: Boolean,
    hasNext: Boolean,
    onCollapse: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleSpeed: () -> Unit,
    onBackgroundTap: () -> Unit
) {
    val duration = playbackState.durationMs.coerceAtLeast(0L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val liveFraction = if (duration > 0L) {
        (playbackState.currentPositionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val displayFraction = if (isScrubbing) scrubFraction else liveFraction
    val displayPositionMs = if (isScrubbing) (scrubFraction * duration).toLong() else playbackState.currentPositionMs

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onBackgroundTap
            )
    ) {
        // Top Row: Down chevron + Speed pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onCollapse,
                modifier = Modifier.testTag("watch_collapse_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = "Minimize player",
                    tint = Color.White
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = CircleShape,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onCycleSpeed)
                    .testTag("player_speed_pill")
            ) {
                Text(
                    text = "${playbackState.playbackSpeed}x",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Center Transport Controls (dark translucent circle play button, real YouTube layout)
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasPrevious) {
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.testTag("player_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = "Previous video",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }

            IconButton(
                onClick = { onSeekBy(-10_000L) },
                modifier = Modifier.testTag("player_rewind_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Replay10,
                    contentDescription = "Rewind 10 seconds",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onTogglePlayPause)
                    .testTag("player_play_pause_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (playbackState.isBuffering) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = { onSeekBy(10_000L) },
                modifier = Modifier.testTag("player_forward_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Forward10,
                    contentDescription = "Forward 10 seconds",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }

            if (hasNext) {
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.testTag("player_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next video",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        // Bottom Timestamps, Fullscreen Toggle, and YouTube Red Progress Scrubber
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatPlaybackTime(displayPositionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                    Text(
                        text = " / ${formatPlaybackTime(duration)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f)
                    )
                }

                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("watch_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = "Toggle fullscreen",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Slider(
                value = displayFraction,
                onValueChange = { fraction ->
                    isScrubbing = true
                    scrubFraction = fraction
                },
                onValueChangeFinished = {
                    val targetMs = (scrubFraction * duration).toLong()
                    onSeekTo(targetMs)
                    isScrubbing = false
                },
                enabled = duration > 0L,
                colors = SliderDefaults.colors(
                    thumbColor = YtRed,
                    activeTrackColor = YtRed,
                    inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .padding(horizontal = 4.dp)
                    .testTag("player_seek_slider")
            )
        }
    }
}

private fun formatPlaybackTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format("%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format("%d:%02d", minutes, seconds)
    }
}

@Composable
private fun CommentRow(comment: VideoComment) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        ChannelAvatar(
            avatarUrl = comment.authorAvatarUrl,
            channelName = comment.authorName,
            sizeDp = 28
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = comment.authorName,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun NativeMedia3PlayerSurface(
    controller: MediaController,
    modifier: Modifier = Modifier
) {
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    DisposableEffect(controller) {
        playerViewRef?.player = controller
        onDispose {
            playerViewRef?.player = null
        }
    }

    AndroidView(
        factory = { ctx ->
            val view = LayoutInflater.from(ctx)
                .inflate(R.layout.goatube_player_view, null, false) as PlayerView
            view.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            view.player = controller
            playerViewRef = view
            view
        },
        update = { view ->
            if (view.player !== controller) {
                view.player = controller
            }
        },
        modifier = modifier
    )
}
