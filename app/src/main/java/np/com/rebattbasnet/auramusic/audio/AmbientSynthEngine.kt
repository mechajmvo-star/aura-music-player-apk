package np.com.rebattbasnet.auramusic.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Real-time procedural ambient synthesizer mirroring the Aura Web Audio synth engine.
 * Plays warm harmonic sine tones along [1, 1.125, 1.25, 1.5, 1.667, 2] with live
 * volume, bass, treble, and 5-band EQ tonal shaping.
 */
class AmbientSynthEngine(
    private val scope: CoroutineScope,
    private val onProgress: (positionMs: Long, durationMs: Long) -> Unit,
    private val onEnded: () -> Unit
) {
    private val sampleRate = 22_050
    private val scale = doubleArrayOf(1.0, 1.125, 1.25, 1.5, 1.667, 2.0)

    @Volatile private var baseFreq = 110.0
    @Volatile private var durationMs = 200_000L
    @Volatile private var elapsedSamples = 0L
    @Volatile private var volume = 0.8f
    @Volatile private var bassDb = 0f
    @Volatile private var trebleDb = 0f
    @Volatile private var eqBands = FloatArray(5)
    @Volatile private var isPlayingFlag = false
    @Volatile private var latestEnergy = 0f

    private var playJob: Job? = null
    private var audioTrack: AudioTrack? = null

    fun prepare(baseFreqHz: Float, durationSeconds: Long, resetPosition: Boolean = true) {
        baseFreq = baseFreqHz.toDouble().coerceIn(55.0, 440.0)
        durationMs = (durationSeconds.coerceAtLeast(1L)) * 1000L
        if (resetPosition) {
            elapsedSamples = 0L
            onProgress(0L, durationMs)
        }
    }

    fun start() {
        if (isPlayingFlag) return
        isPlayingFlag = true
        playJob?.cancel()
        playJob = scope.launch(Dispatchers.Default) {
            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(2048)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack = track
                track.play()

                val chunkFrames = 1024
                val buffer = ShortArray(chunkFrames)
                val notePeriodSamples = (sampleRate * 0.65).toLong()
                var lastReportMs = -1000L

                while (isActive && isPlayingFlag) {
                    val totalDurationSamples = (durationMs * sampleRate) / 1000L
                    if (elapsedSamples >= totalDurationSamples) {
                        isPlayingFlag = false
                        latestEnergy = 0f
                        onEnded()
                        break
                    }

                    val bassGain = dbToLinear((bassDb + eqBands[0] * 0.5f) * 0.55f).toDouble().coerceIn(0.4, 2.2)
                    val midGain = dbToLinear((eqBands[1] + eqBands[2]) * 0.3f).toDouble().coerceIn(0.4, 2.0)
                    val trebleGain = dbToLinear((trebleDb + (eqBands[3] + eqBands[4]) * 0.35f) * 0.45f).toDouble().coerceIn(0.3, 2.2)
                    val masterVol = (volume * 0.22f).toDouble()

                    var energyAcc = 0.0
                    for (i in 0 until chunkFrames) {
                        val globalSample = elapsedSamples + i
                        val stepIndex = (globalSample / notePeriodSamples).toInt()
                        val noteLocal = (globalSample % notePeriodSamples).toDouble() / notePeriodSamples

                        val f0 = baseFreq * scale[stepIndex % scale.size]
                        val glide = 1.0 + 0.5 * noteLocal
                        val phase1 = 2.0 * PI * f0 * glide * (globalSample.toDouble() / sampleRate)
                        val phaseSub = 2.0 * PI * (baseFreq * 0.5) * (globalSample.toDouble() / sampleRate)
                        val phaseAir = 2.0 * PI * (f0 * 2.5) * (globalSample.toDouble() / sampleRate)

                        // Smooth ambient attack & exponential release envelope
                        val attack = (noteLocal / 0.09).coerceIn(0.0, 1.0)
                        val release = exp(-noteLocal * 2.8)
                        val env = attack * release

                        val low = sin(phaseSub) * 0.42 * bassGain
                        val mid = sin(phase1) * 0.52 * midGain
                        val high = sin(phaseAir) * 0.14 * trebleGain

                        val sample = ((low + mid + high) * env * masterVol).coerceIn(-0.98, 0.98)
                        buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                        energyAcc += kotlin.math.abs(sample)
                    }

                    elapsedSamples += chunkFrames
                    latestEnergy = (energyAcc / chunkFrames * 4.2).toFloat().coerceIn(0f, 1f)
                    track.write(buffer, 0, chunkFrames)

                    val posMs = (elapsedSamples * 1000L) / sampleRate
                    if (posMs - lastReportMs >= 100L) {
                        lastReportMs = posMs
                        onProgress(posMs.coerceAtMost(durationMs), durationMs)
                    }
                }

                track.stop()
                track.release()
                audioTrack = null
            }.onFailure {
                isPlayingFlag = false
                latestEnergy = 0f
            }
        }
    }

    fun pause() {
        isPlayingFlag = false
        latestEnergy = 0f
        playJob?.cancel()
        playJob = null
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
    }

    fun seekToMs(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, durationMs)
        elapsedSamples = (clamped * sampleRate) / 1000L
        onProgress(clamped, durationMs)
    }

    fun setVolume(vol: Float) {
        volume = vol.coerceIn(0f, 1f)
    }

    fun setEq(bands: List<Float>, bassDb: Float, trebleDb: Float) {
        for (i in 0 until 5) {
            eqBands[i] = bands.getOrElse(i) { 0f }
        }
        this.bassDb = bassDb
        this.trebleDb = trebleDb
    }

    fun currentEnergy(): Float = if (isPlayingFlag) latestEnergy else 0f

    fun isPlaying(): Boolean = isPlayingFlag

    fun release() {
        pause()
    }

    private fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)
}
