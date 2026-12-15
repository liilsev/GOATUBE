package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WatchLater
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.GoatubeSettings
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistVideoEntity
import com.example.data.local.PlaylistWithVideos
import com.example.data.local.SavedChannelEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.repository.YouTubeRepository
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CreateOrEditPlaylistDialog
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

@Composable
fun LibraryScreen(
    settings: GoatubeSettings,
    playlists: List<PlaylistWithVideos>,
    selectedPlaylistDetail: PlaylistWithVideos?,
    downloadedIds: Set<String>,
    subscriptions: List<SavedChannelEntity>,
    watchHistory: List<WatchHistoryEntity>,
    onOpenPlaylist: (String) -> Unit,
    onClosePlaylist: () -> Unit,
    onCreatePlaylist: (name: String, description: String) -> Unit,
    onRenamePlaylist: (playlistId: String, name: String, description: String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onPlayPlaylist: (PlaylistWithVideos, PlaylistVideoEntity?) -> Unit,
    onRemoveVideoFromPlaylist: (playlistId: String, videoId: String) -> Unit,
    onToggleBackgroundPlayback: (Boolean) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    onSelectPlaybackSpeed: (Float) -> Unit,
    onOpenHistoryVideo: (WatchHistoryEntity) -> Unit,
    onUnsubscribeChannel: (String) -> Unit,
    onClearHistory: () -> Unit,
    accountName: String?,
    accountEmail: String?,
    accountPhotoUrl: String?,
    accountLoading: Boolean,
    accountError: String?,
    onGoogleSignIn: () -> Unit,
    onGoogleSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedPlaylistDetail != null) {
        PlaylistDetailScreen(
            playlistWithVideos = selectedPlaylistDetail,
            downloadedIds = downloadedIds,
            onBack = onClosePlaylist,
            onPlayAll = { onPlayPlaylist(selectedPlaylistDetail, null) },
            onPlayVideo = { videoEntity -> onPlayPlaylist(selectedPlaylistDetail, videoEntity) },
            onRemoveVideo = { videoId ->
                onRemoveVideoFromPlaylist(selectedPlaylistDetail.playlist.playlistId, videoId)
            },
            onRenamePlaylist = { name, desc ->
                onRenamePlaylist(selectedPlaylistDetail.playlist.playlistId, name, desc)
            },
            onDeletePlaylist = { onDeletePlaylist(selectedPlaylistDetail.playlist.playlistId) },
            modifier = modifier
        )
        return
    }

    val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    val watchLater = playlists.firstOrNull { it.playlist.isSystemWatchLater }
    val customPlaylists = playlists.filterNot { it.playlist.isSystemWatchLater }
    val allPlaylistsOrdered = buildList {
        if (watchLater != null) add(watchLater)
        addAll(customPlaylists)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianBg, Color(0xFF101827), ObsidianBg))),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Authentic YouTube "You" Profile Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!accountPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = accountPhotoUrl,
                        contentDescription = "Google account photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(CircleShape)
                    )
                } else {
                    Box(
                        modifier = Modifier.size(56.dp).clip(CircleShape).background(YtRed),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = accountName?.firstOrNull()?.uppercase() ?: "G",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = accountName ?: "GOATUBE",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = accountEmail ?: "Sign in to connect your Google account",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${playlists.size} playlists · ${subscriptions.size} subscriptions",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                androidx.compose.material3.TextButton(
                    onClick = if (accountEmail == null) onGoogleSignIn else onGoogleSignOut,
                    enabled = !accountLoading
                ) {
                    Text(if (accountLoading) "Please wait…" else if (accountEmail == null) "Sign in" else "Sign out")
                }
            }
        }

        if (!accountError.isNullOrBlank()) {
            item {
                Text(
                    text = accountError,
                    color = YtRed,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // YouTube "History" Horizontal Shelf
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "History",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                    }
                    if (watchHistory.isNotEmpty()) {
                        Surface(
                            shape = CircleShape,
                            color = ObsidianSurfaceHigh,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onClearHistory)
                                .testTag("clear_history_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = null,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (watchHistory.isEmpty()) {
                    Text(
                        text = stringResource(R.string.empty_history_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(watchHistory, key = { it.videoId }) { history ->
                            Column(
                                modifier = Modifier
                                    .width(156.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenHistoryVideo(history) }
                                    .testTag("history_item_${history.videoId}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(88.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ObsidianSurfaceContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (history.thumbnailUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = history.thumbnailUrl,
                                            contentDescription = history.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = TextPrimary
                                        )
                                    }
                                    if (history.durationFormatted.isNotBlank()) {
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.82f),
                                            shape = RoundedCornerShape(4.dp),
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(5.dp)
                                        ) {
                                            Text(
                                                text = history.durationFormatted,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = history.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = history.channelTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // YouTube "Playlists" Horizontal Shelf (Watch Later + Custom Playlists)
        item {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.playlists_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Surface(
                        shape = CircleShape,
                        color = ObsidianSurfaceHigh,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showCreatePlaylistDialog = true }
                            .testTag("library_new_playlist_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "New",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(allPlaylistsOrdered, key = { it.playlist.playlistId }) { entry ->
                        YtPlaylistShelfCard(
                            entry = entry,
                            onClick = { onOpenPlaylist(entry.playlist.playlistId) },
                            modifier = Modifier.testTag(
                                if (entry.playlist.isSystemWatchLater) "library_watch_later_card"
                                else "playlist_card_${entry.playlist.playlistId}"
                            )
                        )
                    }
                }
            }
        }

        // Subscribed Channels Horizontal Strip
        if (subscriptions.isNotEmpty()) {
            item {
                Column {
                    Text(
                        text = "Subscriptions",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(subscriptions, key = { it.channelId }) { channel ->
                            Column(
                                modifier = Modifier
                                    .width(84.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onUnsubscribeChannel(channel.channelId) },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ChannelAvatar(
                                    avatarUrl = channel.avatarUrl,
                                    channelName = channel.title,
                                    sizeDp = 54
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = channel.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Subscribed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Clean YouTube Settings Section
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(color = YtDivider, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Headphones,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Playback Settings",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Background playback",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Keep playing audio when minimized or screen off",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = settings.backgroundPlaybackEnabled,
                        onCheckedChange = onToggleBackgroundPlayback,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = YtBlackOnWhite,
                            checkedTrackColor = YtBlue
                        ),
                        modifier = Modifier.testTag("settings_background_playback_switch")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Autoplay next video",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Continue into related videos automatically",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = settings.autoPlayNext,
                        onCheckedChange = onToggleAutoPlayNext,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = YtBlackOnWhite,
                            checkedTrackColor = YtBlue
                        ),
                        modifier = Modifier.testTag("settings_autoplay_switch")
                    )
                }

                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text(
                        text = "Default playback speed",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(speedOptions) { speed ->
                            val selected = settings.preferredPlaybackSpeed == speed
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectPlaybackSpeed(speed) },
                                label = {
                                    Text(
                                        text = "${speed}x",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = YtWhitePill,
                                    selectedLabelColor = YtBlackOnWhite,
                                    containerColor = ObsidianSurfaceHigh,
                                    labelColor = TextPrimary
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreateOrEditPlaylistDialog(
            titleLabel = "New playlist",
            confirmLabel = "Create",
            initialName = "",
            initialDescription = "",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = { name, desc ->
                showCreatePlaylistDialog = false
                onCreatePlaylist(name, desc)
            }
        )
    }
}

@Composable
private fun YtPlaylistShelfCard(
    entry: PlaylistWithVideos,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val videos = entry.orderedVideos
    val coverUrl = videos.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl
    val isWatchLater = entry.playlist.isSystemWatchLater

    Column(
        modifier = modifier
            .width(156.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianSurfaceContainer),
            contentAlignment = Alignment.Center
        ) {
            if (coverUrl != null) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = entry.playlist.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = if (isWatchLater) Icons.Filled.WatchLater else Icons.AutoMirrored.Filled.PlaylistPlay,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Surface(
                color = Color.Black.copy(alpha = 0.82f),
                shape = RoundedCornerShape(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isWatchLater) Icons.Filled.WatchLater else Icons.AutoMirrored.Filled.PlaylistPlay,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "${videos.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = entry.playlist.name,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (isWatchLater) "Private · ${videos.size} videos" else "Playlist · ${videos.size} videos",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
