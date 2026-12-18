package np.com.rebattbasnet.auramusic;

import android.net.Uri;
import android.content.ComponentName;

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
            new ComponentName(getContext(), AuraPlaybackService.class)
        );

        controllerFuture = new MediaController.Builder(
            getContext(), token
        ).buildAsync();

        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
                android.util.Log.d("AuraPlayback", "Player connected");
            } catch (Exception e) {
                android.util.Log.e("AuraPlayback", "Connection failed", e);
            }
        }, getContext().getMainExecutor());
    }

    private void whenReady(PluginCall call, Runnable action) {
        if (controller != null) {
            action.run();
            return;
        }

        if (controllerFuture == null) {
            call.reject("Player connection not started");
            return;
        }

        controllerFuture.addListener(() -> {
            try {
                controller = controllerFuture.get();
                action.run();
            } catch (Exception e) {
                call.reject("Player connection failed: " + e.getMessage());
            }
        }, getContext().getMainExecutor());
    }

    @PluginMethod
    public void play(PluginCall call) {
        String url = call.getString("url");
        String title = call.getString("title", "Aura Music");
        String artist = call.getString("artist", "Unknown Artist");

        if (url == null || url.isEmpty()) {
            call.reject("Music URL missing");
            return;
        }

        whenReady(call, () -> {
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
        });
    }

    @PluginMethod
    public void pause(PluginCall call) {
        whenReady(call, () -> {
            controller.pause();
            call.resolve();
        });
    }

    @PluginMethod
    public void resume(PluginCall call) {
        whenReady(call, () -> {
            controller.play();
            call.resolve();
        });
    }

    @PluginMethod
    public void stop(PluginCall call) {
        whenReady(call, () -> {
            controller.stop();
            call.resolve();
        });
    }

    @PluginMethod
    public void seekTo(PluginCall call) {
        long position = call.getLong("position", 0L);

        whenReady(call, () -> {
            controller.seekTo(position);
            call.resolve();
        });
    }

    @PluginMethod
    public void getState(PluginCall call) {
        whenReady(call, () -> {
            JSObject result = new JSObject();

            result.put("isPlaying", controller.isPlaying());
            result.put("position", controller.getCurrentPosition());
            result.put("duration", controller.getDuration());
            result.put("playbackState", controller.getPlaybackState());

            call.resolve(result);
        });
    }

    @Override
    protected void handleOnDestroy() {
        if (controllerFuture != null) {
            MediaController.releaseFuture(controllerFuture);
            controllerFuture = null;
            controller = null;
        }
        super.handleOnDestroy();
    }
}
