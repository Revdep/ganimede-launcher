package org.ganimede.launcher;

import org.ganimede.launcher.Apps.Item;
import org.ganimede.launcher.core.MediaSignature;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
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
import java.util.function.Function;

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
    /** What each row draws now: the same again is not rebuilt; null (restyle) rebuilds it. */
    private MediaSignature mediaShown, musicShown;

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
        MediaSignature now = MediaRow.signature(m);
        if (now.equals(mediaShown)) return;
        mediaShown = now;
        media.removeAllViews();
        media.setVisibility(m == null ? View.GONE : View.VISIBLE);
        if (m != null) media.show(m, ui.prefs, ui.fg, ui.face, ui.light(), ui::open);
    }

    private void checkHeadphones() {
        boolean on = headphones(ui.a, ui.prefs);
        if (on != headphones) {
            headphones = on;
            updateMusic();
        }
    }

    /** The same connected audio outputs decide whether music apps take room on either surface. */
    static boolean headphones(Context c, SharedPreferences p) {
        boolean aids = p.getBoolean("music_hearing_aids", false), on = false;
        for (AudioDeviceInfo d : c.getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int t = d.getType();
            if (t == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || t == AudioDeviceInfo.TYPE_WIRED_HEADSET
                    || t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == AudioDeviceInfo.TYPE_USB_HEADSET
                    || (Build.VERSION.SDK_INT >= 31 && t == AudioDeviceInfo.TYPE_BLE_HEADSET)
                    || (aids && Build.VERSION.SDK_INT >= 28 && t == AudioDeviceInfo.TYPE_HEARING_AID)) on = true;
        }
        return on;
    }

    /** Size, colours, font or the apps changed (refreshAll): both rows are built again at their next update. */
    void restyle() {
        mediaShown = musicShown = null;
    }

    /** Music apps appear above the favourites while headphones or speakers are connected. */
    void updateMusic() {
        MediaSignature now = MediaSignature.music(headphones, ui.prefs.getBoolean("music_on_headset", true),
                ui.prefs.getStringSet("music_apps", Set.of()));
        if (now.equals(musicShown)) return;
        musicShown = now;
        showMusic(music, ui.prefs, headphones, k -> {
            Item it = apps.find(k);
            if (it == null) return null;
            ImageView iv = ui.icon(it, ui.dp(MUSIC_ICON_DP), ui.look);
            iv.setContentDescription(apps.label(it));
            iv.setOnClickListener(v -> launcher.launch(it, v));
            return iv;
        });
    }

    static final int MUSIC_ICON_DP = 46, MUSIC_PAD_DP = 4;
    /** The music row's height (dp): its icons between its paddings. The preview's placeholder takes the same. */
    static final int MUSIC_ROW_DP = MUSIC_ICON_DP + 2 * MUSIC_PAD_DP;

    static void showMusic(LinearLayout music, SharedPreferences p, boolean headphones, Function<String, ImageView> icon) {
        float dp = music.getResources().getDisplayMetrics().density;
        music.setPaddingRelative(0, Math.round(MUSIC_PAD_DP * dp), 0, Math.round(MUSIC_PAD_DP * dp));
        music.removeAllViews();
        if (headphones && p.getBoolean("music_on_headset", true)) {
            int size = Math.round(MUSIC_ICON_DP * dp);
            for (String k : p.getStringSet("music_apps", Set.of())) {
                ImageView iv = icon.apply(k);
                if (iv == null) continue;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
                lp.setMarginEnd(Math.round(14 * dp));
                music.addView(iv, lp);
            }
        }
        music.setVisibility(music.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }
}
