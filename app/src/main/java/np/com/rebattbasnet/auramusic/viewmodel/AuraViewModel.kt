package np.com.rebattbasnet.auramusic.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import np.com.rebattbasnet.auramusic.audio.AmbientSynthGenerator
import np.com.rebattbasnet.auramusic.data.AudiusRepository
import np.com.rebattbasnet.auramusic.data.AuraPreferences
import np.com.rebattbasnet.auramusic.data.LocalAudioScanner
import np.com.rebattbasnet.auramusic.data.OnlineGenre
import np.com.rebattbasnet.auramusic.model.AuraAccentPalettes
import np.com.rebattbasnet.auramusic.model.AuraTab
import np.com.rebattbasnet.auramusic.model.AuraUiState
import np.com.rebattbasnet.auramusic.model.DefaultAuraTracks
import np.com.rebattbasnet.auramusic.model.EqPreset
import np.com.rebattbasnet.auramusic.model.OnlineSearchState
import np.com.rebattbasnet.auramusic.model.RepeatMode
import np.com.rebattbasnet.auramusic.model.Track
import np.com.rebattbasnet.auramusic.model.TrackFilter
import np.com.rebattbasnet.auramusic.service.AuraPlaybackService
import kotlin.math.abs
import kotlin.math.sin

class AuraViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AuraPreferences(application)
    private val audiusRepo = AudiusRepository(application)
    private val localScanner = LocalAudioScanner(application)
    private val synthGenerator = AmbientSynthGenerator(application)

    private val _uiState = MutableStateFlow(
        AuraUiState(
            themeIndex = prefs.loadThemeIndex().mod(AuraAccentPalettes.size),
            tracks = DefaultAuraTracks,
            favorites = prefs.loadFavorites(),
            volume = prefs.loadVolume(),
            eqPreset = prefs.loadEqPreset(),
            eqBandGains = prefs.loadEqBands(),
            bassDb = prefs.loadBassDb(),
            trebleDb = prefs.loadTrebleDb(),
            durationMs = DefaultAuraTracks.first().durationSec * 1000L
        )
    )
    val uiState: StateFlow<AuraUiState> = _uiState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var visualizerJob: Job? = null
    private var onlineJob: Job? = null
    private var onlineOffset: Int = 0
    private var lastLoadedQueueIds: List<String> = emptyList()
    private var pendingAutoPlayTrackId: String? = null
    private val resolvedSynthUris = mutableMapOf<String, String>()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _uiState.update { it.copy(isBuffering = buffering) }
            if (playbackState == Player.STATE_READY) {
                val dur = mediaController?.duration?.takeIf { it > 0L } ?: 0L
                if (dur > 0L) {
                    updateCurrentTrackDuration(dur)
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val mediaId = mediaItem?.mediaId ?: return
            val idx = _uiState.value.tracks.indexOfFirst { it.id == mediaId }
            if (idx >= 0) {
                val track = _uiState.value.tracks[idx]
                val dur = mediaController?.duration?.takeIf { it > 0L } ?: (track.durationSec * 1000L)
                _uiState.update {
                    it.copy(
                        currentIndex = idx,
                        positionMs = 0L,
                        durationMs = dur.coerceAtLeast(1000L),
                        statusLine = if (it.isPlaying) "Playing • ${track.title}" else it.statusLine
                    )
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val friendly = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "Network error • check internet"
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "File not found • re-scan folder"
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "Permission expired • pick file again"
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> "Unsupported audio format"
                else -> "Could not play track • ${error.errorCodeName}"
            }
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    statusLine = friendly
                )
            }
        }
    }

    init {
        loadSavedTracksAsync()
        connectMediaController()
        startVisualizerLoop()
        // Preload trending catalog silently so Online tab opens full of tracks immediately
        searchAudius(queryOverride = "", genreOverride = OnlineGenre.TRENDING)
    }

    /**
     * Loads persisted local tracks off the main thread so startup is instant
     * and filters out stale/revoked content:// URIs that would crash playback.
     */
    private fun loadSavedTracksAsync() {
        viewModelScope.launch {
            val saved = prefs.loadSavedDeviceTracks()
            val readableSaved = saved.filter { localScanner.isUriReadable(it.uri) }
            if (readableSaved.size != saved.size) {
                prefs.saveDeviceTracks(readableSaved)
            }

            // Pre-generate cached WAVs for built-in ambient synth tracks off main thread
            val enrichedDefaults = DefaultAuraTracks.map { track ->
                val uri = runCatching {
                    synthGenerator.ensureSynthUri(track.id, track.synthBaseFreq).toString()
                }.getOrNull()
                if (uri != null) {
                    resolvedSynthUris[track.id] = uri
                    track.copy(uri = uri)
                } else track
            }

            _uiState.update { state ->
                val onlineTracks = state.tracks.filter { it.isOnline }
                val merged = enrichedDefaults + readableSaved + onlineTracks
                val currentId = state.currentTrack.id
                val nextIdx = merged.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
                state.copy(tracks = merged, currentIndex = nextIdx)
            }

            // If user clicked Play before synth finished generating, resume now
            pendingAutoPlayTrackId?.let { pendingId ->
                val idx = _uiState.value.tracks.indexOfFirst { it.id == pendingId }
                pendingAutoPlayTrackId = null
                if (idx >= 0) {
                    loadTrack(idx, autoPlay = true)
                }
            }
        }
    }

    private fun connectMediaController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, AuraPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    controller.volume = _uiState.value.volume
                    syncRepeatAndShuffleToPlayer(controller)
                    sendEqToService()

                    // Restore active background playback state if app was reopened
                    val activeMediaId = controller.currentMediaItem?.mediaId
                    if (!activeMediaId.isNullOrBlank()) {
                        val idx = _uiState.value.tracks.indexOfFirst { it.id == activeMediaId }
                        val dur = controller.duration.takeIf { it > 0L } ?: _uiState.value.durationMs
                        _uiState.update {
                            it.copy(
                                currentIndex = if (idx >= 0) idx else it.currentIndex,
                                isPlaying = controller.isPlaying,
                                positionMs = controller.currentPosition.coerceAtLeast(0L),
                                durationMs = dur.coerceAtLeast(1000L),
                                statusLine = if (controller.isPlaying && idx >= 0) {
                                    "Playing • ${it.tracks[idx].title}"
                                } else it.statusLine
                            )
                        }
                    }

                    pendingAutoPlayTrackId?.let { pendingId ->
                        val idx = _uiState.value.tracks.indexOfFirst { it.id == pendingId }
                        pendingAutoPlayTrackId = null
                        if (idx >= 0) {
                            loadTrack(idx, autoPlay = true)
                        }
                    }
                }.onFailure {
                    _uiState.update {
                        it.copy(statusLine = "Audio service starting… tap Play again")
                    }
                }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    private fun startVisualizerLoop() {
        visualizerJob?.cancel()
        visualizerJob = viewModelScope.launch {
            var phase = 0f
            while (isActive) {
                val state = _uiState.value
                if (state.showSplash) {
                    delay(180L)
                    continue
                }

                val playing = state.isPlaying
                if (playing) {
                    phase += 0.24f
                    val eqBoost = state.eqBandGains
                    val baseDrive = 0.56f + 0.26f * sin(phase * 0.78f)
                    val bins = List(26) { i ->
                        val bandIdx = ((i / 25f) * 4f).toInt().coerceIn(0, 4)
                        val eqMult = (1f + eqBoost[bandIdx] * 0.045f).coerceIn(0.6f, 1.45f)
                        val wave = abs(sin(phase + i * 0.42f)) * 0.55f +
                            abs(sin(phase * 1.43f - i * 0.27f)) * 0.35f + 0.10f
                        (wave * baseDrive * eqMult).coerceIn(0.08f, 1f)
                    }
                    val bassSum = (bins.take(6).sum() / 6f) * (1f + state.bassDb * 0.03f)
                    val smoothBass = state.bassEnergy + (bassSum.coerceIn(0f, 1f) - state.bassEnergy) * 0.35f

                    val controller = mediaController
                    val cPos = controller?.currentPosition?.coerceAtLeast(0L) ?: state.positionMs
                    val cDur = controller?.duration?.takeIf { it > 0L } ?: state.durationMs

                    _uiState.update {
                        it.copy(
                            spectrumBins = bins,
                            bassEnergy = smoothBass,
                            positionMs = cPos,
                            durationMs = cDur.coerceAtLeast(1000L)
                        )
                    }
                    delay(65L)
                } else {
                    if (state.bassEnergy > 0.01f) {
                        _uiState.update {
                            it.copy(
                                spectrumBins = List(26) { 0.08f },
                                bassEnergy = 0f
                            )
                        }
                    }
                    delay(350L)
                }
            }
        }
    }

    fun dismissSplash() {
        _uiState.update { it.copy(showSplash = false) }
    }

    fun selectTab(tab: AuraTab) {
        _uiState.update { it.copy(activeTab = tab) }
        if (tab == AuraTab.ONLINE && _uiState.value.onlineState is OnlineSearchState.Idle) {
            searchAudius(queryOverride = "", genreOverride = _uiState.value.selectedOnlineGenre)
        }
    }

    fun openOnlineSearchAndFocus() {
        _uiState.update {
            it.copy(
                activeTab = AuraTab.ONLINE,
                requestSearchFocusTick = it.requestSearchFocusTick + 1
            )
        }
        if (_uiState.value.onlineState is OnlineSearchState.Idle) {
            searchAudius(queryOverride = "", genreOverride = OnlineGenre.TRENDING)
        }
    }

    fun jumpToOnlineTrending() {
        _uiState.update { it.copy(activeTab = AuraTab.ONLINE) }
        if (_uiState.value.onlineState !is OnlineSearchState.Success) {
            searchAudius(queryOverride = "", genreOverride = OnlineGenre.TRENDING)
        }
    }

    fun openDeskFavorites() {
        _uiState.update {
            it.copy(
                activeTab = AuraTab.DESK,
                scrollToFavoritesTick = it.scrollToFavoritesTick + 1
            )
        }
    }

    fun selectFilter(filter: TrackFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun cycleAccentTheme() {
        val next = (_uiState.value.themeIndex + 1) % AuraAccentPalettes.size
        prefs.saveThemeIndex(next)
        _uiState.update { it.copy(themeIndex = next) }
    }

    fun toggleFavorite(trackId: String) {
        val current = _uiState.value.favorites
        val updated = if (trackId in current) current - trackId else current + trackId
        prefs.saveFavorites(updated)
        _uiState.update { it.copy(favorites = updated) }
    }

    fun playAllFavorites() {
        val state = _uiState.value
        val firstFavIdx = state.tracks.indexOfFirst { it.id in state.favorites }
        if (firstFavIdx >= 0) {
            loadTrack(firstFavIdx, autoPlay = true, navigateToPlayer = true)
        }
    }

    fun loadTrack(index: Int, autoPlay: Boolean, navigateToPlayer: Boolean = false) {
        val list = _uiState.value.tracks
        if (list.isEmpty()) return
        val safeIdx = ((index % list.size) + list.size) % list.size
        val track = list[safeIdx]

        _uiState.update {
            it.copy(
                currentIndex = safeIdx,
                positionMs = 0L,
                durationMs = (track.durationSec.coerceAtLeast(1L)) * 1000L,
                activeTab = if (navigateToPlayer) AuraTab.PLAYER else it.activeTab,
                statusLine = if (autoPlay) "Loading • ${track.title}…" else it.statusLine
            )
        }

        // If synth track WAV hasn't finished generating yet, build it cleanly first
        if (track.isSynth && track.uri.isNullOrBlank()) {
            val cached = resolvedSynthUris[track.id]
            if (cached == null) {
                viewModelScope.launch {
                    val uri = runCatching {
                        synthGenerator.ensureSynthUri(track.id, track.synthBaseFreq).toString()
                    }.getOrNull()
                    if (uri != null) {
                        resolvedSynthUris[track.id] = uri
                        _uiState.update { state ->
                            val updated = state.tracks.map { t ->
                                if (t.id == track.id) t.copy(uri = uri) else t
                            }
                            state.copy(tracks = updated)
                        }
                        val refreshedIdx = _uiState.value.tracks.indexOfFirst { it.id == track.id }
                        if (refreshedIdx >= 0) {
                            dispatchToMedia3Queue(refreshedIdx, autoPlay)
                        }
                    } else {
                        _uiState.update { it.copy(statusLine = "Could not prepare synth track") }
                    }
                }
                return
            }
        }

        dispatchToMedia3Queue(safeIdx, autoPlay)
    }

    private fun dispatchToMedia3Queue(startIndex: Int, autoPlay: Boolean) {
        val controller = mediaController
        val list = _uiState.value.tracks
        val targetTrack = list.getOrNull(startIndex) ?: return

        if (controller == null) {
            if (autoPlay) pendingAutoPlayTrackId = targetTrack.id
            _uiState.update { it.copy(statusLine = "Starting audio engine…") }
            return
        }

        runCatching {
            val playableList = list.mapIndexedNotNull { idx, t ->
                val uri = t.uri ?: resolvedSynthUris[t.id] ?: return@mapIndexedNotNull null
                idx to buildMediaItem(t, uri)
            }
            if (playableList.isEmpty()) {
                _uiState.update { it.copy(statusLine = "No playable audio available") }
                return
            }

            val queuePos = playableList.indexOfFirst { it.first == startIndex }.coerceAtLeast(0)
            val ids = playableList.map { it.second.mediaId }

            if (ids != lastLoadedQueueIds || controller.mediaItemCount != ids.size) {
                lastLoadedQueueIds = ids
                controller.setMediaItems(playableList.map { it.second }, queuePos, 0L)
            } else {
                controller.seekToDefaultPosition(queuePos)
            }

            controller.volume = _uiState.value.volume
            syncRepeatAndShuffleToPlayer(controller)
            controller.prepare()
            if (autoPlay) {
                controller.play()
                _uiState.update {
                    it.copy(
                        isPlaying = true,
                        statusLine = "Playing • ${targetTrack.title}"
                    )
                }
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    statusLine = "Playback error: ${err.localizedMessage ?: "try another track"}"
                )
            }
        }
    }

    private fun buildMediaItem(track: Track, uriStr: String): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album.ifBlank { track.sourceBadge })
        track.coverUrl?.takeIf { it.isNotBlank() }?.let { cover ->
            runCatching { metadataBuilder.setArtworkUri(Uri.parse(cover)) }
        }
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(uriStr))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    fun playOnlineTrack(track: Track) {
        val currentTracks = _uiState.value.tracks
        val existingIdx = currentTracks.indexOfFirst { it.id == track.id }
        if (existingIdx >= 0) {
            loadTrack(existingIdx, autoPlay = true, navigateToPlayer = true)
        } else {
            // Also append visible online tracks to queue so Next/Prev skips smoothly across results
            val extraOnline = (_uiState.value.onlineState as? OnlineSearchState.Success)
                ?.tracks
                ?.filter { cand -> cand.id != track.id && currentTracks.none { it.id == cand.id } }
                ?.take(25)
                .orEmpty()
            val updated = listOf(track) + extraOnline + currentTracks
            _uiState.update { it.copy(tracks = updated) }
            loadTrack(0, autoPlay = true, navigateToPlayer = true)
        }
    }

    fun playCurrent() {
        val track = _uiState.value.currentTrack
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            loadTrack(_uiState.value.currentIndex, autoPlay = true)
            return
        }
        runCatching {
            if (controller.currentMediaItem?.mediaId != track.id) {
                dispatchToMedia3Queue(_uiState.value.currentIndex, autoPlay = true)
            } else {
                if (controller.playbackState == Player.STATE_IDLE || controller.playbackState == Player.STATE_ENDED) {
                    controller.prepare()
                    if (controller.playbackState == Player.STATE_ENDED) {
                        controller.seekToDefaultPosition()
                    }
                }
                controller.play()
                _uiState.update {
                    it.copy(
                        isPlaying = true,
                        statusLine = "Playing • ${track.title}"
                    )
                }
            }
        }.onFailure {
            _uiState.update {
                it.copy(isPlaying = false, statusLine = "Could not start playback")
            }
        }
    }

    fun pauseCurrent() {
        runCatching { mediaController?.pause() }
        _uiState.update {
            it.copy(
                isPlaying = false,
                statusLine = "Paused"
            )
        }
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) pauseCurrent() else playCurrent()
    }

    fun nextTrack() {
        val controller = mediaController
        if (controller != null && controller.hasNextMediaItem()) {
            runCatching {
                controller.seekToNextMediaItem()
                if (!_uiState.value.isPlaying) controller.pause()
            }.onFailure {
                loadTrack(_uiState.value.currentIndex + 1, autoPlay = _uiState.value.isPlaying)
            }
        } else {
            loadTrack(_uiState.value.currentIndex + 1, autoPlay = _uiState.value.isPlaying)
        }
    }

    fun prevTrack() {
        val state = _uiState.value
        val controller = mediaController
        if (state.positionMs > 4_000L) {
            seekToRatio(0f)
        } else if (controller != null && controller.hasPreviousMediaItem()) {
            runCatching {
                controller.seekToPreviousMediaItem()
            }.onFailure {
                loadTrack(state.currentIndex - 1, autoPlay = state.isPlaying)
            }
        } else {
            loadTrack(state.currentIndex - 1, autoPlay = state.isPlaying)
        }
    }

    fun seekToRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0f, 1f)
        val state = _uiState.value
        val targetMs = (state.durationMs.coerceAtLeast(1L) * clamped).toLong()
        _uiState.update { it.copy(positionMs = targetMs) }
        runCatching {
            val controller = mediaController ?: return
            if (controller.playbackState != Player.STATE_IDLE && controller.mediaItemCount > 0) {
                controller.seekTo(targetMs)
            }
        }
    }

    fun toggleShuffle() {
        val next = !_uiState.value.isShuffle
        _uiState.update { it.copy(isShuffle = next) }
        mediaController?.let { syncRepeatAndShuffleToPlayer(it) }
    }

    fun cycleRepeatMode() {
        val nextMode = _uiState.value.repeatMode.next()
        val msg = when (nextMode) {
            RepeatMode.ONE -> "Repeat One"
            RepeatMode.ALL -> "Repeat All"
            RepeatMode.OFF -> "Online API • Offline Download Ready"
        }
        _uiState.update { it.copy(repeatMode = nextMode, statusLine = msg) }
        mediaController?.let { syncRepeatAndShuffleToPlayer(it) }
    }

    private fun syncRepeatAndShuffleToPlayer(controller: MediaController) {
        val state = _uiState.value
        runCatching {
            controller.shuffleModeEnabled = state.isShuffle
            controller.repeatMode = when (state.repeatMode) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }
        }
    }

    fun setVolume(value: Float) {
        val v = value.coerceIn(0f, 1f)
        prefs.saveVolume(v)
        runCatching { mediaController?.volume = v }
        _uiState.update { it.copy(volume = v) }
    }

    fun toggleWakeLock() {
        val next = !_uiState.value.wakeLockEnabled
        _uiState.update {
            it.copy(
                wakeLockEnabled = next,
                statusLine = if (next) "Screen Awake Active" else "Wake Lock Released"
            )
        }
    }

    fun updateOnlineQuery(query: String) {
        _uiState.update { it.copy(onlineQuery = query) }
    }

    fun selectOnlineGenre(genre: OnlineGenre) {
        _uiState.update {
            it.copy(
                selectedOnlineGenre = genre,
                onlineQuery = ""
            )
        }
        searchAudius(queryOverride = "", genreOverride = genre)
    }

    fun searchAudius(
        queryOverride: String? = null,
        genreOverride: OnlineGenre? = null
    ) {
        val query = (queryOverride ?: _uiState.value.onlineQuery).trim()
        val genre = genreOverride ?: _uiState.value.selectedOnlineGenre
        val isTrending = query.isEmpty()
        onlineOffset = 0

        _uiState.update {
            it.copy(
                onlineQuery = if (queryOverride != null) queryOverride else it.onlineQuery,
                selectedOnlineGenre = genre,
                onlineStatus = if (isTrending) "Loading ${genre.label} tracks…" else "Searching \"$query\"…",
                onlineState = OnlineSearchState.Loading
            )
        }

        onlineJob?.cancel()
        onlineJob = viewModelScope.launch {
            val result = audiusRepo.fetchTracks(
                query = query,
                genre = genre,
                offset = 0,
                limit = AudiusRepository.PAGE_SIZE
            )
            result.onSuccess { page ->
                val unique = page.tracks.distinctBy { it.id }
                onlineOffset = page.nextOffset
                _uiState.update {
                    it.copy(
                        onlineStatus = "${unique.size} online tracks ready" + if (page.hasMore) " • more available" else "",
                        onlineState = OnlineSearchState.Success(
                            tracks = unique,
                            isTrending = isTrending,
                            hasMore = page.hasMore,
                            isLoadingMore = false
                        )
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        onlineStatus = "Connection error — check internet",
                        onlineState = OnlineSearchState.Error("Could not reach Audius API. Tap Trending or Retry.")
                    )
                }
            }
        }
    }

    fun loadMoreOnlineTracks() {
        val currentState = _uiState.value.onlineState as? OnlineSearchState.Success ?: return
        if (currentState.isLoadingMore || !currentState.hasMore) return

        val query = _uiState.value.onlineQuery.trim()
        val genre = _uiState.value.selectedOnlineGenre

        _uiState.update {
            it.copy(
                onlineState = currentState.copy(isLoadingMore = true),
                onlineStatus = "Loading more tracks…"
            )
        }

        viewModelScope.launch {
            val result = audiusRepo.fetchTracks(
                query = query,
                genre = genre,
                offset = onlineOffset,
                limit = AudiusRepository.PAGE_SIZE
            )
            result.onSuccess { page ->
                onlineOffset = page.nextOffset
                val merged = (currentState.tracks + page.tracks).distinctBy { it.id }
                _uiState.update {
                    it.copy(
                        onlineStatus = "${merged.size} online tracks loaded",
                        onlineState = OnlineSearchState.Success(
                            tracks = merged,
                            isTrending = currentState.isTrending,
                            hasMore = page.hasMore,
                            isLoadingMore = false
                        )
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        onlineStatus = "Could not load more tracks",
                        onlineState = currentState.copy(isLoadingMore = false)
                    )
                }
            }
        }
    }

    fun downloadTrack(track: Track) {
        if (!track.isOnline) return
        _uiState.update { it.copy(statusLine = "Downloading • ${track.title}…") }
        audiusRepo.enqueueDownload(track)
            .onSuccess { fileName ->
                _uiState.update { it.copy(statusLine = "Saving • $fileName to Downloads") }
            }
            .onFailure {
                _uiState.update { it.copy(statusLine = "Download failed for ${track.title}") }
            }
    }

    fun importFolderUri(treeUri: Uri) {
        _uiState.update { it.copy(statusLine = "Scanning selected folder…") }
        viewModelScope.launch {
            val scanned = localScanner.scanTreeUri(treeUri)
            mergeImportedDeviceTracks(scanned)
        }
    }

    fun importFileUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { it.copy(statusLine = "Loading ${uris.size} audio file(s)…") }
        viewModelScope.launch {
            val scanned = localScanner.scanFileUris(uris)
            mergeImportedDeviceTracks(scanned)
        }
    }

    private fun mergeImportedDeviceTracks(added: List<Track>) {
        if (added.isEmpty()) {
            _uiState.update { it.copy(statusLine = "No readable audio files found") }
            return
        }
        val current = _uiState.value.tracks
        val nonDevice = current.filterNot { it.isDevice }
        val existingDevice = current.filter { it.isDevice }
        val existingIds = existingDevice.map { it.id }.toSet()
        val uniqueNew = added.filterNot { it.id in existingIds }
        val mergedDevice = uniqueNew + existingDevice
        prefs.saveDeviceTracks(mergedDevice)

        val finalList = mergedDevice + nonDevice
        _uiState.update {
            it.copy(
                tracks = finalList,
                statusLine = "${added.size} device song(s) ready"
            )
        }
        loadTrack(0, autoPlay = true, navigateToPlayer = true)
    }

    fun setEqBand(bandIndex: Int, gainDb: Float) {
        if (bandIndex !in 0..4) return
        val clamped = gainDb.coerceIn(-10f, 10f)
        val updated = _uiState.value.eqBandGains.toMutableList().apply { set(bandIndex, clamped) }
        prefs.saveEqBands(updated)
        _uiState.update { it.copy(eqBandGains = updated) }
        sendEqToService()
    }

    fun selectEqPreset(preset: EqPreset) {
        prefs.saveEqPreset(preset)
        prefs.saveEqBands(preset.gains)
        _uiState.update {
            it.copy(
                eqPreset = preset,
                eqBandGains = preset.gains
            )
        }
        sendEqToService()
    }

    fun setBassDb(db: Float) {
        val clamped = db.coerceIn(0f, 12f)
        prefs.saveBassDb(clamped)
        _uiState.update { it.copy(bassDb = clamped) }
        sendEqToService()
    }

    fun setTrebleDb(db: Float) {
        val clamped = db.coerceIn(-6f, 10f)
        prefs.saveTrebleDb(clamped)
        _uiState.update { it.copy(trebleDb = clamped) }
        sendEqToService()
    }

    private fun sendEqToService() {
        val controller = mediaController ?: return
        val state = _uiState.value
        val args = Bundle().apply {
            putFloatArray(AuraPlaybackService.EXTRA_BANDS, state.eqBandGains.toFloatArray())
            putFloat(AuraPlaybackService.EXTRA_BASS_DB, state.bassDb)
            putFloat(AuraPlaybackService.EXTRA_TREBLE_DB, state.trebleDb)
        }
        runCatching {
            controller.sendCustomCommand(
                SessionCommand(AuraPlaybackService.ACTION_APPLY_EQ, Bundle.EMPTY),
                args
            )
        }
    }

    private fun updateCurrentTrackDuration(durationMs: Long) {
        val sec = durationMs / 1000L
        _uiState.update { state ->
            val updatedTracks = state.tracks.mapIndexed { idx, track ->
                if (idx == state.currentIndex && track.durationSec != sec) track.copy(durationSec = sec) else track
            }
            state.copy(tracks = updatedTracks, durationMs = durationMs)
        }
    }

    override fun onCleared() {
        visualizerJob?.cancel()
        onlineJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
