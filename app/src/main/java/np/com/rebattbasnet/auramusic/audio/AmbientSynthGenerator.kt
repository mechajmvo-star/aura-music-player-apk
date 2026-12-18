package np.com.rebattbasnet.auramusic.audio

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates clean, cached WAV audio files for the 3 built-in ambient synth tracks
 * so they play natively through Media3 ExoPlayer inside AuraPlaybackService.
 * This eliminates AudioTrack thread-race crashes and enables true background playback,
 * lockscreen controls, and hardware EQ for every track in the app.
 */
class AmbientSynthGenerator(context: Context) {

    private val outputDir = File(context.cacheDir, "aura_synth").apply { mkdirs() }
    private val sampleRate = 16_000
    private val scale = doubleArrayOf(1.0, 1.125, 1.25, 1.5, 1.667, 2.0)

    suspend fun ensureSynthUri(trackId: String, baseFreqHz: Float): Uri = withContext(Dispatchers.IO) {
        val safeId = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val file = File(outputDir, "${safeId}_v2.wav")
        if (!file.exists() || file.length() < 10_000L) {
            generateWav(file, baseFreqHz.toDouble().coerceIn(55.0, 440.0), durationSec = 48)
        }
        Uri.fromFile(file)
    }

    private fun generateWav(target: File, baseFreq: Double, durationSec: Int) {
        val totalSamples = sampleRate * durationSec
        val dataSize = totalSamples * 2 // 16-bit mono
        val tempFile = File(outputDir, "${target.name}.tmp")
        val notePeriod = (sampleRate * 0.65).toInt()

        DataOutputStream(BufferedOutputStream(FileOutputStream(tempFile), 16_384)).use { out ->
            // RIFF WAV header (little-endian)
            out.writeBytes("RIFF")
            writeIntLE(out, 36 + dataSize)
            out.writeBytes("WAVE")
            out.writeBytes("fmt ")
            writeIntLE(out, 16) // PCM chunk size
            writeShortLE(out, 1) // AudioFormat PCM
            writeShortLE(out, 1) // Mono
            writeIntLE(out, sampleRate)
            writeIntLE(out, sampleRate * 2) // ByteRate
            writeShortLE(out, 2) // BlockAlign
            writeShortLE(out, 16) // BitsPerSample
            out.writeBytes("data")
            writeIntLE(out, dataSize)

            val fadeSamples = sampleRate * 2
            var phaseMain = 0.0
            var phaseSub = 0.0
            var phasePad = 0.0
            var phaseAir = 0.0

            val buffer = ByteArray(4096)
            var bufIdx = 0

            for (i in 0 until totalSamples) {
                val step = i / notePeriod
                val noteLocal = (i % notePeriod).toDouble() / notePeriod

                val f0 = baseFreq * scale[step % scale.size]
                val glide = 1.0 + 0.08 * sin(noteLocal * PI)

                phaseMain += 2.0 * PI * (f0 * glide) / sampleRate
                phaseSub += 2.0 * PI * (baseFreq * 0.5) / sampleRate
                phasePad += 2.0 * PI * (baseFreq * 1.5) / sampleRate
                phaseAir += 2.0 * PI * (f0 * 2.0) / sampleRate

                val attack = (noteLocal / 0.12).coerceIn(0.0, 1.0)
                val release = exp(-noteLocal * 2.3)
                val noteEnv = attack * release

                val padLfo = 0.65 + 0.35 * sin(2.0 * PI * i.toDouble() / (sampleRate * 8.0))
                val edgeFade = when {
                    i < fadeSamples -> i.toDouble() / fadeSamples
                    i > totalSamples - fadeSamples -> (totalSamples - i).toDouble() / fadeSamples
                    else -> 1.0
                }

                val sample = (
                    sin(phaseMain) * 0.42 * noteEnv +
                        sin(phaseSub) * 0.24 * padLfo +
                        sin(phasePad) * 0.18 * padLfo +
                        sin(phaseAir) * 0.10 * noteEnv
                    ) * 0.72 * edgeFade

                val pcm = (sample.coerceIn(-0.98, 0.98) * Short.MAX_VALUE).toInt()
                buffer[bufIdx++] = (pcm and 0xFF).toByte()
                buffer[bufIdx++] = ((pcm shr 8) and 0xFF).toByte()
                if (bufIdx >= buffer.size) {
                    out.write(buffer, 0, bufIdx)
                    bufIdx = 0
                }
            }
            if (bufIdx > 0) {
                out.write(buffer, 0, bufIdx)
            }
        }
        if (target.exists()) target.delete()
        tempFile.renameTo(target)
    }

    private fun writeIntLE(out: DataOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write((value shr 16) and 0xFF)
        out.write((value shr 24) and 0xFF)
    }

    private fun writeShortLE(out: DataOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }
}
