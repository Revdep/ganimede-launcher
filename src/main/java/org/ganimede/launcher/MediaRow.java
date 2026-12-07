package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.MediaLayout;
import org.ganimede.launcher.core.MediaPages;
import org.ganimede.launcher.core.MediaSeek;
import org.ganimede.launcher.core.MediaSignature;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.BiFunction;

/** The same 56 dp player on Home and its preview: shaped cover, two labels and three stroke controls, five when the session can seek. */
final class MediaRow extends LinearLayout {
    static final Bricks.Spec SPEC = Bricks.find("media");
    private final float dp = getResources().getDisplayMetrics().density;
    private MediaController controller;
    private ImageView transport;
    private Glyph play;
    private int foreground, accent;
    private MediaLayout.Geometry geometry = MediaLayout.at(SPEC.sdef());
    private boolean wasPlaying, seek;
    private Runnable rebuild;
    /** TalkBack's actions on the nodes it focuses, the title and the cover (issue 240); null: none. */
    private View.AccessibilityDelegate actions;
    private SharedPreferences prefs;
    /** The piece width in dp at the last measure; 0 before the first. */
    private int width;
    private final MediaController.Callback watch = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata metadata) { rebuild.run(); }
        @Override public void onPlaybackStateChanged(PlaybackState state) {
            if (seeks(controller) != seek) rebuild.run(); // the −10 s / +10 s keys come or go, on Home and preview alike
            else progress();
        }
        @Override public void onSessionDestroyed() {
            controller.unregisterCallback(this);
            controller = null;
            setVisibility(INVISIBLE);
            requestLayout();
        }
    };
    private final Runnable tick = this::progress;

    MediaRow(Context c, int id) {
        super(c);
        setId(id);
        setGravity(Gravity.CENTER_VERTICAL);
        setVisibility(INVISIBLE); // the player slot stays above the music-apps row even when idle
    }

    private int px(float v) { return Math.round(v * dp); }

    /** At the saved size, no larger than a piece {@code width} dp wide fits (issue 234). */
    static MediaLayout.Geometry geometry(SharedPreferences p, int width) {
        return MediaLayout.at(p.getInt(SPEC.ksize(), SPEC.sdef()), width);
    }

    /** Also size the reserved player slot when no session is available. */
    void look(SharedPreferences p) {
        prefs = p;
        geometry = geometry(p, width);
        setPaddingRelative(px(geometry.margin()), 0, px(geometry.margin()), 0);
        requestLayout();
    }

    /** Every active session in the system's order, while the player and notification access are on (granted, not bound: 224). */
    static List<MediaController> sessions(Context c, SharedPreferences p) {
        return p.getBoolean("media_player", true) && Ui.notifAllowed(c) ? NotifService.media(c) : List.of();
    }

    /** A session read once (one getMetadata, one getPlaybackState: binder calls): what its page is chosen on and what its row draws. */
    record Read(MediaPages.Session<MediaSession.Token> page, MediaSignature signature) {}

    /** Each session read once, in the system's order (issue 240). */
    static List<Read> read(List<MediaController> sessions) {
        List<Read> read = new ArrayList<>();
        for (MediaController m : sessions) {
            MediaMetadata md = m.getMetadata();
            PlaybackState s = m.getPlaybackState();
            int state = s == null ? PlaybackState.STATE_NONE : s.getState();
            read.add(new Read(new MediaPages.Session<>(m.getSessionToken(), state, md != null), MediaSignature.of(m.getSessionToken(),
                    md == null ? null : md.getText(MediaMetadata.METADATA_KEY_TITLE),
                    md == null ? null : md.getText(MediaMetadata.METADATA_KEY_ARTIST), state, s != null && MediaSeek.supported(s.getActions()))));
        }
        return read;
    }

    /** What the player's pages are chosen on: each session's token, state and whether it has a track. */
    static List<MediaPages.Session<MediaSession.Token>> pages(List<Read> read) {
        List<MediaPages.Session<MediaSession.Token>> pages = new ArrayList<>();
        for (Read r : read) pages.add(r.page());
        return pages;
    }

    /** The session of {@code token}; null: none. */
    static MediaController find(List<MediaController> sessions, MediaSession.Token token) {
        for (MediaController m : sessions) if (m.getSessionToken().equals(token)) return m;
        return null;
    }

    /** The page the Home opens on (spec 4), which the preview shows alone (spec 12); null: none. */
    static MediaController session(Context c, SharedPreferences p) {
        List<MediaController> all = sessions(c, p);
        List<MediaPages.Session<MediaSession.Token>> pages = pages(read(all));
        return find(all, MediaPages.shown(pages, pages, null));
    }

    /** TalkBack's actions on the title and the cover, from the next drawing on. */
    void actions(View.AccessibilityDelegate actions) {
        this.actions = actions;
    }

    /** Draws nothing and takes no room: the page beside the player, between two swipes (issue 240). */
    void clear() {
        removeCallbacks(tick);
        removeAllViews();
        if (controller != null) controller.unregisterCallback(watch);
        controller = null;
        setVisibility(GONE);
    }

    /** Null open: the preview draws the real session, without taking touches from its editor. */
    void show(MediaController m, SharedPreferences p, int fg, Typeface face, boolean light,
              BiFunction<String, Integer, ImageView> appIcon, Consumer<Intent> open) {
        look(p);
        MediaLayout.Geometry g = geometry;
        int icon = px(g.scaled(MediaLayout.ICON));
        removeCallbacks(tick);
        removeAllViews();
        if (controller != null) controller.unregisterCallback(watch);
        controller = m;
        rebuild = () -> show(m, p, fg, face, light, appIcon, open);
        foreground = fg;
        accent = light ? Colors.onDark(Ui.accent(p)) : Colors.onLight(Ui.accent(p));
        MediaMetadata md = m.getMetadata();
        Bitmap art = md == null ? null : md.getBitmap(MediaMetadata.METADATA_KEY_ART);
        if (art == null && md != null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        if (art == null && md != null) art = md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        ImageView cover;
        if (art != null) {
            cover = new ImageView(getContext());
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setImageBitmap(art);
        } else {
            cover = appIcon.apply(m.getPackageName(), icon);
            if (cover == null) {
                cover = new ImageView(getContext());
                try {
                    Intent launch = getContext().getPackageManager().getLaunchIntentForPackage(m.getPackageName());
                    android.graphics.drawable.Drawable packed = launch == null ? null : IconPacks.fromPack(launch.getComponent());
                    Icons.apply(cover, packed != null ? packed : getContext().getPackageManager().getApplicationIcon(m.getPackageName()),
                            packed != null, null, Icons.look(p), fg, Ui.accent(p), icon);
                } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
                    cover.setImageDrawable(new Glyph("music", fg));
                }
            }
        }
        FrameLayout artwork = new FrameLayout(getContext()) {
            @Override protected void dispatchDraw(Canvas c) {
                int save = c.save();
                c.clipPath(Icons.shapePath("squircle", getWidth()));
                super.dispatchDraw(c);
                c.restoreToCount(save);
            }
        };
        artwork.setId(R.id.media_artwork);
        artwork.setContentDescription(md != null && md.getText(MediaMetadata.METADATA_KEY_TITLE) != null
                ? md.getText(MediaMetadata.METADATA_KEY_TITLE) : m.getPackageName());
        cover.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        artwork.addView(cover, new FrameLayout.LayoutParams(-1, -1));
        addView(artwork, new LayoutParams(icon, icon));
        FrameLayout words = new FrameLayout(getContext()) {
            @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
                super.onLayout(changed, l, t, r, b);
                TextView title = (TextView) getChildAt(0), artist = (TextView) getChildAt(1);
                int gap = px(g.scaled(2));
                artist.setVisibility(MediaLayout.artistFits(getHeight(), title.getMeasuredHeight(), artist.getMeasuredHeight(), gap)
                        ? VISIBLE : INVISIBLE);
                int[] tops = MediaLayout.textTops(getHeight(), title.getMeasuredHeight(), artist.getMeasuredHeight(), gap);
                title.offsetTopAndBottom(tops[0] - title.getTop());
                artist.offsetTopAndBottom(tops[1] - artist.getTop());
            }
        };
        words.addView(label(md == null ? null : md.getText(MediaMetadata.METADATA_KEY_TITLE),
                R.id.media_title, g.scaled(16), true, fg, face, light), new FrameLayout.LayoutParams(-1, -2));
        words.addView(label(md == null ? null : md.getText(MediaMetadata.METADATA_KEY_ARTIST),
                R.id.media_artist, g.scaled(13), false, Colors.alpha(fg, 0xCC), face, light), new FrameLayout.LayoutParams(-1, -2));
        CharSequence by = ((TextView) words.getChildAt(1)).getText(); // read even when the artist is hidden for lack of height
        words.setContentDescription(TextUtils.isEmpty(by) ? ((TextView) words.getChildAt(0)).getText()
                : ((TextView) words.getChildAt(0)).getText() + ", " + by);
        if (open != null) {
            android.view.View.OnClickListener launch = v -> {
                Intent i = getContext().getPackageManager().getLaunchIntentForPackage(m.getPackageName());
                if (i != null) open.accept(i);
            };
            words.setOnClickListener(launch);
            artwork.setOnClickListener(launch);
        }
        words.setAccessibilityDelegate(actions);
        artwork.setAccessibilityDelegate(actions);
        LayoutParams names = new LayoutParams(0, px(g.row()));
        names.setMarginStart(px(g.artworkGap()));
        addView(words, names);
        seek = seeks(m);
        String[] keys = seek ? new String[]{"previous", "seekBack", "play", "seekForward", "next"} : new String[]{"previous", "play", "next"};
        for (String name : keys) {
            boolean isPlay = name.equals("play");
            ImageView b = new ImageView(getContext());
            b.setId(switch (name) {
                case "previous" -> R.id.media_previous;
                case "seekBack" -> R.id.media_seek_back;
                case "seekForward" -> R.id.media_seek_forward;
                case "next" -> R.id.media_next;
                default -> R.id.media_play_pause;
            });
            int inset = px(g.controlInset(isPlay));
            b.setPadding(inset, inset, inset, inset);
            b.setImageDrawable(new Glyph(name, fg));
            if (isPlay) transport = b;
            else b.setContentDescription(T.t(getContext(), switch (name) {
                case "previous" -> "Previous";
                case "seekBack" -> "Back 10 seconds";
                case "seekForward" -> "Forward 10 seconds";
                default -> "Next";
            }));
            if (open != null) b.setOnClickListener(v -> {
                if (controller == null) return;
                MediaController.TransportControls controls = controller.getTransportControls();
                switch (name) {
                    case "previous" -> controls.skipToPrevious();
                    case "next" -> controls.skipToNext();
                    case "play" -> { if (playing()) controls.pause(); else controls.play(); }
                    case "seekBack", "seekForward" -> {
                        boolean forward = name.equals("seekForward");
                        PlaybackState s = controller.getPlaybackState();
                        switch (MediaSeek.jump(s == null ? 0 : s.getActions(), forward)) {
                            case APP -> { if (forward) controls.fastForward(); else controls.rewind(); }
                            case SEEK_TO -> {
                                long to = MediaSeek.target(position(s), duration(), forward);
                                if (to != MediaSeek.NONE) controls.seekTo(to);
                            }
                        }
                    }
                }
            });
            addView(b, new LayoutParams(px(g.control(isPlay)), px(g.control(isPlay))));
        }
        play = null;
        if (isAttachedToWindow()) controller.registerCallback(watch);
        progress();
    }

    /** The −10 s / +10 s keys show only while each has a way: the app's rewind / fast forward or ACTION_SEEK_TO. */
    private static boolean seeks(MediaController m) {
        PlaybackState s = m.getPlaybackState();
        return s != null && MediaSeek.supported(s.getActions());
    }

    private static int state(MediaController m) {
        PlaybackState s = m.getPlaybackState();
        return s == null ? PlaybackState.STATE_NONE : s.getState();
    }

    private TextView label(CharSequence text, int id, float sp, boolean bold, int fg, Typeface face, boolean light) {
        TextView t = Ui.label(getContext(), sp, bold, fg, face, light);
        t.setId(id);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setText(text == null ? "" : text);
        return t;
    }

    private boolean playing() {
        return state(controller) == PlaybackState.STATE_PLAYING;
    }

    private void progress() {
        removeCallbacks(tick);
        if (controller == null || transport == null) return;
        PlaybackState s = controller.getPlaybackState();
        boolean playing = s != null && s.getState() == PlaybackState.STATE_PLAYING;
        if (play == null || wasPlaying != playing) {
            play = new Glyph(playing ? "pause" : "play", foreground);
            transport.setImageDrawable(play);
            transport.setContentDescription(T.t(getContext(), playing ? "Pause" : "Play"));
            wasPlaying = playing;
        }
        play.setProgress(MediaLayout.progress(position(s), duration()), accent);
        if (playing && isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE) postDelayed(tick, 1000);
    }

    /** Where the track is now; no state is an unknown position. */
    private static long position(PlaybackState s) {
        return s == null ? PlaybackState.PLAYBACK_POSITION_UNKNOWN : MediaSeek.position(s.getState(), s.getPosition(),
                s.getLastPositionUpdateTime(), SystemClock.elapsedRealtime(), s.getPlaybackSpeed());
    }

    /** The track length in ms; 0 when the app does not say. */
    private long duration() {
        MediaMetadata md = controller.getMetadata();
        return md == null ? 0 : md.getLong(MediaMetadata.METADATA_KEY_DURATION);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (controller != null) controller.registerCallback(watch);
        progress();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(tick);
        if (controller != null) controller.unregisterCallback(watch);
        super.onDetachedFromWindow();
    }
    @Override protected void onVisibilityChanged(android.view.View v, int visibility) {
        super.onVisibilityChanged(v, visibility);
        if (visibility == VISIBLE) progress(); else removeCallbacks(tick);
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) progress(); else removeCallbacks(tick);
    }

    @Override protected void onMeasure(int w, int h) {
        width = Math.round(MeasureSpec.getSize(w) / dp);
        // A piece too narrow for the saved size (issue 234): built again at once, so no frame shows the larger one.
        if (prefs != null && !geometry(prefs, width).equals(geometry)) {
            if (controller != null) rebuild.run();
            else look(prefs);
        }
        if (getChildCount() > 1) // artwork, words, then the controls; none before the first show
            getChildAt(1).getLayoutParams().width = geometry.textWidth(MeasureSpec.getSize(w), dp, seek);
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(px(geometry.row()), MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        // Keep the controls at the end even when scaled artwork and targets exhaust the text space.
        for (int i = 2; i < getChildCount(); i++) {
            android.view.View control = getChildAt(i);
            int start = geometry.controlStart(getWidth(), dp, i - 2, seek);
            int left = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? getWidth() - start - control.getMeasuredWidth() : start;
            control.layout(left, control.getTop(), left + control.getMeasuredWidth(), control.getBottom());
        }
    }
}
