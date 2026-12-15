package com.example.ui.screens

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FeedCategory
import com.example.data.model.VideoItem
import com.example.ui.FeedUiState
import com.example.ui.components.ApiSetupCard
import com.example.ui.components.VideoCard
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.YtBlackOnWhite
import com.example.ui.theme.YtRed
import com.example.ui.theme.YtWhitePill

@Composable
fun HomeScreen(
    feedState: FeedUiState,
    selectedCategory: FeedCategory,
    downloadedIds: Set<String>,
    watchLaterIds: Set<String>,
    onSelectCategory: (FeedCategory) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onToggleWatchLater: (VideoItem) -> Unit,
    onSaveToPlaylist: (VideoItem) -> Unit,
    onOpenOffline: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianBg, Color(0xFF101827), ObsidianBg)))
    ) {
        // Authentic YouTube Android Filter Chip Bar (white active pill, #272727 inactive pills)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianBg)
        ) {
            items(FeedCategory.entries) { category ->
                val selected = category == selectedCategory
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) YtWhitePill else ObsidianSurfaceHigh,
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectCategory(category) }
                        .testTag("category_chip_${category.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) YtBlackOnWhite else TextPrimary
                        )
                    }
                }
            }
        }

        when (feedState) {
            is FeedUiState.Loading -> {
                // YouTube-style skeleton shimmer placeholders
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    repeat(3) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .background(ObsidianSurfaceContainer)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianSurfaceHigh)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.85f)
                                            .height(14.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(ObsidianSurfaceHigh)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.55f)
                                            .height(12.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(ObsidianSurfaceContainer)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            is FeedUiState.MissingApiKey -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ApiSetupCard(
                        title = stringResource(R.string.api_key_missing_title),
                        subtitle = stringResource(R.string.api_key_missing_subtitle),
                        onRetry = onRetry,
                        onOpenOffline = onOpenOffline
                    )
                }
            }

            is FeedUiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ApiSetupCard(
                        title = "Feed Unavailable",
                        subtitle = feedState.message,
                        onRetry = onRetry,
                        onOpenOffline = onOpenOffline
                    )
                }
            }

            is FeedUiState.Success -> {
                if (feedState.videos.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No videos found for ${selectedCategory.label}",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onRetry,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = YtWhitePill,
                                    contentColor = YtBlackOnWhite
                                )
                            ) {
                                Text("Refresh")
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columns = if (maxWidth >= 700.dp) 2 else 1
                        val isMultiColumn = columns > 1
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(
                                start = if (isMultiColumn) 16.dp else 0.dp,
                                end = if (isMultiColumn) 16.dp else 0.dp,
                                top = 4.dp,
                                bottom = 96.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (isMultiColumn) 16.dp else 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = feedState.videos,
                                key = { it.id }
                            ) { video ->
                                VideoCard(
                                    video = video,
                                    isDownloaded = downloadedIds.contains(video.id),
                                    isInWatchLater = watchLaterIds.contains(video.id),
                                    onToggleWatchLater = { onToggleWatchLater(video) },
                                    onSaveToPlaylist = { onSaveToPlaylist(video) },
                                    roundedThumbnail = isMultiColumn,
                                    onClick = { onVideoClick(video) }
                                )
                            }

                            if (feedState.nextPageToken != null) {
                                item(span = { GridItemSpan(columns) }) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (feedState.isLoadingMore) {
                                            CircularProgressIndicator(color = YtRed)
                                        } else {
                                            OutlinedButton(
                                                onClick = onLoadMore,
                                                shape = CircleShape,
                                                modifier = Modifier.testTag("load_more_feed_button")
                                            ) {
                                                Text("Load more videos", color = TextPrimary)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
