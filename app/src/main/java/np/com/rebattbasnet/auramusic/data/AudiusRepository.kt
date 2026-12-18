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

data class AudiusPageResult(
    val tracks: List<Track>,
    val hasMore: Boolean,
    val nextOffset: Int
)

enum class OnlineGenre(val label: String, val apiParam: String?) {
    TRENDING("Trending", null),
    UNDERGROUND("Underground", "__underground__"),
    ELECTRONIC("Electronic", "Electronic"),
    HIP_HOP("Hip-Hop", "Hip-Hop/Rap"),
    POP("Pop", "Pop"),
    ROCK("Rock", "Rock"),
    AMBIENT("Ambient", "Ambient"),
    LOFI("Lo-Fi", "Lo-Fi"),
    RNB("R&B/Soul", "R&B/Soul"),
    WORLD("World", "World")
}

class AudiusRepository(private val context: Context) {

    @Volatile
    private var cachedHost: String? = null

    suspend fun fetchTracks(
        query: String,
        genre: OnlineGenre = OnlineGenre.TRENDING,
        offset: Int = 0,
        limit: Int = PAGE_SIZE
    ): Result<AudiusPageResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val candidateHosts = getCandidateHosts()
        var lastError: Throwable? = null

        for (host in candidateHosts) {
            try {
                val endpoint = buildEndpoint(host, trimmed, genre, offset, limit)
                val body = httpGet(endpoint)
                val json = JSONObject(body)
                val data = json.optJSONArray("data") ?: continue

                val parsed = buildList {
                    for (i in 0 until data.length()) {
                        val item = data.optJSONObject(i) ?: continue
                        val id = item.optString("id")
                        if (id.isBlank()) continue
                        // Skip non-streamable or broken 0-second entries
                        if (item.has("is_streamable") && !item.optBoolean("is_streamable", true)) continue
                        val duration = item.optLong("duration", 0L).coerceAtLeast(0L)
                        if (duration <= 0L) continue

                        val userObj = item.optJSONObject("user")
                        val artworkObj = item.optJSONObject("artwork")
                        val cover = artworkObj?.optString("480x480")?.takeIf { it.startsWith("http") }
                            ?: artworkObj?.optString("150x150")?.takeIf { it.startsWith("http") }

                        add(
                            Track(
                                id = "audius-$id",
                                title = item.optString("title", "Untitled Track").ifBlank { "Untitled Track" },
                                artist = userObj?.optString("name", "Audius Artist")?.ifBlank { "Audius Artist" }
                                    ?: "Audius Artist",
                                album = item.optString("genre", "").ifBlank { genre.label },
                                durationSec = duration,
                                source = TrackSource.ONLINE,
                                uri = "$host/v1/tracks/$id/stream?app_name=$APP_NAME",
                                coverUrl = cover
                            )
                        )
                    }
                }

                cachedHost = host
                val rawCount = data.length()
                return@withContext Result.success(
                    AudiusPageResult(
                        tracks = parsed,
                        hasMore = rawCount >= limit / 2 && rawCount > 0,
                        nextOffset = offset + rawCount
                    )
                )
            } catch (t: Throwable) {
                lastError = t
            }
        }

        Result.failure(lastError ?: IllegalStateException("Could not reach Audius API"))
    }

    private fun buildEndpoint(
        host: String,
        query: String,
        genre: OnlineGenre,
        offset: Int,
        limit: Int
    ): String {
        return when {
            query.isNotEmpty() -> {
                val encoded = URLEncoder.encode(query, "UTF-8")
                "$host/v1/tracks/search?query=$encoded&limit=$limit&offset=$offset&app_name=$APP_NAME"
            }
            genre == OnlineGenre.UNDERGROUND -> {
                "$host/v1/tracks/trending/underground?limit=$limit&offset=$offset&app_name=$APP_NAME"
            }
            !genre.apiParam.isNullOrBlank() -> {
                val encodedGenre = URLEncoder.encode(genre.apiParam, "UTF-8")
                "$host/v1/tracks/trending?genre=$encodedGenre&limit=$limit&offset=$offset&app_name=$APP_NAME"
            }
            else -> {
                "$host/v1/tracks/trending?limit=$limit&offset=$offset&app_name=$APP_NAME"
            }
        }
    }

    private fun getCandidateHosts(): List<String> {
        val hosts = LinkedHashSet<String>()
        cachedHost?.let { hosts.add(it) }
        try {
            val response = httpGet("https://api.audius.co", timeoutMs = 6_000)
            val arr = JSONObject(response).optJSONArray("data")
            if (arr != null) {
                for (i in 0 until minOf(arr.length(), 4)) {
                    val discovered = arr.optString(i).trimEnd('/')
                    if (discovered.startsWith("https://")) {
                        hosts.add(discovered)
                    }
                }
            }
        } catch (_: Throwable) {
            // Fall through to verified fallback hosts
        }
        hosts.addAll(FALLBACK_HOSTS)
        return hosts.toList()
    }

    fun enqueueDownload(track: Track): Result<String> {
        val streamUrl = track.uri?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?: return Result.failure(IllegalArgumentException("No downloadable stream URL"))

        return runCatching {
            val safeName = track.title
                .replace(Regex("[^a-zA-Z0-9 _-]"), "")
                .replace(Regex("\\s+"), " ")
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

    private fun httpGet(urlString: String, timeoutMs: Int = 11_000): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = timeoutMs
            readTimeout = timeoutMs + 3_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AuraMusicPlayer/7.3 (Android)")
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
        const val PAGE_SIZE = 50
        private const val APP_NAME = "AuraMusicPlayer"
        private val FALLBACK_HOSTS = listOf(
            "https://discoveryprovider.audius.co",
            "https://discoveryprovider2.audius.co",
            "https://audius-discovery-1.cultur3stake.com",
            "https://audius-dp.amsterdam.creatorseed.com"
        )
    }
}
