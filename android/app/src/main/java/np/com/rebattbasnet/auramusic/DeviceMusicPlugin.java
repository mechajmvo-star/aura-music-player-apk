package np.com.rebattbasnet.auramusic;

import android.Manifest;
import android.content.ContentUris;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.os.Build;
import com.getcapacitor.PermissionState;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(name = "DeviceMusic", permissions = {
    @Permission(alias = "audio", strings = { Manifest.permission.READ_MEDIA_AUDIO }),
    @Permission(alias = "audioLegacy", strings = { Manifest.permission.READ_EXTERNAL_STORAGE })
})
public class DeviceMusicPlugin extends Plugin {
    @PluginMethod
    public void getSongs(PluginCall call) {
        String alias = Build.VERSION.SDK_INT >= 33 ? "audio" : "audioLegacy";
        if (getPermissionState(alias) != PermissionState.GRANTED) {
            requestPermissionForAlias(alias, call, "audioPermissionCallback");
            return;
        }
        scanSongs(call);
    }

    @PermissionCallback
    private void audioPermissionCallback(PluginCall call) {
        String alias = Build.VERSION.SDK_INT >= 33 ? "audio" : "audioLegacy";
        if (getPermissionState(alias) == PermissionState.GRANTED) scanSongs(call);
        else call.reject("Audio permission was denied");
    }

    private void scanSongs(PluginCall call) {
        JSArray songs = new JSArray();
        Uri collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION
        };
        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";
        try (Cursor cursor = getContext().getContentResolver().query(
                collection, projection, selection, null,
                MediaStore.Audio.Media.TITLE + " COLLATE NOCASE ASC")) {
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
                int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
                int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
                int albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
                int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    JSObject song = new JSObject();
                    song.put("id", "device-" + id);
                    song.put("title", cursor.getString(titleCol));
                    song.put("artist", cursor.getString(artistCol));
                    song.put("album", cursor.getString(albumCol));
                    song.put("duration", cursor.getLong(durationCol));
                    song.put("src", ContentUris.withAppendedId(collection, id).toString());
                    song.put("synth", false);
                    songs.put(song);
                }
            }
            JSObject result = new JSObject();
            result.put("songs", songs);
            call.resolve(result);
        } catch (Exception e) {
            call.reject("Could not scan device music: " + e.getMessage(), e);
        }
    }
}
