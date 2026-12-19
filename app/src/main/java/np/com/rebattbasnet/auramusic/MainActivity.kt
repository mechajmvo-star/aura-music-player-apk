package np.com.rebattbasnet.auramusic

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import np.com.rebattbasnet.auramusic.data.OnlineGenre
import np.com.rebattbasnet.auramusic.model.AuraTab
import np.com.rebattbasnet.auramusic.model.AuraUiState
import np.com.rebattbasnet.auramusic.model.TrackFilter
import np.com.rebattbasnet.auramusic.ui.components.AuraBackground
import np.com.rebattbasnet.auramusic.ui.components.AuraSplashOverlay
import np.com.rebattbasnet.auramusic.ui.components.FloatingCapsuleDock
import np.com.rebattbasnet.auramusic.ui.screens.DeskScreen
import np.com.rebattbasnet.auramusic.ui.screens.EqualizerScreen
import np.com.rebattbasnet.auramusic.ui.screens.OnlineSearchScreen
import np.com.rebattbasnet.auramusic.ui.screens.PlayerScreen
import np.com.rebattbasnet.auramusic.ui.theme.AuraMusicTheme
import np.com.rebattbasnet.auramusic.ui.theme.AuraPurpleSoft
import np.com.rebattbasnet.auramusic.ui.theme.AuraRose
import np.com.rebattbasnet.auramusic.ui.theme.AuraTextSecondary
import np.com.rebattbasnet.auramusic.ui.theme.LimePill
import np.com.rebattbasnet.auramusic.ui.theme.LimePillContent
import np.com.rebattbasnet.auramusic.ui.theme.LocalAuraPalette
import np.com.rebattbasnet.auramusic.ui.theme.ObsidianBase
import np.com.rebattbasnet.auramusic.viewmodel.AuraViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            val viewModel: AuraViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.wakeLockEnabled) {
                if (state.wakeLockEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            AuraMusicTheme(palette = state.currentPalette) {
                AuraAppRoot(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }
}

@Composable
private fun AuraAppRoot(
    state: AuraUiState,
    viewModel: AuraViewModel
) {
    val context = LocalContext.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Playback works either way; permission enables lockscreen/notification controls */ }

    val ensureNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                runCatching {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.scanDeviceAudio()
    }

    LaunchedEffect(Unit) {
        val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (
            ContextCompat.checkSelfPermission(context, audioPermission) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            viewModel.scanDeviceAudio()
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            ensureNotificationPermission()
            viewModel.importFolderUri(uri)
        }
    }

    val filesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            ensureNotificationPermission()
            viewModel.importFileUris(uris)
        }
    }

    // Back button returns from secondary tabs to Desk before exiting
    BackHandler(enabled = state.activeTab != AuraTab.DESK && !state.showSplash) {
        viewModel.selectTab(AuraTab.DESK)
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(state.scrollToFavoritesTick) {
        if (state.scrollToFavoritesTick > 0) {
            scrollState.animateScrollTo(240)
        }
    }

    val handlePlayToggle: () -> Unit = {
        if (!state.isPlaying) ensureNotificationPermission()
        viewModel.togglePlayPause()
    }

    AuraBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 110.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AuraTopHeader(
                        statusLine = state.statusLine,
                        hasFavorites = state.favorites.isNotEmpty(),
                        onSearchClick = viewModel::openOnlineSearchAndFocus,
                        onFavoritesClick = viewModel::openDeskFavorites
                    )

                    CategoryFilterRow(
                        activeFilter = state.activeFilter,
                        onSelectFilter = viewModel::selectFilter
                    )

                    ScannerAndThemeRow(
                        onScanFolder = { runCatching { folderPicker.launch(null) } },
                        onPickFiles = { runCatching { filesPicker.launch(arrayOf("audio/*")) } },
                        onCycleAura = viewModel::cycleAccentTheme
                    )

                    AnimatedContent(
                        targetState = state.activeTab,
                        transitionSpec = {
                            fadeIn(tween(220)) togetherWith fadeOut(tween(140))
                        },
                        label = "tabContent"
                    ) { tab ->
                        when (tab) {
                            AuraTab.DESK -> DeskScreen(
                                state = state,
                                onTogglePlayPause = handlePlayToggle,
                                onNextTrack = viewModel::nextTrack,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDownloadTrack = viewModel::downloadTrack,
                                onPlayTrackAt = { idx ->
                                    ensureNotificationPermission()
                                    viewModel.loadTrack(idx, autoPlay = true, navigateToPlayer = true)
                                },
                                onPlayAllFavorites = {
                                    ensureNotificationPermission()
                                    viewModel.playAllFavorites()
                                },
                                onJumpToOnline = viewModel::jumpToOnlineTrending
                            )
                            AuraTab.PLAYER -> PlayerScreen(
                                state = state,
                                onTogglePlayPause = handlePlayToggle,
                                onPrevious = viewModel::prevTrack,
                                onNext = viewModel::nextTrack,
                                onSeek = viewModel::seekToRatio,
                                onToggleShuffle = viewModel::toggleShuffle,
                                onCycleRepeat = viewModel::cycleRepeatMode,
                                onVolumeChange = viewModel::setVolume,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDownloadTrack = viewModel::downloadTrack,
                                onToggleWakeLock = viewModel::toggleWakeLock
                            )
                            AuraTab.ONLINE -> OnlineSearchScreen(
                                state = state,
                                onQueryChange = viewModel::updateOnlineQuery,
                                onSearch = { viewModel.searchAudius() },
                                onSelectGenre = viewModel::selectOnlineGenre,
                                onLoadTrending = {
                                    viewModel.selectOnlineGenre(OnlineGenre.TRENDING)
                                },
                                onLoadMore = viewModel::loadMoreOnlineTracks,
                                onPlayOnlineTrack = { track ->
                                    ensureNotificationPermission()
                                    viewModel.playOnlineTrack(track)
                                },
                                onDownloadTrack = viewModel::downloadTrack,
                                onPickFilesClick = { runCatching { filesPicker.launch(arrayOf("audio/*")) } }
                            )
                            AuraTab.EQ -> EqualizerScreen(
                                state = state,
                                onSelectPreset = viewModel::selectEqPreset,
                                onBandChange = viewModel::setEqBand,
                                onBassChange = viewModel::setBassDb,
                                onTrebleChange = viewModel::setTrebleDb
                            )
                        }
                    }
                }
            }

            // Floating Capsule Bottom Navigation Dock
            FloatingCapsuleDock(
                activeTab = state.activeTab,
                isPlaying = state.isPlaying,
                onSelectTab = viewModel::selectTab,
                onTogglePlayPause = viewModel::togglePlayPause,
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            // Cinematic Opening Splash Screen
            AuraSplashOverlay(
                visible = state.showSplash,
                onFinished = viewModel::dismissSplash
            )
        }
    }
}

@Composable
private fun AuraTopHeader(
    statusLine: String,
    hasFavorites: Boolean,
    onSearchClick: () -> Unit,
    onFavoritesClick: () -> Unit
) {
    val palette = LocalAuraPalette.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(colors = listOf(palette.accent, LimePill))
                    )
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(ObsidianBase),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = LimePill,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.header_greeting),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.header_version),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = AuraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val searchCd = stringResource(R.string.cd_search)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                    .clickable(onClick = onSearchClick)
                    .semantics { contentDescription = searchCd }
                    .testTag("top_search_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            val favCd = stringResource(R.string.cd_favorites)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                    .clickable(onClick = onFavoritesClick)
                    .semantics { contentDescription = favCd }
                    .testTag("top_fav_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                if (hasFavorites) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 8.dp, end = 8.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AuraRose)
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterRow(
    activeFilter: TrackFilter,
    onSelectFilter: (TrackFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackFilter.entries.forEach { filter ->
            val selected = filter == activeFilter
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(if (selected) LimePill else Color.White.copy(alpha = 0.08f))
                    .then(
                        if (!selected) {
                            Modifier.border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                        } else Modifier
                    )
                    .clickable { onSelectFilter(filter) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("filter_pill_${filter.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = filter.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) LimePillContent else Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun ScannerAndThemeRow(
    onScanFolder: () -> Unit,
    onPickFiles: () -> Unit,
    onCycleAura: () -> Unit
) {
    val palette = LocalAuraPalette.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .clickable(onClick = onScanFolder)
                    .padding(horizontal = 14.dp)
                    .testTag("scan_folder_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = LimePill,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.action_scan_folder),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                    .clickable(onClick = onPickFiles)
                    .padding(horizontal = 12.dp)
                    .testTag("pick_files_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = AuraPurpleSoft,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.action_pick_files),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.90f)
                )
            }
        }

        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                .clickable(onClick = onCycleAura)
                .padding(horizontal = 12.dp)
                .testTag("aura_theme_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
            Text(
                text = stringResource(R.string.action_aura_theme),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.90f)
            )
        }
    }
}
