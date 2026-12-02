package org.ganimede.launcher;

import org.ganimede.launcher.Apps.Item;

import android.content.ComponentName;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;

import java.util.Set;

/** The media player under the clock, and the music apps that appear while headphones or speakers are connected. */
final class MediaRows {
    private final Ui ui;
    private final Apps apps;
    private final Launcher launcher;
    private final Handler handler;
    final MediaRow media;
    final LinearLayout music;
    private MediaController controller;
    private boolean headphones;

    private final AudioDeviceCallback audio = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d) { checkHeadphones(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d) { checkHeadphones(); }
    };
    private final MediaController.Callback watch = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { post(); }
        @Override public void onMetadataChanged(MediaMetadata m) { post(); }
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = l -> post();

    private void post() {
        handler.post(this::updateMedia);
    }

    MediaRows(Ui ui, Apps apps, Launcher launcher, Handler handler) {
        this.ui = ui;
        this.apps = apps;
        this.launcher = launcher;
        this.handler = handler;
        media = new MediaRow(ui.a, R.id.home_media_row);
        music = new LinearLayout(ui.a);
        music.setPaddingRelative(0, ui.dp(4), 0, ui.dp(4));
    }

    void register() {
        ui.a.getSystemService(AudioManager.class).registerAudioDeviceCallback(audio, handler);
    }

    void unregister() {
        ui.a.getSystemService(AudioManager.class).unregisterAudioDeviceCallback(audio);
        if (controller != null) controller.unregisterCallback(watch);
    }

    void resume() {
        try {
            ui.a.getSystemService(MediaSessionManager.class).addOnActiveSessionsChangedListener(sessions,
                    new ComponentName(ui.a, NotifService.class), handler);
        } catch (Exception ignored) {
            // No notification access: no media player.
        }
        checkHeadphones();
    }

    void pause() {
        try {
            ui.a.getSystemService(MediaSessionManager.class).removeOnActiveSessionsChangedListener(sessions);
        } catch (Exception ignored) {
            // Never added.
        }
    }

    void updateMedia() {
        MediaController found = MediaRow.session(ui.a, ui.prefs);
        boolean same = found != null && controller != null && found.getSessionToken().equals(controller.getSessionToken());
        MediaController m = same ? controller : found; // the controller the callback is registered on, so it can be unregistered later
        if (controller != null && !same) controller.unregisterCallback(watch);
        if (m != null && !same) m.registerCallback(watch, handler);
        controller = m;
        media.removeAllViews();
        media.setVisibility(m == null ? View.GONE : View.VISIBLE);
        if (m != null) media.show(m, ui.prefs, ui.fg, ui.face, ui.light(), ui::open);
    }

    private void checkHeadphones() {
        boolean aids = ui.prefs.getBoolean("music_hearing_aids", false), on = false;
        for (AudioDeviceInfo d : ui.a.getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int t = d.getType();
            if (t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == AudioDeviceInfo.TYPE_WIRED_HEADSET
                    || t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == AudioDeviceInfo.TYPE_USB_HEADSET
                    || (Build.VERSION.SDK_INT >= 31 && t == AudioDeviceInfo.TYPE_BLE_HEADSET)
                    || (aids && Build.VERSION.SDK_INT >= 28 && t == AudioDeviceInfo.TYPE_HEARING_AID)) on = true;
        }
        if (on != headphones) {
            headphones = on;
            updateMusic();
        }
    }

    /** Music apps appear above the favourites while headphones or speakers are connected. */
    void updateMusic() {
        music.removeAllViews();
        if (headphones && ui.prefs.getBoolean("music_on_headset", true)) {
            int size = ui.dp(46);
            for (String k : ui.prefs.getStringSet("music_apps", Set.of())) {
                Item it = apps.find(k);
                if (it == null) continue;
                ImageView iv = ui.icon(it, size, ui.look);
                iv.setContentDescription(apps.label(it));
                iv.setOnClickListener(v -> launcher.launch(it, v));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                lp.setMarginEnd(ui.dp(14));
                music.addView(iv, lp);
            }
        }
        music.setVisibility(music.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }
}
