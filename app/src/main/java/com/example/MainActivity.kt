package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.DownloadStatus
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.example.auth.GoogleAccountAuth
import com.example.ui.GoatubeViewModel
import kotlinx.coroutines.launch
import com.example.ui.components.GoatubeTopBar
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.SaveToPlaylistBottomSheet
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.WatchScreen
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GoatubeTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.YtDivider

private enum class GoatubeDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    SEARCH("search", R.string.nav_explore, Icons.Filled.Search, Icons.Outlined.Search),
    DOWNLOADS("downloads", R.string.nav_downloads, Icons.Filled.DownloadForOffline, Icons.Outlined.DownloadForOffline),
    LIBRARY("library", R.string.nav_library, Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle)
}

class MainActivity : ComponentActivity() {

    private val viewModel: GoatubeViewModel by viewModels {
        GoatubeViewModel.Factory((application as GoatubeApplication).container)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GoatubeTheme {
                GoatubeApp(viewModel = viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.onAppBackgrounded()
        }
    }
}

@Composable
fun GoatubeApp(viewModel: GoatubeViewModel) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val scope = rememberCoroutineScope()

    val youtubeAuthorizationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.let { data ->
                try {
                    val authorization = Identity.getAuthorizationClient(context)
                        .getAuthorizationResultFromIntent(data)
                    viewModel.setYouTubeAccessToken(authorization.accessToken)
                } catch (error: Exception) {
                    viewModel.setGoogleAccountError(
                        error.localizedMessage ?: "YouTube account authorization failed."
                    )
                }
            }
        }
    }
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // Inspect returned sign-in data even when Play Services reports a non-OK
        // result; otherwise OAuth errors can be silently swallowed.
        if (result.data != null && activity != null) {
            scope.launch {
                try {
                    val user = GoogleAccountAuth(activity).completeSignIn(result.data!!)
                    viewModel.setGoogleAccountLoading(false)
                    viewModel.setGoogleAccount(
                        user.displayName,
                        user.email,
                        user.photoUrl?.toString()
                    )
                    val request = AuthorizationRequest.builder()
                        .setRequestedScopes(
                            listOf(
                                Scope("https://www.googleapis.com/auth/youtube.readonly"),
                                Scope("https://www.googleapis.com/auth/youtube.force-ssl")
                            )
                        )
                        .build()
                    Identity.getAuthorizationClient(activity)
                        .authorize(request)
                        .addOnSuccessListener { authorization ->
                            if (authorization.hasResolution()) {
                                authorization.pendingIntent?.let { pending ->
                                    youtubeAuthorizationLauncher.launch(
                                        IntentSenderRequest.Builder(pending.intentSender).build()
                                    )
                                }
                            } else {
                                viewModel.setYouTubeAccessToken(authorization.accessToken)
                            }
                        }
                        .addOnFailureListener { error ->
                            viewModel.setGoogleAccountError(
                                "Google account connected, but YouTube access was not granted: ${error.localizedMessage ?: "authorization unavailable"}"
                            )
                        }
                } catch (error: Exception) {
                    viewModel.setGoogleAccountError(
                        "Google sign-in failed: ${error.localizedMessage ?: error.message ?: "Please try again."}"
                    )
                }
            }
        } else {
            viewModel.setGoogleAccountLoading(false)
            viewModel.setGoogleAccountError(
                if (result.resultCode == Activity.RESULT_CANCELED) {
                    "Google sign-in was cancelled or returned no account data. Please try again."
                } else {
                    "Google sign-in returned no account data (result code: " + result.resultCode + ")."
                }
            )
        }
    }

    val googleAccount by viewModel.googleAccount.collectAsStateWithLifecycle()
    val view = LocalView.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: GoatubeDestination.HOME.route

    val feedState by viewModel.feedState.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val playerDetail by viewModel.playerDetail.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val mediaController by viewModel.mediaController.collectAsStateWithLifecycle()
    val downloads by viewModel.allDownloads.collectAsStateWithLifecycle()
    val totalStorageBytes by viewModel.totalStorageBytes.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val subscriptions by viewModel.subscriptions.collectAsStateWithLifecycle()
    val playlists by viewModel.playlistsWithVideos.collectAsStateWithLifecycle()
    val selectedPlaylistDetail by viewModel.selectedPlaylistDetail.collectAsStateWithLifecycle()
    val watchLaterIds by viewModel.watchLaterVideoIds.collectAsStateWithLifecycle()
    val playlistPickerVideo by viewModel.playlistPickerVideo.collectAsStateWithLifecycle()
    val playlistIdsForPicker by viewModel.playlistIdsForPickerVideo.collectAsStateWithLifecycle()
    val playlistIdsForCurrent by viewModel.playlistIdsForCurrentVideo.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isSubscribed by viewModel.isSubscribedToCurrent.collectAsStateWithLifecycle()
    val currentDownload by viewModel.currentVideoDownload.collectAsStateWithLifecycle()

    val downloadedIds = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED.value }.map { it.videoId }.toSet()
    }
    val activeDownloadCount = remember(downloads) {
        downloads.count { it.status == DownloadStatus.DOWNLOADING.value || it.status == DownloadStatus.QUEUED.value }
    }

    // Handle fullscreen landscape orientation & system bars cleanly
    val isFullscreen = playerDetail.isExpanded && playerDetail.isFullscreen
    LaunchedEffect(isFullscreen) {
        val activity = context as? Activity ?: return@LaunchedEffect
        val window = activity.window
        val insetsController = WindowCompat.getInsetsController(window, view)
        if (isFullscreen) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insetsController.show(WindowInsetsCompat.Type.systemBars())
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            val activity = context as? Activity ?: return@onDispose
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(activity.window, view)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { }
    )
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !playerDetail.isExpanded) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (playbackState.activeVideo != null) {
                            MiniPlayerBar(
                                playbackState = playbackState,
                                onExpand = viewModel::expandPlayer,
                                onTogglePlayPause = viewModel.playbackConnection::togglePlayPause,
                                onDismiss = viewModel::dismissPlayer
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(30.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xE62B303A), Color(0xD9161920))
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.05f))
                                    ),
                                    shape = RoundedCornerShape(30.dp)
                                )
                                .padding(horizontal = 7.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            GoatubeDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable { navigateTo(dest.route) }
                                        .testTag("nav_${dest.route}")
                                        .padding(vertical = 3.dp),
                                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(
                                                if (selected) Color(0x55FF2448) else Color.Transparent
                                            )
                                            .padding(horizontal = 17.dp, vertical = 5.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = stringResource(dest.labelRes),
                                            tint = if (selected) Color.White else Color(0xFFB9BEC9),
                                            modifier = Modifier.size(21.dp)
                                        )
                                        if (dest == GoatubeDestination.DOWNLOADS && activeDownloadCount > 0) {
                                            Badge(
                                                modifier = Modifier.align(androidx.compose.ui.Alignment.TopEnd),
                                                containerColor = CrimsonPrimary
                                            ) { Text("$activeDownloadCount") }
                                        }
                                    }
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        color = if (selected) Color.White else Color(0xFFADB2BE),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !playerDetail.isExpanded) {
                    NavigationRail(
                        containerColor = ObsidianBg,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        GoatubeDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
                                    Icon(icon, contentDescription = stringResource(dest.labelRes))
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = TextPrimary,
                                    selectedTextColor = TextPrimary,
                                    indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (currentRoute != GoatubeDestination.SEARCH.route) {
                        GoatubeTopBar(
                            isBackgroundPlaying = playbackState.isNativeStream && playbackState.isPlaying,
                            onSearchClick = { navigateTo(GoatubeDestination.SEARCH.route) },
                            onActivePlaybackClick = viewModel::expandPlayer,
                            onProfileClick = { navigateTo(GoatubeDestination.LIBRARY.route) }
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = GoatubeDestination.HOME.route,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(GoatubeDestination.HOME.route) {
                                HomeScreen(
                                    feedState = feedState,
                                    selectedCategory = selectedCategory,
                                    downloadedIds = downloadedIds,
                                    watchLaterIds = watchLaterIds,
                                    onSelectCategory = viewModel::selectCategory,
                                    onRetry = viewModel::refreshFeed,
                                    onLoadMore = viewModel::loadMoreFeed,
                                    onVideoClick = { viewModel.openVideo(it) },
                                    onToggleWatchLater = viewModel::toggleWatchLater,
                                    onSaveToPlaylist = viewModel::openPlaylistPicker,
                                    onOpenOffline = { navigateTo(GoatubeDestination.DOWNLOADS.route) }
                                )
                            }

                            composable(GoatubeDestination.SEARCH.route) {
                                SearchScreen(
                                    query = searchQuery,
                                    searchState = searchState,
                                    downloadedIds = downloadedIds,
                                    watchLaterIds = watchLaterIds,
                                    onQueryChange = viewModel::updateSearchQuery,
                                    onSubmitSearch = viewModel::submitSearch,
                                    onVideoClick = { viewModel.openVideo(it) },
                                    onToggleWatchLater = viewModel::toggleWatchLater,
                                    onSaveToPlaylist = viewModel::openPlaylistPicker,
                                    onOpenOffline = { navigateTo(GoatubeDestination.DOWNLOADS.route) }
                                )
                            }

                            composable(GoatubeDestination.DOWNLOADS.route) {
                                DownloadsScreen(
                                    downloads = downloads,
                                    totalStorageBytes = totalStorageBytes,
                                    onPlayDownload = viewModel::openDownloadedVideo,
                                    onDeleteDownload = viewModel::deleteDownload,
                                    onAddDirectStream = viewModel::addDirectStream
                                )
                            }

                            composable(GoatubeDestination.LIBRARY.route) {
                                LibraryScreen(
                                    settings = settings,
                                    playlists = playlists,
                                    selectedPlaylistDetail = selectedPlaylistDetail,
                                    downloadedIds = downloadedIds,
                                    subscriptions = subscriptions,
                                    watchHistory = watchHistory,
                                    onOpenPlaylist = viewModel::openPlaylistDetail,
                                    onClosePlaylist = viewModel::closePlaylistDetail,
                                    onCreatePlaylist = { name, desc -> viewModel.createPlaylist(name, desc) },
                                    onRenamePlaylist = viewModel::renamePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onPlayPlaylist = { pl, item -> viewModel.playPlaylist(pl, item?.videoId) },
                                    onRemoveVideoFromPlaylist = viewModel::removeVideoFromPlaylist,
                                    onToggleBackgroundPlayback = viewModel::setBackgroundPlayback,
                                    onToggleAutoPlayNext = viewModel::setAutoPlayNext,
                                    onSelectPlaybackSpeed = viewModel::setPlaybackSpeed,
                                    onOpenHistoryVideo = viewModel::openHistoryVideo,
                                    onUnsubscribeChannel = viewModel::unsubscribeChannel,
                                    onClearHistory = viewModel::clearHistory,
                                    accountName = googleAccount.displayName,
                                    accountEmail = googleAccount.email,
                                    accountPhotoUrl = googleAccount.photoUrl,
                                    accountLoading = googleAccount.loading,
                                    accountError = googleAccount.error,
                                    onGoogleSignIn = {
                                        if (activity != null) {
                                            viewModel.setGoogleAccountLoading(true)
                                            try {
                                                googleSignInLauncher.launch(
                                                    GoogleAccountAuth(activity).signInIntent()
                                                )
                                            } catch (error: Exception) {
                                                viewModel.setGoogleAccountLoading(false)
                                                viewModel.setGoogleAccountError(
                                                    error.localizedMessage ?: "Unable to open Google account chooser."
                                                )
                                            }
                                        }
                                    },
                                    onGoogleSignOut = {
                                        GoogleAccountAuth(activity ?: context as Activity).signOut()
                                        viewModel.clearGoogleAccount()
                                    }
                                )
                            }
                        }

                        if (useRail && !playerDetail.isExpanded && playbackState.activeVideo != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(androidx.compose.ui.Alignment.BottomCenter)
                            ) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    onExpand = viewModel::expandPlayer,
                                    onTogglePlayPause = viewModel.playbackConnection::togglePlayPause,
                                    onDismiss = viewModel::dismissPlayer
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen / expanded Watch overlay
        AnimatedVisibility(
            visible = playerDetail.isExpanded && playerDetail.selectedVideo != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            WatchScreen(
                detailState = playerDetail,
                playbackState = playbackState,
                mediaController = mediaController,
                downloadEntity = currentDownload,
                isSubscribed = isSubscribed,
                backgroundPlaybackEnabled = settings.backgroundPlaybackEnabled,
                downloadedIds = downloadedIds,
                watchLaterIds = watchLaterIds,
                savedPlaylistIdsForCurrent = playlistIdsForCurrent,
                onCollapse = viewModel::collapsePlayer,
                onToggleFullscreen = viewModel::toggleFullscreen,
                onTogglePlayPause = viewModel.playbackConnection::togglePlayPause,
                onSeekTo = viewModel.playbackConnection::seekTo,
                onSeekBy = viewModel.playbackConnection::seekBy,
                onSkipNext = viewModel::playNextInQueue,
                onSkipPrevious = viewModel::playPreviousInQueue,
                onRetryPlayback = viewModel::retryCurrentVideo,
                onSelectSpeed = viewModel::setPlaybackSpeed,
                onDownloadClick = viewModel::downloadActiveVideo,
                onDeleteDownload = viewModel::deleteDownload,
                onToggleSubscribe = viewModel::toggleSubscribe,
                onToggleBackgroundPlayback = viewModel::setBackgroundPlayback,
                onToggleWatchLater = viewModel::toggleWatchLater,
                onOpenPlaylistPicker = viewModel::openPlaylistPicker,
                onOpenRelatedVideo = { viewModel.openVideo(it) },
                onOpenQueueVideo = { queued ->
                    viewModel.openVideo(
                        video = queued,
                        queueVideos = playerDetail.queueVideos,
                        queueTitle = playerDetail.queueTitle
                    )
                },
                onDismissStatusMessage = viewModel::clearStatusMessage
            )
        }

        // Save to Playlist Bottom Sheet
        val pickerVideo = playlistPickerVideo
        if (pickerVideo != null) {
            SaveToPlaylistBottomSheet(
                video = pickerVideo,
                playlists = playlists,
                savedPlaylistIds = playlistIdsForPicker,
                onTogglePlaylist = { playlistId ->
                    viewModel.toggleVideoInPlaylist(playlistId, pickerVideo)
                },
                onCreatePlaylist = { name, desc ->
                    viewModel.createPlaylist(name, desc, initialVideo = pickerVideo)
                },
                onDismiss = viewModel::dismissPlaylistPicker
            )
        }
    }
}
