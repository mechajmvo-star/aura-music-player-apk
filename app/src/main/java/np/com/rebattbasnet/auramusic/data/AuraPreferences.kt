package np.com.rebattbasnet.auramusic.data

import android.content.Context
import np.com.rebattbasnet.auramusic.model.EqPreset
import np.com.rebattbasnet.auramusic.model.Track
import np.com.rebattbasnet.auramusic.model.TrackSource
import org.json.JSONArray
import org.json.JSONObject

class AuraPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadFavorites(): Set<String> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return setOf("aura-1")
        return runCatching {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i)
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(setOf("aura-1"))
    }

    fun saveFavorites(favorites: Set<String>) {
        val arr = JSONArray()
        favorites.forEach { arr.put(it) }
        prefs.edit().putString(KEY_FAVORITES, arr.toString()).apply()
    }

    fun loadThemeIndex(): Int = prefs.getInt(KEY_THEME_INDEX, 0)

    fun saveThemeIndex(index: Int) {
        prefs.edit().putInt(KEY_THEME_INDEX, index).apply()
    }

    fun loadVolume(): Float = prefs.getFloat(KEY_VOLUME, 0.8f).coerceIn(0f, 1f)

    fun saveVolume(volume: Float) {
        prefs.edit().putFloat(KEY_VOLUME, volume.coerceIn(0f, 1f)).apply()
    }

    fun loadEqPreset(): EqPreset = EqPreset.fromId(prefs.getString(KEY_EQ_PRESET, EqPreset.FLAT.id) ?: EqPreset.FLAT.id)

    fun saveEqPreset(preset: EqPreset) {
        prefs.edit().putString(KEY_EQ_PRESET, preset.id).apply()
    }

    fun loadEqBands(): List<Float> {
        val raw = prefs.getString(KEY_EQ_BANDS, null) ?: return EqPreset.FLAT.gains
        return runCatching {
            val arr = JSONArray(raw)
            List(5) { idx -> arr.optDouble(idx, 0.0).toFloat().coerceIn(-10f, 10f) }
        }.getOrDefault(EqPreset.FLAT.gains)
    }

    fun saveEqBands(bands: List<Float>) {
        val arr = JSONArray()
        bands.take(5).forEach { arr.put(it.toDouble()) }
        prefs.edit().putString(KEY_EQ_BANDS, arr.toString()).apply()
    }

    fun loadBassDb(): Float = prefs.getFloat(KEY_BASS_DB, 0f).coerceIn(0f, 12f)

    fun saveBassDb(db: Float) {
        prefs.edit().putFloat(KEY_BASS_DB, db.coerceIn(0f, 12f)).apply()
    }

    fun loadTrebleDb(): Float = prefs.getFloat(KEY_TREBLE_DB, 0f).coerceIn(-6f, 10f)

    fun saveTrebleDb(db: Float) {
        prefs.edit().putFloat(KEY_TREBLE_DB, db.coerceIn(-6f, 10f)).apply()
    }

    fun loadSavedDeviceTracks(): List<Track> {
        val raw = prefs.getString(KEY_DEVICE_TRACKS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val uri = obj.optString("uri")
                    if (id.isNotBlank() && uri.isNotBlank()) {
                        add(
                            Track(
                                id = id,
                                title = obj.optString("title", "Audio Track"),
                                artist = obj.optString("artist", "Device Storage"),
                                album = obj.optString("album", ""),
                                durationSec = obj.optLong("durationSec", 0L),
                                source = TrackSource.DEVICE,
                                uri = uri,
                                coverUrl = obj.optString("coverUrl").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveDeviceTracks(tracks: List<Track>) {
        val arr = JSONArray()
        tracks.filter { it.isDevice && !it.uri.isNullOrBlank() }.forEach { track ->
            val obj = JSONObject()
                .put("id", track.id)
                .put("title", track.title)
                .put("artist", track.artist)
                .put("album", track.album)
                .put("durationSec", track.durationSec)
                .put("uri", track.uri)
                .put("coverUrl", track.coverUrl ?: "")
            arr.put(obj)
        }
        prefs.edit().putString(KEY_DEVICE_TRACKS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "aura_v73_pro_prefs"
        private const val KEY_FAVORITES = "favs"
        private const val KEY_THEME_INDEX = "theme_index"
        private const val KEY_VOLUME = "volume"
        private const val KEY_EQ_PRESET = "eq_preset"
        private const val KEY_EQ_BANDS = "eq_bands"
        private const val KEY_BASS_DB = "bass_db"
        private const val KEY_TREBLE_DB = "treble_db"
        private const val KEY_DEVICE_TRACKS = "device_tracks"
    }
}
