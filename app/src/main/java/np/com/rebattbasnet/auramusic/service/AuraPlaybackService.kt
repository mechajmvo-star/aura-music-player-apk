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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import np.com.rebattbasnet.auramusic.MainActivity
import kotlin.math.roundToInt

/**
 * Native Media3 background playback service with lockscreen notification controls
 * and hardware Equalizer / BassBoost DSP effects bound to ExoPlayer's audio session.
 */
class AuraPlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private var currentBands = FloatArray(5)
    private var currentBassDb = 0f
    private var currentTrebleDb = 0f

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachAudioEffects(audioSessionId)
            }
        })

        player = exoPlayer
        attachAudioEffects(exoPlayer.audioSessionId)

        val launchIntent = Intent(this, MainActivity::class.java)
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
                val baseCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(ACTION_APPLY_EQ, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(baseCommands)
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
                    applyAudioEffects()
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

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        releaseAudioEffects()

        runCatching {
            equalizer = Equalizer(0, sessionId).apply { enabled = true }
        }
        runCatching {
            bassBoost = BassBoost(0, sessionId).apply { enabled = true }
        }
        applyAudioEffects()
    }

    private fun applyAudioEffects() {
        runCatching {
            equalizer?.let { eq ->
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                val bandCount = eq.numberOfBands.toInt()
                for (b in 0 until bandCount) {
                    val mappedIdx = ((b.toFloat() / maxOf(1, bandCount - 1)) * 4f).roundToInt().coerceIn(0, 4)
                    var gainDb = currentBands[mappedIdx]
                    if (mappedIdx == 0) gainDb += currentBassDb * 0.6f
                    if (mappedIdx >= 3) gainDb += currentTrebleDb * 0.6f
                    val millibels = (gainDb * 100f).roundToInt().coerceIn(minMb, maxMb)
                    eq.setBandLevel(b.toShort(), millibels.toShort())
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                if (bb.strengthSupported) {
                    val strength = ((currentBassDb / 12f) * 1000f).roundToInt().coerceIn(0, 1000)
                    bb.setStrength(strength.toShort())
                }
            }
        }
    }

    private fun releaseAudioEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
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
        const val ACTION_APPLY_EQ = "np.com.rebattbasnet.auramusic.APPLY_EQ"
        const val EXTRA_BANDS = "extra_bands"
        const val EXTRA_BASS_DB = "extra_bass_db"
        const val EXTRA_TREBLE_DB = "extra_treble_db"
    }
}
