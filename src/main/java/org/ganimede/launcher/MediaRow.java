package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.MediaLayout;
import org.ganimede.launcher.core.MediaSignature;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Typeface;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;
import java.util.function.BiFunction;

/** The same 56 dp player on Home and its preview: shaped cover, two labels and three stroke controls. */
final class MediaRow extends LinearLayout {
    static final Bricks.Spec SPEC = Bricks.find("media");
    private final float dp = getResources().getDisplayMetrics().density;
    private MediaController controller;
    private ImageView transport;
    private Glyph play;
    private int foreground, accent;
    private MediaLayout.Geometry geometry = MediaLayout.at(SPEC.sdef());
    private boolean wasPlaying;
    private Runnable rebuild;
    private final MediaController.Callback watch = new MediaController.Callback() {
        @Override public void onMetadataChanged(MediaMetadata metadata) { rebuild.run(); }
        @Override public void onPlaybackStateChanged(PlaybackState state) { progress(); }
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

    static MediaLayout.Geometry geometry(SharedPreferences p) {
        return MediaLayout.at(p.getInt(SPEC.ksize(), SPEC.sdef()));
    }

    /** Also size the reserved player slot when no session is available. */
    void look(SharedPreferences p) {
        geometry = geometry(p);
        setPaddingRelative(px(geometry.margin()), 0, px(geometry.margin()), 0);
        requestLayout();
    }

    /** The playing (or last paused) session, while the player and notification access are on (granted, not bound: 224). */
    static MediaController session(Context c, SharedPreferences p) {
        return p.getBoolean("media_player", true) && Ui.notifAllowed(c) ? NotifService.media(c) : null;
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
        LayoutParams names = new LayoutParams(0, px(g.row()));
        names.setMarginStart(px(g.artworkGap()));
        addView(words, names);
        for (int i = 0; i < 3; i++) {
            ImageView b = new ImageView(getContext());
            b.setId(i == 0 ? R.id.media_previous : i == 2 ? R.id.media_next : R.id.media_play_pause);
            int inset = px(g.controlInset(i == 1));
            b.setPadding(inset, inset, inset, inset);
            b.setImageDrawable(new Glyph(i == 0 ? "previous" : i == 2 ? "next" : "play", fg));
            if (i == 1) transport = b;
            else b.setContentDescription(T.t(getContext(), i == 0 ? "Previous" : "Next"));
            int k = i;
            if (open != null) b.setOnClickListener(v -> {
                if (controller == null) return;
                MediaController.TransportControls controls = controller.getTransportControls();
                if (k == 0) controls.skipToPrevious();
                else if (k == 2) controls.skipToNext();
                else if (playing()) controls.pause();
                else controls.play();
            });
            addView(b, new LayoutParams(px(g.control(i == 1)), px(g.control(i == 1))));
        }
        play = null;
        if (isAttachedToWindow()) controller.registerCallback(watch);
        progress();
    }

    /** What the row of {@code m} (null: no session) draws and answers to: a different one is built again. */
    static MediaSignature signature(MediaController m) {
        return m == null ? MediaSignature.of(null, null, null, 0) : MediaSignature.of(m.getSessionToken(),
                text(m, MediaMetadata.METADATA_KEY_TITLE), text(m, MediaMetadata.METADATA_KEY_ARTIST), state(m));
    }

    private static CharSequence text(MediaController m, String key) {
        MediaMetadata md = m.getMetadata();
        return md == null ? null : md.getText(key);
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
        MediaMetadata md = controller.getMetadata();
        long position = s == null ? 0 : s.getPosition();
        if (playing && position >= 0 && s.getLastPositionUpdateTime() > 0)
            position += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        play.setProgress(MediaLayout.progress(position, md == null ? 0 : md.getLong(MediaMetadata.METADATA_KEY_DURATION)), accent);
        if (playing && isAttachedToWindow() && isShown() && getWindowVisibility() == VISIBLE) postDelayed(tick, 1000);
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
        if (getChildCount() == 5)
            getChildAt(1).getLayoutParams().width = geometry.textWidth(MeasureSpec.getSize(w), dp);
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(px(geometry.row()), MeasureSpec.EXACTLY));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        if (getChildCount() != 5) return;
        // Keep the controls at the end even when scaled artwork and targets exhaust the text space.
        for (int i = 0; i < 3; i++) {
            android.view.View control = getChildAt(i + 2);
            int start = geometry.controlStart(getWidth(), dp, i);
            int left = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? getWidth() - start - control.getMeasuredWidth() : start;
            control.layout(left, control.getTop(), left + control.getMeasuredWidth(), control.getBottom());
        }
    }
}
