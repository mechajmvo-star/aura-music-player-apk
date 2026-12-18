package np.com.rebattbasnet.auramusic.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import np.com.rebattbasnet.auramusic.model.Track
import np.com.rebattbasnet.auramusic.model.TrackSource
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class AudiusRepository(private val context: Context) {

    @Volatile
    private var cachedHost: String = DEFAULT_HOST

    suspend fun searchTracks(query: String): Result<List<Track>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        runCatching {
            val host = resolveHost()
            val endpoint = if (trimmed.isEmpty()) {
                "$host/v1/tracks/trending?app_name=$APP_NAME"
            } else {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                "$host/v1/tracks/search?query=$encoded&app_name=$APP_NAME"
            }

            val body = httpGet(endpoint)
            val json = JSONObject(body)
            val data = json.optJSONArray("data") ?: return@runCatching emptyList()

            buildList {
                val limit = minOf(data.length(), 20)
                for (i in 0 until limit) {
                    val item = data.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    val userObj = item.optJSONObject("user")
                    val artworkObj = item.optJSONObject("artwork")
                    val cover = artworkObj?.optString("480x480")?.takeIf { it.isNotBlank() }
                        ?: artworkObj?.optString("150x150")?.takeIf { it.isNotBlank() }

                    add(
                        Track(
                            id = "audius-$id",
                            title = item.optString("title", "Untitled Track").ifBlank { "Untitled Track" },
                            artist = userObj?.optString("name", "Audius Artist")?.ifBlank { "Audius Artist" }
                                ?: "Audius Artist",
                            durationSec = item.optLong("duration", 0L).coerceAtLeast(0L),
                            source = TrackSource.ONLINE,
                            uri = "$host/v1/tracks/$id/stream?app_name=$APP_NAME",
                            coverUrl = cover
                        )
                    )
                }
            }
        }
    }

    fun enqueueDownload(track: Track): Result<String> {
        val streamUrl = track.uri?.takeIf { it.startsWith("https://") }
            ?: return Result.failure(IllegalArgumentException("No downloadable stream URL"))

        return runCatching {
            val safeName = track.title
                .replace(Regex("[^a-zA-Z0-9 _-]"), "")
                .trim()
                .ifEmpty { "aura-track" }
            val fileName = "$safeName.mp3"

            val request = DownloadManager.Request(Uri.parse(streamUrl)).apply {
                setTitle(track.title)
                setDescription("Downloading from Aura Music (${track.artist})")
                setMimeType("audio/mpeg")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            fileName
        }
    }

    private fun resolveHost(): String {
        return try {
            val response = httpGet("https://api.audius.co")
            val arr = JSONObject(response).optJSONArray("data")
            val discovered = arr?.optString(0)?.trimEnd('/')
            if (!discovered.isNullOrBlank() && discovered.startsWith("https://")) {
                cachedHost = discovered
            }
            cachedHost
        } catch (_: Exception) {
            cachedHost
        }
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 9_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from Audius API")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val DEFAULT_HOST = "https://discoveryprovider.audius.co"
        private const val APP_NAME = "AuraMusicPlayer"
    }
}
