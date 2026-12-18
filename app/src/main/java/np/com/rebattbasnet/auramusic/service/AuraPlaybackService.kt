package np.com.rebattbasnet.auramusic.service

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import np.com.rebattbasnet.auramusic.MainActivity
import np.com.rebattbasnet.auramusic.R
import kotlin.math.roundToInt

/**
 * Hardened Media3 background playback service supporting:
 * - Local SAF content:// URIs, cached synth file:// WAVs, and redirected HTTPS/HTTP Audius streams
 * - Reliable background notification with monochrome vector small icon (no OEM adaptive-icon crash)
 * - Lazy, crash-proof hardware Equalizer & BassBoost attachment
 * - Wake mode C.WAKE_MODE_NETWORK so screen-off streaming never stalls
 */
class AuraPlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var attachedSessionId: Int = C.AUDIO_SESSION_ID_UNSET

    private var currentBands = FloatArray(5)
    private var currentBassDb = 0f
    private var currentTrebleDb = 0f
    private var hasNonZeroEq = false

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        // Configure safe notification provider with monochrome vector small icon
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.notification_channel_name)
            .setNotificationId(NOTIFICATION_ID)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_stat_aura)
        setMediaNotificationProvider(notificationProvider)

        // Allow cross-protocol redirects so Audius 302 stream redirects work reliably
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("AuraMusicPlayer/7.3 (Android)")
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        val dataSourceFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && hasNonZeroEq) {
                    ensureAudioEffectsSafely(exoPlayer.audioSessionId)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && hasNonZeroEq) {
                    ensureAudioEffectsSafely(exoPlayer.audioSessionId)
                }
            }
        })

        player = exoPlayer

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(ACTION_APPLY_EQ, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(commands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == ACTION_APPLY_EQ) {
                    args.getFloatArray(EXTRA_BANDS)?.let { arr ->
                        for (i in 0 until minOf(5, arr.size)) {
                            currentBands[i] = arr[i]
                        }
                    }
                    currentBassDb = args.getFloat(EXTRA_BASS_DB, 0f)
                    currentTrebleDb = args.getFloat(EXTRA_TREBLE_DB, 0f)
                    hasNonZeroEq = currentBands.any { it != 0f } || currentBassDb != 0f || currentTrebleDb != 0f

                    val p = player
                    if (p != null && (p.playbackState == Player.STATE_READY || p.isPlaying)) {
                        ensureAudioEffectsSafely(p.audioSessionId)
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(pendingIntent)
            .setCallback(callback)
            .build()
    }

    /**
     * Only attaches native AudioFX when player is actively ready to avoid OEM
     * AudioFlinger / IllegalStateException crashes during service initialization.
     */
    private fun ensureAudioEffectsSafely(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        if (attachedSessionId != sessionId) {
            releaseAudioEffects()
            try {
                equalizer = Equalizer(0, sessionId).apply { enabled = true }
            } catch (_: Throwable) {
                equalizer = null
            }
            try {
                bassBoost = BassBoost(0, sessionId).apply { enabled = true }
            } catch (_: Throwable) {
                bassBoost = null
            }
            attachedSessionId = sessionId
        }
        applyAudioEffects()
    }

    private fun applyAudioEffects() {
        try {
            val eq = equalizer
            if (eq != null && eq.hasControl()) {
                val range = eq.bandLevelRange
                if (range != null && range.size >= 2) {
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    val bandCount = eq.numberOfBands.toInt()
                    if (bandCount > 0) {
                        for (b in 0 until bandCount) {
                            val mappedIdx = ((b.toFloat() / maxOf(1, bandCount - 1)) * 4f)
                                .roundToInt()
                                .coerceIn(0, 4)
                            var gainDb = currentBands[mappedIdx]
                            if (mappedIdx == 0) gainDb += currentBassDb * 0.6f
                            if (mappedIdx >= 3) gainDb += currentTrebleDb * 0.6f
                            val millibels = (gainDb * 100f).roundToInt().coerceIn(minMb, maxMb)
                            eq.setBandLevel(b.toShort(), millibels.toShort())
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            releaseAudioEffects()
        }

        try {
            val bb = bassBoost
            if (bb != null && bb.hasControl() && bb.strengthSupported) {
                val strength = ((currentBassDb / 12f) * 1000f).roundToInt().coerceIn(0, 1000)
                bb.setStrength(strength.toShort())
            }
        } catch (_: Throwable) {
            // Safe ignore on unsupported OEM audio HAL
        }
    }

    private fun releaseAudioEffects() {
        try { equalizer?.release() } catch (_: Throwable) {}
        try { bassBoost?.release() } catch (_: Throwable) {}
        equalizer = null
        bassBoost = null
        attachedSessionId = C.AUDIO_SESSION_ID_UNSET
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = player
        // Keep background playback alive while actively playing or paused with queue ready
        if (p == null || (!p.playWhenReady && !p.isPlaying && p.mediaItemCount == 0)) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        releaseAudioEffects()
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "aura_music_playback"
        const val NOTIFICATION_ID = 1001
        const val ACTION_APPLY_EQ = "np.com.rebattbasnet.auramusic.APPLY_EQ"
        const val EXTRA_BANDS = "extra_bands"
        const val EXTRA_BASS_DB = "extra_bass_db"
        const val EXTRA_TREBLE_DB = "extra_treble_db"
    }
}
