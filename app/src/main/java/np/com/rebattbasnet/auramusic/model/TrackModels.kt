package np.com.rebattbasnet.auramusic.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import np.com.rebattbasnet.auramusic.R
import np.com.rebattbasnet.auramusic.data.OnlineGenre

enum class TrackSource {
    SYNTH,
    ONLINE,
    DEVICE
}

enum class AuraTab {
    DESK,
    PLAYER,
    ONLINE,
    EQ
}

enum class TrackFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    FAVORITES("Favorites"),
    DEVICE("Device")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE;

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

enum class EqPreset(val id: String, val label: String, val gains: List<Float>) {
    FLAT("flat", "Flat", listOf(0f, 0f, 0f, 0f, 0f)),
    BASS("bass", "Bass Boost", listOf(7f, 5f, 1f, -1f, 0f)),
    POP("pop", "Pop", listOf(-1f, 3f, 5f, 4f, 2f)),
    ROCK("rock", "Rock", listOf(5f, 3f, -1f, 3f, 4f)),
    SPATIAL("spatial", "Spatial Club", listOf(4f, 2f, 3f, 5f, 6f));

    companion object {
        val EQ_LABELS = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14kHz")

        fun fromId(id: String): EqPreset = entries.firstOrNull { it.id == id } ?: FLAT
    }
}

data class AuraAccentPalette(
    val name: String,
    val accent: Color,
    val glowPrimary: Color,
    val glowSecondary: Color
)

val AuraAccentPalettes = listOf(
    AuraAccentPalette(
        name = "Violet",
        accent = Color(0xFFA855F7),
        glowPrimary = Color(0x5CA855F7),
        glowSecondary = Color(0x29BEF264)
    ),
    AuraAccentPalette(
        name = "Cyan",
        accent = Color(0xFF06B6D4),
        glowPrimary = Color(0x5906B6D4),
        glowSecondary = Color(0x38A855F7)
    ),
    AuraAccentPalette(
        name = "Rose",
        accent = Color(0xFFF43F5E),
        glowPrimary = Color(0x59F43F5E),
        glowSecondary = Color(0x29FACC15)
    ),
    AuraAccentPalette(
        name = "Emerald",
        accent = Color(0xFF10B981),
        glowPrimary = Color(0x5710B981),
        glowSecondary = Color(0x3338BDF8)
    )
)

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSec: Long = 0L,
    val source: TrackSource,
    val uri: String? = null,
    val coverUrl: String? = null,
    @DrawableRes val localCoverRes: Int? = null,
    val synthBaseFreq: Float = 110f
) {
    val isOnline: Boolean get() = source == TrackSource.ONLINE
    val isSynth: Boolean get() = source == TrackSource.SYNTH
    val isDevice: Boolean get() = source == TrackSource.DEVICE

    val sourceBadge: String
        get() = when (source) {
            TrackSource.SYNTH -> "Ambient Synth"
            TrackSource.ONLINE -> "Online • Audius"
            TrackSource.DEVICE -> "Device Audio"
        }

    val spotlightSubtitle: String
        get() = when (source) {
            TrackSource.SYNTH -> "$artist • Ambient"
            TrackSource.ONLINE -> "$artist • Online Stream"
            TrackSource.DEVICE -> "$artist • Device Audio"
        }
}

val DefaultAuraTracks = listOf(
    Track(
        id = "aura-1",
        title = "Midnight Drift",
        artist = "Aura Spatial Engine",
        durationSec = 48L,
        source = TrackSource.SYNTH,
        localCoverRes = R.drawable.img_cover_midnight_drift,
        synthBaseFreq = 110f
    ),
    Track(
        id = "aura-2",
        title = "Kathmandu Mist",
        artist = "Himalayan Synth Lab",
        durationSec = 48L,
        source = TrackSource.SYNTH,
        localCoverRes = R.drawable.img_cover_kathmandu_mist,
        synthBaseFreq = 130.81f
    ),
    Track(
        id = "aura-3",
        title = "Neon Starlight",
        artist = "Glass Pulse",
        durationSec = 48L,
        source = TrackSource.SYNTH,
        localCoverRes = R.drawable.img_cover_neon_starlight,
        synthBaseFreq = 146.83f
    )
)

sealed interface OnlineSearchState {
    data object Idle : OnlineSearchState
    data object Loading : OnlineSearchState
    data class Success(
        val tracks: List<Track>,
        val isTrending: Boolean,
        val hasMore: Boolean = false,
        val isLoadingMore: Boolean = false
    ) : OnlineSearchState
    data class Error(val message: String) : OnlineSearchState
}

data class AuraUiState(
    val activeTab: AuraTab = AuraTab.DESK,
    val activeFilter: TrackFilter = TrackFilter.ALL,
    val themeIndex: Int = 0,
    val tracks: List<Track> = DefaultAuraTracks,
    val currentIndex: Int = 0,
    val favorites: Set<String> = setOf("aura-1"),
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 48_000L,
    val isShuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val volume: Float = 0.8f,
    val wakeLockEnabled: Boolean = false,
    val statusLine: String = "Online API • Offline Download Ready",
    val onlineQuery: String = "",
    val selectedOnlineGenre: OnlineGenre = OnlineGenre.TRENDING,
    val onlineStatus: String = "Powered by Audius Free API • 50+ tracks per page",
    val onlineState: OnlineSearchState = OnlineSearchState.Idle,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandGains: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f,
    val spectrumBins: List<Float> = List(26) { 0.08f },
    val bassEnergy: Float = 0f,
    val showSplash: Boolean = true,
    val requestSearchFocusTick: Int = 0,
    val scrollToFavoritesTick: Int = 0
) {
    val currentTrack: Track
        get() = tracks.getOrNull(currentIndex) ?: DefaultAuraTracks.first()

    val currentPalette: AuraAccentPalette
        get() = AuraAccentPalettes[themeIndex.mod(AuraAccentPalettes.size)]

    val favoriteTracksWithIndex: List<Pair<Int, Track>>
        get() = tracks.mapIndexedNotNull { idx, track ->
            if (track.id in favorites) idx to track else null
        }

    val filteredTracksWithIndex: List<Pair<Int, Track>>
        get() = tracks.mapIndexedNotNull { idx, track ->
            val match = when (activeFilter) {
                TrackFilter.ALL -> true
                TrackFilter.ONLINE -> track.isOnline
                TrackFilter.FAVORITES -> track.id in favorites
                TrackFilter.DEVICE -> track.isDevice
            }
            if (match) idx to track else null
        }
}

fun formatDurationSeconds(seconds: Long): String {
    if (seconds < 0) return "0:00"
    val mins = seconds / 60
    val secs = seconds % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}

fun formatDurationMs(ms: Long): String = formatDurationSeconds((ms / 1000L).coerceAtLeast(0L))
