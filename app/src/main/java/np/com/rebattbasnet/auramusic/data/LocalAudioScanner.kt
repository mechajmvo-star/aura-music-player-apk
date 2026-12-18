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

    private val audioExtensionRegex = Regex("\\.(mp3|wav|ogg|flac|m4a|aac|opus|wma)$", RegexOption.IGNORE_CASE)
    private val artworkCacheDir = File(context.cacheDir, "aura_artwork").apply { mkdirs() }
    private val maxArtworkBytes = 2 * 1024 * 1024 // 2 MB cap prevents OOM during bulk scans

    suspend fun scanTreeUri(treeUri: Uri): List<Track> = withContext(Dispatchers.IO) {
        persistReadPermission(treeUri)
        val root = runCatching { DocumentFile.fromTreeUri(context, treeUri) }.getOrNull()
            ?: return@withContext emptyList()
        val found = mutableListOf<Pair<DocumentFile, String>>()
        val rootName = runCatching { root.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Device Storage"
        collectAudioFiles(root, rootName, found, depth = 0, maxDepth = 4, maxCount = 300)
        found.mapNotNull { (doc, folderName) ->
            runCatching {
                buildTrackFromUri(
                    uri = doc.uri,
                    fallbackName = doc.name,
                    fallbackFolder = folderName
                )
            }.getOrNull()
        }
    }

    suspend fun scanFileUris(uris: List<Uri>): List<Track> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri ->
            runCatching {
                persistReadPermission(uri)
                val doc = DocumentFile.fromSingleUri(context, uri)
                buildTrackFromUri(
                    uri = uri,
                    fallbackName = doc?.name,
                    fallbackFolder = "Device Storage"
                )
            }.getOrNull()
        }
    }

    fun isUriReadable(uriString: String?): Boolean {
        if (uriString.isNullOrBlank()) return false
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                File(uri.path.orEmpty()).canRead()
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        }.getOrDefault(false)
    }

    private fun collectAudioFiles(
        dir: DocumentFile,
        folderName: String,
        out: MutableList<Pair<DocumentFile, String>>,
        depth: Int,
        maxDepth: Int,
        maxCount: Int
    ) {
        if (depth > maxDepth || out.size >= maxCount) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        for (child in children) {
            if (out.size >= maxCount) break
            val isDir = runCatching { child.isDirectory }.getOrDefault(false)
            if (isDir) {
                val childName = runCatching { child.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: folderName
                collectAudioFiles(child, childName, out, depth + 1, maxDepth, maxCount)
            } else {
                val isFile = runCatching { child.isFile }.getOrDefault(false)
                if (!isFile) continue
                val mime = runCatching { child.type.orEmpty() }.getOrDefault("")
                val name = runCatching { child.name.orEmpty() }.getOrDefault("")
                if (mime.startsWith("audio/") || audioExtensionRegex.containsMatchIn(name)) {
                    out.add(child to folderName)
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
        if (!isUriReadable(uri.toString())) return null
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

            val artFile = File(artworkCacheDir, "cover_$hash.jpg")
            if (artFile.exists() && artFile.length() > 0L) {
                coverUrl = Uri.fromFile(artFile).toString()
            } else {
                val artBytes = try {
                    retriever.embeddedPicture
                } catch (_: Throwable) {
                    null
                }
                if (artBytes != null && artBytes.isNotEmpty() && artBytes.size <= maxArtworkBytes) {
                    runCatching {
                        artFile.writeBytes(artBytes)
                        coverUrl = Uri.fromFile(artFile).toString()
                    }
                }
            }
        } catch (_: Throwable) {
            // Keep fallback title/artist safely on unsupported containers or low memory
        } finally {
            try { retriever.release() } catch (_: Throwable) {}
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
