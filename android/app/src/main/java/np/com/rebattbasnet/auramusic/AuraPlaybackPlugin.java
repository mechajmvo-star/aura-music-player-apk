
package np.com.rebattbasnet.auramusic;

import android.net.Uri;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;
import com.google.common.util.concurrent.ListenableFuture;

@CapacitorPlugin(name = "AuraPlayback")
public class AuraPlaybackPlugin extends Plugin {

    private ListenableFuture<MediaController> controllerFuture;
    private MediaController controller;

    @Override
    public void load() {
        SessionToken token = new SessionToken(
            getContext(),
            new android.content.ComponentName(
                getContext(), AuraPlaybackService.class
            )
        );

        controllerFuture = new MediaController.Builder(
            getContext(), token
        ).buildAsync();

        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
            } catch (Exception e) {
                android.util.Log.e("AuraPlayback", "Connection failed", e);
            }
        }, getContext().getMainExecutor());
    }

    @PluginMethod
    public void play(PluginCall call) {
        String url = call.getString("url");
        String title = call.getString("title", "Aura Music");
        String artist = call.getString("artist", "Unknown Artist");

        if (controller == null || url == null || url.isEmpty()) {
            call.reject("Player not ready or URL missing");
            return;
        }

        MediaMetadata metadata = new MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .build();

        MediaItem item = new MediaItem.Builder()
            .setUri(Uri.parse(url))
            .setMediaMetadata(metadata)
            .build();

        controller.setMediaItem(item);
        controller.prepare();
        controller.play();
        call.resolve();
    }

    @PluginMethod
    public void pause(PluginCall call) {
        if (controller != null) controller.pause();
        call.resolve();
    }

    @PluginMethod
    public void resume(PluginCall call) {
        if (controller != null) controller.play();
        call.resolve();
    }

    @PluginMethod
    public void stop(PluginCall call) {
        if (controller != null) controller.stop();
        call.resolve();
    }

    @PluginMethod
    public void seekTo(PluginCall call) {
        if (controller != null) {
            controller.seekTo(call.getLong("position", 0L));
        }
        call.resolve();
    }
}
