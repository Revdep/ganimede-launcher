package org.ganimede.launcher;

import org.ganimede.launcher.Apps.Item;
import org.ganimede.launcher.core.Magnets;
import org.ganimede.launcher.core.MediaLayout;
import org.ganimede.launcher.core.MediaPages;
import org.ganimede.launcher.core.MediaSignature;
import org.ganimede.launcher.core.Morph;

import android.animation.ValueAnimator;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.Gravity;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/** The media player under the clock, and the music apps that appear while headphones or speakers are connected. */
final class MediaRows {
    private final Ui ui;
    private final Apps apps;
    private final Launcher launcher;
    private final Handler handler;
    /** The page shown; {@link #player} holds it and the page beside it, which slides in during a swipe (issue 240). */
    final MediaRow media;
    private final MediaRow beside;
    final FrameLayout player;
    final LinearLayout music;
    /**
     * The pages' sessions, in the system's order, each watched, and what each draws; the sessions as last seen; the pages
     * when the swipe began; the page chosen and the one drawn.
     */
    private List<MediaController> pages = List.of();
    private List<MediaSignature> signatures = List.of();
    private List<MediaSession.Token> swiped = List.of();
    private List<MediaPages.Session<MediaSession.Token>> before = List.of();
    private MediaSession.Token shown, drawn, besideDrawn;
    /** How far the page shown is moved sideways, in px; a finger moves it, or an animation settles it on a page. */
    private float offset;
    private boolean dragging;
    private ValueAnimator settling;
    private boolean headphones;
    /** What each row draws now: the same again is not rebuilt; null (restyle) rebuilds it. */
    private MediaSignature mediaShown, musicShown;

    private final AudioDeviceCallback audio = new AudioDeviceCallback() {
        @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d) { checkHeadphones(); }
        @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d) { checkHeadphones(); }
    };
    /** Choose the pages again when one plays, pauses, changes track or ends; MediaRow watches its drawing on both surfaces. */
    private final MediaController.Callback watch = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState state) { post(); }
        @Override public void onMetadataChanged(MediaMetadata metadata) { post(); }
        @Override public void onSessionDestroyed() { post(); }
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
        beside = new MediaRow(ui.a, View.NO_ID);
        beside.clear();
        player = new FrameLayout(ui.a);
        // The pages slide inside the player's own room, the ring's glow round it too (252 D12): its edge, 4 dp out
        player.setClipChildren(false);
        int glow = Math.round(Magnets.EDGE * ui.a.getResources().getDisplayMetrics().density);
        player.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> v.setClipBounds(new Rect(-glow, -glow, r - l + glow, b - t + glow)));
        player.addView(media, new FrameLayout.LayoutParams(-1, -2));
        player.addView(beside, new FrameLayout.LayoutParams(-1, -2));
        media.actions(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (pages() < 2) return;
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_next_player, ui.tr("Next player")));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_previous_player, ui.tr("Previous player")));
            }
            @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action != R.id.action_next_player && action != R.id.action_previous_player || pages() < 2)
                    return super.performAccessibilityAction(host, action, args);
                if (!dragging && settling == null) {
                    swiped = tokens();
                    slide(action == R.id.action_next_player ? -media.getWidth() : media.getWidth(), null);
                }
                return true;
            }
        });
        music = musicRow(ui.a, ui.prefs);
    }

    void register() {
        ui.a.getSystemService(AudioManager.class).registerAudioDeviceCallback(audio, handler);
    }

    void unregister() {
        ui.a.getSystemService(AudioManager.class).unregisterAudioDeviceCallback(audio);
        for (MediaController m : pages) m.unregisterCallback(watch);
        pages = List.of();
    }

    void resume() {
        shown = drawn = null; // back on Home the swipe's choice is forgotten: the app that plays, drawn in place (spec 4, 8)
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

    /** The pages and the one shown again, from the active sessions; the player is drawn unless a swipe is moving it. */
    void updateMedia() {
        List<MediaController> all = MediaRow.sessions(ui.a, ui.prefs);
        List<MediaRow.Read> read = MediaRow.read(all);
        List<MediaPages.Session<MediaSession.Token>> now = MediaRow.pages(read);
        shown = MediaPages.shown(before, now, shown);
        before = now;
        List<MediaSession.Token> keys = MediaPages.pages(now);
        List<MediaController> next = new ArrayList<>();
        List<MediaSignature> each = new ArrayList<>();
        for (int i = 0; i < all.size(); i++) {
            if (!keys.contains(now.get(i).key())) continue;
            MediaController kept = MediaRow.find(pages, now.get(i).key()); // the same controller, so its callback can be unregistered
            if (kept == null) (kept = all.get(i)).registerCallback(watch, handler);
            next.add(kept);
            each.add(read.get(i).signature());
        }
        for (MediaController m : pages) if (!next.contains(m)) m.unregisterCallback(watch);
        pages = next;
        signatures = each;
        if (!dragging && settling == null) draw(true);
    }

    /** How many pages the player has. */
    int pages() {
        return pages.size();
    }

    /** Whether the point on screen is on the player. */
    boolean onPlayer(float x, float y) {
        Rect r = new Rect();
        return player.getGlobalVisibleRect(r) && r.contains((int) x, (int) y);
    }

    boolean dragging() {
        return dragging;
    }

    /** The finger moved dx px since it went down on the player (spec 8): the page follows it, the next or previous one beside it. */
    void drag(float dx) {
        if (settling != null) settling.end(); // its page is shown, then the finger moves it
        if (!dragging) swiped = tokens();
        dragging = true;
        move(dx, null);
    }

    /** The finger left at vx px/s (0: no fling): the player settles on the page MediaPages.turn chooses. */
    void release(float vx) {
        dragging = false;
        int w = media.getWidth();
        slide(-MediaPages.turn(offset, w, vx, ViewConfiguration.get(ui.a).getScaledMinimumFlingVelocity(), pages()) * w, null);
    }

    /** Slides the page shown to {@code to} px, the page beside it drawing {@code target} (null: the next or previous one). */
    private void slide(float to, MediaSession.Token target) {
        if (!Anim.on()) { settle(to, target); return; }
        settling = Anim.run(offset, to, Morph.SNAP_MS, Anim.EASE, v -> move(v, target), () -> settle(to, target));
        settling.start();
    }

    /** A slide ended a page away: the page beside, a swipe's next or previous one, is shown in place of the one drawn. */
    private void settle(float at, MediaSession.Token target) {
        settling = null;
        if (target == null) shown = MediaPages.settled(swiped, tokens(), drawn, shown, (int) -Math.signum(at));
        move(0, null);
        draw(false);
    }

    /** The page shown moved x px; beside it, on the side it leaves free, {@code target} or the next or previous page. */
    private void move(float x, MediaSession.Token target) {
        offset = x;
        media.setTranslationX(x);
        MediaSession.Token t = MediaPages.beside(tokens(), drawn, x, target);
        if (t == null && target != null) { // the page it turned to ended meanwhile: the page chosen now, in place
            if (settling != null) settling.cancel();
            settle(0, target);
            return;
        }
        if (t == null) {
            beside.clear();
            besideDrawn = null;
            return;
        }
        if (!t.equals(besideDrawn)) {
            besideDrawn = t;
            show(beside, MediaRow.find(pages, t), null);
            beside.setVisibility(View.VISIBLE);
        }
        beside.setTranslationX(x + (x < 0 ? media.getWidth() : -media.getWidth()));
    }

    /** Draws the page shown, unless it is drawn already; {@code turn}: one shown in place of another slides in (spec 5, 6, 8). */
    private void draw(boolean turn) {
        List<MediaSession.Token> tokens = tokens();
        MediaController m = MediaRow.find(pages, shown);
        if (turn && m != null && drawn != null && !shown.equals(drawn) && player.isShown() && Anim.on()) {
            media.setVisibility(View.VISIBLE); // a page that ended hid itself: it slides away instead
            slide(-MediaPages.towards(tokens, drawn, shown) * media.getWidth(), shown);
            return;
        }
        drawn = shown;
        MediaSignature now = MediaSignature.pages(signatures, tokens.indexOf(shown));
        if (now.equals(mediaShown)) return;
        mediaShown = now;
        media.setVisibility(m == null ? View.INVISIBLE : View.VISIBLE);
        if (m == null) media.look(ui.prefs, ui.face);
        else show(media, m, ui::open);
    }

    private List<MediaSession.Token> tokens() {
        List<MediaSession.Token> tokens = new ArrayList<>();
        for (MediaController m : pages) tokens.add(m.getSessionToken());
        return tokens;
    }

    private void show(MediaRow row, MediaController m, Consumer<Intent> open) {
        row.show(m, ui.prefs, ui.fg, ui.face, ui.light(), (pkg, size) -> {
            Item it = apps.byPackage(pkg);
            if (it == null) return null;
            Apps.resolveIcon(ui.a, ui.prefs, it);
            return ui.icon(it, size, ui.look);
        }, open);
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
        showMusic(music, ui.prefs, headphones, (k, size) -> {
            Item it = apps.find(k);
            if (it == null) return null;
            ImageView iv = ui.icon(it, size, ui.look);
            iv.setContentDescription(apps.label(it));
            iv.setOnClickListener(v -> launcher.launch(it, v));
            return iv;
        });
    }

    static void showMusic(LinearLayout music, SharedPreferences p, boolean headphones, BiFunction<String, Integer, ImageView> icon) {
        float dp = music.getResources().getDisplayMetrics().density;
        MediaLayout.Geometry g = MediaRow.geometry(p);
        int size = Math.round(g.scaled(MediaLayout.ICON) * dp), target = Math.round(g.iconTarget() * dp);
        int margin = Math.round(g.margin() * dp);
        music.setPaddingRelative(margin, 0, margin, 0);
        music.setGravity(Gravity.CENTER_VERTICAL);
        music.removeAllViews();
        if (headphones && p.getBoolean("music_on_headset", true)) {
            for (String k : p.getStringSet("music_apps", Set.of())) {
                ImageView iv = icon.apply(k, size);
                if (iv == null) continue;
                FrameLayout cell = new FrameLayout(music.getContext());
                cell.addView(iv, new FrameLayout.LayoutParams(size, size, Gravity.START | Gravity.CENTER_VERTICAL));
                if (iv.hasOnClickListeners()) {
                    cell.setContentDescription(iv.getContentDescription());
                    cell.setOnClickListener(v -> iv.performClick());
                    iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(target, target);
                lp.setMarginEnd(Math.round(g.scaled(MediaLayout.PITCH) * dp) - target);
                music.addView(cell, lp);
            }
        }
        music.setVisibility(music.getChildCount() > 0 ? View.VISIBLE : p.getBoolean("music_on_headset", true) ? View.INVISIBLE : View.GONE);
    }

    /**
     * The music apps' row as both surfaces hold it under the player (252 D6): sideways scrolling, so once its 48 dp targets
     * are wider than the piece ({@link MediaLayout.Geometry#musicScrolls}) no app is lost.
     */
    static HorizontalScrollView scrolling(LinearLayout music) {
        HorizontalScrollView s = new HorizontalScrollView(music.getContext());
        s.setHorizontalScrollBarEnabled(false);
        s.setOverScrollMode(View.OVER_SCROLL_NEVER);
        s.addView(music, new FrameLayout.LayoutParams(-2, -2));
        return s;
    }

    /** Both surfaces fit to the actual piece on measure, including the first layout and width changes. */
    static LinearLayout musicRow(Context c, SharedPreferences p) {
        return new LinearLayout(c) {
            @Override protected void onMeasure(int width, int height) {
                fitMusic(this, p, MeasureSpec.getSize(width));
                super.onMeasure(width, height);
            }
        };
    }

    private static void fitMusic(LinearLayout music, SharedPreferences p, int width) {
        float dp = music.getResources().getDisplayMetrics().density;
        MediaLayout.Geometry g = MediaRow.geometry(p);
        int row = Math.round(g.row() * dp);
        if (music.getMinimumHeight() != row) music.setMinimumHeight(row); // it asks for a layout: only on a change
        MediaLayout.Music layout = g.music((width - music.getPaddingLeft() - music.getPaddingRight()) / dp, music.getChildCount());
        int target = Math.round(layout.target() * dp), size = Math.round(layout.icon() * dp);
        for (int i = 0; i < music.getChildCount(); i++) {
            FrameLayout cell = (FrameLayout) music.getChildAt(i);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) cell.getLayoutParams();
            lp.width = lp.height = target;
            lp.setMarginEnd(Math.round((i + 1) * layout.pitch() * dp) - Math.round(i * layout.pitch() * dp) - target);
            lp.resolveLayoutDirection(music.getLayoutDirection());
            cell.getChildAt(0).getLayoutParams().width = size;
            cell.getChildAt(0).getLayoutParams().height = size;
        }
    }
}
