package np.com.rebattbasnet.auramusic.data

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import np.com.rebattbasnet.auramusic.model.Track
import np.com.rebattbasnet.auramusic.model.TrackSource
import java.io.File
import java.security.MessageDigest

class LocalAudioScanner(private val context: Context) {

    private val audioExtensionRegex = Regex("\\.(mp3|wav|ogg|flac|m4a|aac|opus)$", RegexOption.IGNORE_CASE)
    private val artworkCacheDir = File(context.cacheDir, "aura_artwork").apply { mkdirs() }

    suspend fun scanTreeUri(treeUri: Uri): List<Track> = withContext(Dispatchers.IO) {
        persistReadPermission(treeUri)
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val found = mutableListOf<DocumentFile>()
        collectAudioFiles(root, found, depth = 0, maxDepth = 4, maxCount = 250)
        found.mapNotNull { doc ->
            buildTrackFromUri(
                uri = doc.uri,
                fallbackName = doc.name,
                fallbackFolder = doc.parentFile?.name ?: "Device Storage"
            )
        }
    }

    suspend fun scanFileUris(uris: List<Uri>): List<Track> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri ->
            persistReadPermission(uri)
            val doc = DocumentFile.fromSingleUri(context, uri)
            buildTrackFromUri(
                uri = uri,
                fallbackName = doc?.name,
                fallbackFolder = "Device Storage"
            )
        }
    }

    private fun collectAudioFiles(
        dir: DocumentFile,
        out: MutableList<DocumentFile>,
        depth: Int,
        maxDepth: Int,
        maxCount: Int
    ) {
        if (depth > maxDepth || out.size >= maxCount) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (out.size >= maxCount) break
            if (child.isDirectory) {
                collectAudioFiles(child, out, depth + 1, maxDepth, maxCount)
            } else if (child.isFile) {
                val mime = child.type.orEmpty()
                val name = child.name.orEmpty()
                if (mime.startsWith("audio/") || audioExtensionRegex.containsMatchIn(name)) {
                    out.add(child)
                }
            }
        }
    }

    private fun persistReadPermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private fun buildTrackFromUri(
        uri: Uri,
        fallbackName: String?,
        fallbackFolder: String
    ): Track? {
        val hash = sha1(uri.toString()).take(16)
        val cleanFallbackTitle = fallbackName
            ?.replace(Regex("\\.[^/.]+$"), "")
            ?.replace(Regex("[-_]+"), " ")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: "Audio Track"

        var title = cleanFallbackTitle
        var artist = fallbackFolder
        var album = ""
        var durationSec = 0L
        var coverUrl: String? = null

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotBlank() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()?.takeIf { it.isNotBlank() }?.let { album = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { durationSec = (it / 1000L).coerceAtLeast(0L) }

            val artBytes = retriever.embeddedPicture
            if (artBytes != null && artBytes.isNotEmpty()) {
                val artFile = File(artworkCacheDir, "cover_$hash.jpg")
                if (!artFile.exists()) {
                    artFile.writeBytes(artBytes)
                }
                coverUrl = Uri.fromFile(artFile).toString()
            }
        } catch (_: Exception) {
            // Keep fallback title/artist if container lacks metadata
        } finally {
            runCatching { retriever.release() }
        }

        return Track(
            id = "device-$hash",
            title = title,
            artist = artist,
            album = album,
            durationSec = durationSec,
            source = TrackSource.DEVICE,
            uri = uri.toString(),
            coverUrl = coverUrl
        )
    }

    private fun sha1(input: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
