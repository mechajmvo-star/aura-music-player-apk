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
import np.com.rebattbasnet.auramusic.audio.AmbientSynthEngine
import np.com.rebattbasnet.auramusic.data.AudiusRepository
import np.com.rebattbasnet.auramusic.data.AuraPreferences
import np.com.rebattbasnet.auramusic.data.LocalAudioScanner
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

class AuraViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AuraPreferences(application)
    private val audiusRepo = AudiusRepository(application)
    private val localScanner = LocalAudioScanner(application)

    private val savedDeviceTracks = prefs.loadSavedDeviceTracks()
    private val initialTracks = if (savedDeviceTracks.isNotEmpty()) {
        DefaultAuraTracks + savedDeviceTracks
    } else {
        DefaultAuraTracks
    }

    private val _uiState = MutableStateFlow(
        AuraUiState(
            themeIndex = prefs.loadThemeIndex().mod(AuraAccentPalettes.size),
            tracks = initialTracks,
            favorites = prefs.loadFavorites(),
            volume = prefs.loadVolume(),
            eqPreset = prefs.loadEqPreset(),
            eqBandGains = prefs.loadEqBands(),
            bassDb = prefs.loadBassDb(),
            trebleDb = prefs.loadTrebleDb(),
            durationMs = initialTracks.first().durationSec * 1000L
        )
    )
    val uiState: StateFlow<AuraUiState> = _uiState.asStateFlow()

    private val synthEngine = AmbientSynthEngine(
        scope = viewModelScope,
        onProgress = { posMs, durMs ->
            if (_uiState.value.currentTrack.isSynth) {
                _uiState.update { it.copy(positionMs = posMs, durationMs = durMs) }
            }
        },
        onEnded = {
            viewModelScope.launch { handleTrackEnded() }
        }
    )

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var visualizerJob: Job? = null
    private var lastPollTick = 0L

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!_uiState.value.currentTrack.isSynth) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (_uiState.value.currentTrack.isSynth) return
            when (playbackState) {
                Player.STATE_READY -> {
                    val dur = mediaController?.duration?.takeIf { it > 0L } ?: 0L
                    if (dur > 0L) {
                        updateCurrentTrackDuration(dur)
                    }
                }
                Player.STATE_ENDED -> {
                    handleTrackEnded()
                }
                else -> Unit
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!_uiState.value.currentTrack.isSynth) {
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        statusLine = "Playback error • ${error.errorCodeName}"
                    )
                }
            }
        }
    }

    init {
        val state = _uiState.value
        synthEngine.setVolume(state.volume)
        synthEngine.setEq(state.eqBandGains, state.bassDb, state.trebleDb)
        synthEngine.prepare(state.currentTrack.synthBaseFreq, state.currentTrack.durationSec, resetPosition = true)

        connectMediaController()
        startVisualizerLoop()
    }

    private fun connectMediaController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, AuraPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    mediaController = future.get().also { controller ->
                        controller.addListener(playerListener)
                        controller.volume = _uiState.value.volume
                        sendEqToService()
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(statusLine = "Audio service unavailable: ${err.localizedMessage ?: "error"}")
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
                val playing = state.isPlaying
                phase += if (playing) 0.22f else 0.04f

                val eqBoost = state.eqBandGains
                val synthEnergy = if (state.currentTrack.isSynth && playing) synthEngine.currentEnergy() else 0f
                val baseDrive = when {
                    !playing -> 0.05f
                    state.currentTrack.isSynth -> (0.30f + synthEnergy * 0.70f)
                    else -> 0.56f + 0.24f * sin(phase * 0.8f)
                }

                val bins = List(26) { i ->
                    if (!playing) {
                        0.08f
                    } else {
                        val bandIdx = ((i / 25f) * 4f).toInt().coerceIn(0, 4)
                        val eqMult = (1f + eqBoost[bandIdx] * 0.045f).coerceIn(0.6f, 1.45f)
                        val wave = abs(sin(phase + i * 0.42f)) * 0.55f +
                            abs(sin(phase * 1.43f - i * 0.27f)) * 0.35f + 0.1f
                        (wave * baseDrive * eqMult).coerceIn(0.08f, 1f)
                    }
                }

                val bassSum = (bins.take(6).sum() / 6f) * (1f + state.bassDb * 0.03f)
                val targetBass = if (playing) bassSum.coerceIn(0f, 1f) else 0f
                val smoothBass = state.bassEnergy + (targetBass - state.bassEnergy) * 0.35f

                // Poll Media3 position periodically when playing a stream or device file
                val now = System.currentTimeMillis()
                var posMs = state.positionMs
                var durMs = state.durationMs
                if (!state.currentTrack.isSynth && now - lastPollTick >= 250L) {
                    lastPollTick = now
                    mediaController?.let { controller ->
                        val cPos = controller.currentPosition.coerceAtLeast(0L)
                        val cDur = controller.duration.takeIf { it > 0L } ?: durMs
                        posMs = cPos
                        if (cDur > 0L) durMs = cDur
                    }
                }

                _uiState.update {
                    it.copy(
                        spectrumBins = bins,
                        bassEnergy = smoothBass,
                        positionMs = posMs,
                        durationMs = durMs
                    )
                }

                delay(48L)
            }
        }
    }

    fun dismissSplash() {
        _uiState.update { it.copy(showSplash = false) }
    }

    fun selectTab(tab: AuraTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun openOnlineSearchAndFocus() {
        _uiState.update {
            it.copy(
                activeTab = AuraTab.ONLINE,
                requestSearchFocusTick = it.requestSearchFocusTick + 1
            )
        }
    }

    fun jumpToOnlineTrending() {
        _uiState.update { it.copy(activeTab = AuraTab.ONLINE) }
        if (_uiState.value.onlineState is OnlineSearchState.Idle) {
            searchAudius("")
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
            loadTrack(firstFavIdx, autoPlay = true)
            _uiState.update { it.copy(activeTab = AuraTab.PLAYER) }
        }
    }

    fun loadTrack(index: Int, autoPlay: Boolean, navigateToPlayer: Boolean = false) {
        val list = _uiState.value.tracks
        if (list.isEmpty()) return
        val safeIdx = ((index % list.size) + list.size) % list.size
        val track = list[safeIdx]

        synthEngine.pause()
        mediaController?.stop()

        _uiState.update {
            it.copy(
                currentIndex = safeIdx,
                positionMs = 0L,
                durationMs = (track.durationSec.coerceAtLeast(1L)) * 1000L,
                activeTab = if (navigateToPlayer) AuraTab.PLAYER else it.activeTab
            )
        }

        if (track.isSynth) {
            synthEngine.prepare(track.synthBaseFreq, track.durationSec, resetPosition = true)
        } else {
            prepareMedia3Track(track)
        }

        if (autoPlay) {
            playCurrent()
        } else {
            _uiState.update { it.copy(isPlaying = false) }
        }
    }

    fun playOnlineTrack(track: Track) {
        val currentTracks = _uiState.value.tracks
        val existingIdx = currentTracks.indexOfFirst { it.id == track.id }
        if (existingIdx >= 0) {
            loadTrack(existingIdx, autoPlay = true, navigateToPlayer = true)
        } else {
            val updated = listOf(track) + currentTracks
            _uiState.update { it.copy(tracks = updated) }
            loadTrack(0, autoPlay = true, navigateToPlayer = true)
        }
    }

    private fun prepareMedia3Track(track: Track) {
        val uriStr = track.uri ?: return
        val controller = mediaController ?: return
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album.ifBlank { track.sourceBadge })
        track.coverUrl?.let { cover ->
            runCatching { metadataBuilder.setArtworkUri(Uri.parse(cover)) }
        }
        val item = MediaItem.Builder()
            .setUri(Uri.parse(uriStr))
            .setMediaMetadata(metadataBuilder.build())
            .build()
        controller.setMediaItem(item)
        controller.prepare()
        controller.volume = _uiState.value.volume
    }

    fun playCurrent() {
        val track = _uiState.value.currentTrack
        _uiState.update {
            it.copy(
                isPlaying = true,
                statusLine = "Playing • ${track.title}"
            )
        }

        if (track.isSynth) {
            mediaController?.pause()
            synthEngine.start()
        } else {
            synthEngine.pause()
            val controller = mediaController
            if (controller == null) {
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        statusLine = "Audio engine connecting… try again"
                    )
                }
                return
            }
            if (controller.mediaItemCount == 0 || controller.currentMediaItem?.localConfiguration?.uri?.toString() != track.uri) {
                prepareMedia3Track(track)
            }
            controller.play()
        }
    }

    fun pauseCurrent() {
        synthEngine.pause()
        mediaController?.pause()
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
        val state = _uiState.value
        if (state.tracks.isEmpty()) return
        val nextIdx = if (state.isShuffle && state.tracks.size > 1) {
            var candidate = Random.nextInt(state.tracks.size)
            if (candidate == state.currentIndex) candidate = (state.currentIndex + 1) % state.tracks.size
            candidate
        } else {
            state.currentIndex + 1
        }
        loadTrack(nextIdx, autoPlay = state.isPlaying)
    }

    fun prevTrack() {
        val state = _uiState.value
        if (state.positionMs > 4_000L) {
            seekToRatio(0f)
        } else {
            loadTrack(state.currentIndex - 1, autoPlay = state.isPlaying)
        }
    }

    private fun handleTrackEnded() {
        val state = _uiState.value
        when (state.repeatMode) {
            RepeatMode.ONE -> {
                seekToRatio(0f)
                playCurrent()
            }
            RepeatMode.ALL -> {
                loadTrack(state.currentIndex + 1, autoPlay = true)
            }
            RepeatMode.OFF -> {
                if (state.currentIndex < state.tracks.lastIndex) {
                    loadTrack(state.currentIndex + 1, autoPlay = true)
                } else {
                    pauseCurrent()
                    seekToRatio(0f)
                }
            }
        }
    }

    fun seekToRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0f, 1f)
        val state = _uiState.value
        val targetMs = (state.durationMs.coerceAtLeast(1L) * clamped).toLong()
        _uiState.update { it.copy(positionMs = targetMs) }

        if (state.currentTrack.isSynth) {
            synthEngine.seekToMs(targetMs)
        } else {
            mediaController?.seekTo(targetMs)
        }
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun cycleRepeatMode() {
        val nextMode = _uiState.value.repeatMode.next()
        val msg = when (nextMode) {
            RepeatMode.ONE -> "Repeat One"
            RepeatMode.ALL -> "Repeat All"
            RepeatMode.OFF -> "Online API • Offline Download Ready"
        }
        _uiState.update { it.copy(repeatMode = nextMode, statusLine = msg) }
    }

    fun setVolume(value: Float) {
        val v = value.coerceIn(0f, 1f)
        prefs.saveVolume(v)
        synthEngine.setVolume(v)
        mediaController?.volume = v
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

    fun searchAudius(queryOverride: String? = null) {
        val query = (queryOverride ?: _uiState.value.onlineQuery).trim()
        val isTrending = query.isEmpty()
        _uiState.update {
            it.copy(
                onlineQuery = if (queryOverride != null) queryOverride else it.onlineQuery,
                onlineStatus = if (isTrending) "Loading trending tracks…" else "Searching \"$query\"…",
                onlineState = OnlineSearchState.Loading
            )
        }

        viewModelScope.launch {
            val result = audiusRepo.searchTracks(query)
            result.onSuccess { tracks ->
                _uiState.update {
                    it.copy(
                        onlineStatus = "${tracks.size} online tracks ready",
                        onlineState = OnlineSearchState.Success(tracks, isTrending = isTrending)
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        onlineStatus = "Connection error — check internet",
                        onlineState = OnlineSearchState.Error("Could not reach Audius API. Try again later.")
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
            _uiState.update { it.copy(statusLine = "No audio files found in selection") }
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
        syncEqToEngines()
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
        syncEqToEngines()
    }

    fun setBassDb(db: Float) {
        val clamped = db.coerceIn(0f, 12f)
        prefs.saveBassDb(clamped)
        _uiState.update { it.copy(bassDb = clamped) }
        syncEqToEngines()
    }

    fun setTrebleDb(db: Float) {
        val clamped = db.coerceIn(-6f, 10f)
        prefs.saveTrebleDb(clamped)
        _uiState.update { it.copy(trebleDb = clamped) }
        syncEqToEngines()
    }

    private fun syncEqToEngines() {
        val state = _uiState.value
        synthEngine.setEq(state.eqBandGains, state.bassDb, state.trebleDb)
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
        controller.sendCustomCommand(
            SessionCommand(AuraPlaybackService.ACTION_APPLY_EQ, Bundle.EMPTY),
            args
        )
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
        synthEngine.release()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
