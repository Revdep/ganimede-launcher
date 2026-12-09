package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.EventList;
import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.MediaLayout;
import org.ganimede.launcher.core.MediaPages;
import org.ganimede.launcher.core.MediaSeek;
import org.ganimede.launcher.core.MediaSignature;
import org.ganimede.launcher.core.Memo;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.BiFunction;

/**
 * The same compact player on Home and its preview (issue 252): the round cover in its progress ring plays and pauses, a
 * long press opens the app; beside it the title's line over ⏮ ↺ ↻ ⏭ (the ±10 s keys while the session can jump),
 * touching. No margin; a plate only when one is chosen (D16). Nothing inside is mirrored, by either hand (issue 255).
 */
final class MediaRow extends FrameLayout {
    static final Bricks.Spec SPEC = Bricks.find("media");
    /** The keys' glyphs in their 48 dp targets at the start size, from the mock: ⏮ ⏭, and ↺ ↻ with «10» inside. */
    private static final float STEP_GLYPH = 22, SEEK_GLYPH = 26;
    private final float dp = getResources().getDisplayMetrics().density;
    private MediaController controller;
    /** The cover's square (media_artwork), which plays and pauses, and its ring. */
    private View artwork;
    private Ring ring;
    private MediaLayout.Group group = MediaLayout.group(SPEC.sdef(), 0);
    /** The Home's face: the title's line (D4) is measured in it. */
    private Typeface face = Typeface.DEFAULT;
    /** The ring's colour and the veil, read from the cover once per cover (D8). */
    private final Memo.Last<Cover, int[]> tints = new Memo.Last<>();
    private boolean seek;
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
        setClipChildren(false); // the ring's glow spreads past its square
        setVisibility(INVISIBLE); // the player slot stays above the music-apps row even when idle
    }

    private int px(float v) { return Math.round(v * dp); }

    /** The saved size: what the Home draws in its room; the + stops where a larger one draws no more (252 D5, D10). */
    private static int size(SharedPreferences p) {
        return Bricks.clampSize(SPEC, p.getInt(SPEC.ksize(), SPEC.sdef()));
    }

    /** The music apps' row under the player. */
    static MediaLayout.Geometry geometry(SharedPreferences p) {
        return MediaLayout.at(size(p));
    }

    /** Also size the reserved player slot when no session is available. */
    void look(SharedPreferences p, Typeface face) {
        prefs = p;
        this.face = face;
        group = MediaLayout.group(size(p), width);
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
    @android.annotation.SuppressLint("RtlHardcoded") // issue 255: left to right for either hand and language, as Material's playback keys
    void show(MediaController m, SharedPreferences p, int fg, Typeface face, boolean light,
              BiFunction<String, Integer, ImageView> appIcon, Consumer<Intent> open) {
        look(p, face);
        MediaLayout.Group g = group;
        int side = px(g.ring()), icon = px(g.cover());
        removeCallbacks(tick);
        removeAllViews();
        if (controller != null) controller.unregisterCallback(watch);
        controller = m;
        rebuild = () -> show(m, p, fg, face, light, appIcon, open);
        // D16, as the Agenda (EventSection.look): the plate, the text on it and the Home's shadow over the wallpaper only
        int alpha = p.getInt(MediaLayout.ALPHA_KEY, MediaLayout.DEFAULT_ALPHA);
        FolderLook back = EventSection.back(p, MediaLayout.BACKGROUND_KEY, alpha, Ui.night(getContext()));
        int ink = MediaLayout.textColor(p.getInt(MediaLayout.TEXT_KEY, 0), alpha, fg, back.text());
        boolean halo = EventList.shadowed(alpha, light);
        setBackground(EventSection.plate(this, back.color(), p.getInt(MediaLayout.OUTLINE_KEY, MediaLayout.NO_OUTLINE)));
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
        cover.setOutlineProvider(Ui.OVAL);
        cover.setClipToOutline(true);
        cover.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout square = new FrameLayout(getContext());
        square.setId(R.id.media_artwork);
        square.addView(cover, new LayoutParams(icon, icon, Gravity.CENTER));
        int[] tint = tints.get(new Cover(art), c -> {
            int[] px = pixels(c.art());
            return new int[]{Colors.arc(px), Colors.coverVeil(px)};
        });
        boolean lightInk = Colors.luminance(ink) > .5f; // the arc readable on what the text is readable on
        square.setForeground(ring = new Ring(ink, lightInk ? Colors.onDark(tint[0]) : Colors.onLight(tint[0]), tint[1], g.scale() * dp));
        if (open != null) {
            square.setOnClickListener(v -> {
                if (controller == null) return;
                if (playing()) controller.getTransportControls().pause();
                else controller.getTransportControls().play();
            });
            square.setOnLongClickListener(v -> { // D9: the app that plays, from its cover
                Intent i = getContext().getPackageManager().getLaunchIntentForPackage(m.getPackageName());
                if (i != null) open.accept(i);
                return i != null;
            });
        }
        square.setAccessibilityDelegate(open == null ? actions : opening(T.f(getContext(), "Open %s", Apps.appName(getContext(), m.getPackageName()))));
        addView(artwork = square, new LayoutParams(side, side, Gravity.LEFT | Gravity.CENTER_VERTICAL));
        CharSequence name = md == null ? null : md.getText(MediaMetadata.METADATA_KEY_TITLE),
                by = md == null ? null : md.getText(MediaMetadata.METADATA_KEY_ARTIST);
        TextView title = Ui.label(getContext(), 15 * g.text(), false, ink, face, halo);
        title.setId(R.id.media_title);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setGravity(Gravity.LEFT);
        CharSequence text = line(name, by, ink);
        title.setText(text);
        title.setContentDescription(TextUtils.isEmpty(name) || TextUtils.isEmpty(by) ? text.toString() : name + ", " + by);
        title.setAccessibilityDelegate(actions);
        // D9: no tap any more, yet TalkBack still stops on it, where the actions of issue 240 are
        if (android.os.Build.VERSION.SDK_INT >= 28) title.setScreenReaderFocusable(true);
        LayoutParams above = new LayoutParams(-1, -2, Gravity.LEFT | Gravity.BOTTOM);
        above.leftMargin = px(g.keyStart(0));
        above.bottomMargin = px(g.key());
        addView(title, above);
        seek = seeks(m);
        List<String> names = MediaLayout.keys(seek);
        for (int k = 0; k < names.size(); k++) {
            String kind = names.get(k);
            ImageView b = new ImageView(getContext());
            b.setId(switch (kind) {
                case "previous" -> R.id.media_previous;
                case "seekBack" -> R.id.media_seek_back;
                case "seekForward" -> R.id.media_seek_forward;
                default -> R.id.media_next;
            });
            // each target from its own rounded start, so they touch whatever the density
            int from = px(g.keyStart(k)), size = px(g.keyStart(k + 1)) - from;
            int inset = (size - px((kind.startsWith("seek") ? SEEK_GLYPH : STEP_GLYPH) * g.text())) / 2;
            b.setPadding(inset, inset, inset, inset);
            Glyph glyph = new Glyph(kind, ink);
            glyph.setHalo(halo); // the Home's shadow on the glyphs, as on their text
            if (halo) b.setLayerType(LAYER_TYPE_SOFTWARE, null); // Paint shadows on paths need software rendering
            b.setImageDrawable(glyph);
            b.setContentDescription(T.t(getContext(), switch (kind) {
                case "previous" -> "Previous";
                case "seekBack" -> "Back 10 seconds";
                case "seekForward" -> "Forward 10 seconds";
                default -> "Next";
            }));
            if (open != null) b.setOnClickListener(v -> {
                if (controller == null) return;
                MediaController.TransportControls controls = controller.getTransportControls();
                switch (kind) {
                    case "previous" -> controls.skipToPrevious();
                    case "next" -> controls.skipToNext();
                    default -> {
                        boolean forward = kind.equals("seekForward");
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
            LayoutParams at = new LayoutParams(size, size, Gravity.LEFT | Gravity.BOTTOM);
            at.leftMargin = from;
            addView(b, at);
        }
        if (isAttachedToWindow()) controller.registerCallback(watch);
        progress();
    }

    /** Point 5: the title in bold and «· artist» fainter and smaller, one line. */
    private static CharSequence line(CharSequence title, CharSequence artist, int fg) {
        SpannableStringBuilder s = new SpannableStringBuilder(title == null ? "" : title);
        s.setSpan(new StyleSpan(Typeface.BOLD), 0, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (TextUtils.isEmpty(artist)) return s;
        int from = s.length();
        s.append(from > 0 ? " · " : "").append(artist);
        s.setSpan(new ForegroundColorSpan(Colors.alpha(fg, 0xB3)), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        s.setSpan(new RelativeSizeSpan(13 / 15f), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return s;
    }

    /** The cover's pixels, small, for the ring's colour and the veil; null: no cover. */
    private static int[] pixels(Bitmap art) {
        Bitmap soft = art == null || art.getConfig() != Bitmap.Config.HARDWARE ? art : art.copy(Bitmap.Config.ARGB_8888, false);
        if (soft == null) return null;
        int[] px = new int[24 * 24];
        Bitmap.createScaledBitmap(soft, 24, 24, true).getPixels(px, 0, 24, 0, 0, 24, 24);
        return px;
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

    private boolean playing() {
        return state(controller) == PlaybackState.STATE_PLAYING;
    }

    private void progress() {
        removeCallbacks(tick);
        if (controller == null || ring == null) return;
        PlaybackState s = controller.getPlaybackState();
        boolean playing = s != null && s.getState() == PlaybackState.STATE_PLAYING;
        artwork.setContentDescription(T.t(getContext(), playing ? "Pause" : "Play")); // the same text again changes nothing
        ring.show(playing, MediaLayout.progress(position(s), duration()));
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
        // A box too narrow for the saved size's group (issues 234, 252): built again at once, so no frame shows the larger one.
        MediaLayout.Group fits = prefs == null ? group : MediaLayout.group(size(prefs), width);
        if (!fits.equals(group) || fits.text() != group.text()) {
            if (controller != null) rebuild.run();
            else look(prefs, face);
        }
        // D4: the title's line from its font, as MagnetFrame measures the box, over the keys
        int line = MagnetFrame.linePx(getResources(), Typeface.create(face, Typeface.NORMAL), 15 * group.text());
        super.onMeasure(w, MeasureSpec.makeMeasureSpec(line + px(group.key()), MeasureSpec.EXACTLY));
    }

    /** D9: TalkBack's «Open …» on the cover, its long press, beside the actions of issue 240. */
    private View.AccessibilityDelegate opening(String label) {
        return new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                if (actions != null) actions.onInitializeAccessibilityNodeInfo(host, info);
                else super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_LONG_CLICK, label));
            }

            @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                return actions != null ? actions.performAccessibilityAction(host, action, args) : super.performAccessibilityAction(host, action, args);
            }
        };
    }

    /** A cover, sent again as a new Bitmap at each read of the session (binder): the same cover is the same pixels (D8). */
    private record Cover(Bitmap art) {
        @Override public boolean equals(Object o) {
            return o instanceof Cover c && (art == null ? c.art == null : c.art != null && art.sameAs(c.art));
        }

        @Override public int hashCode() { return art == null ? 0 : 31 * art.getWidth() + art.getHeight(); }
    }

    /**
     * The cover's ring (points 2-4): over the cover a veil ({@link Colors#coverVeil}) and ⏸ or ▶; round it a faint track
     * and the progress arc in the cover's colour with a light glow, still while paused. {@code unit}: px of one of the
     * mock's dp at this size.
     */
    private static final class Ring extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path p = new Path(); // ⏸ or ▶, drawn again at each tick: not allocated per frame
        private final int track, arc, veil;
        private final float unit;
        private boolean playing;
        private float done;

        Ring(int fg, int arc, int veil, float unit) {
            track = Colors.alpha(fg, 0x38);
            this.arc = arc;
            this.veil = veil;
            this.unit = unit;
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        void show(boolean playing, float done) {
            if (playing == this.playing && done == this.done) return;
            this.playing = playing;
            this.done = done;
            invalidateSelf();
        }

        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float x = b.exactCenterX(), y = b.exactCenterY(), r = b.width() / 2f - 1.3f * unit, h = 16 * unit;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(veil);
            c.drawCircle(x, y, 26 * unit, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(Colors.WHITE); // on the veiled cover, whatever the Home's text colour
            paint.setStrokeWidth(2.8f * unit);
            p.rewind();
            if (playing) { // ⏸
                p.moveTo(x - .3f * h, y - h / 2);
                p.rLineTo(0, h);
                p.moveTo(x + .3f * h, y - h / 2);
                p.rLineTo(0, h);
            } else { // ▶
                p.moveTo(x - .32f * h, y - h / 2);
                p.lineTo(x + .5f * h, y);
                p.lineTo(x - .32f * h, y + h / 2);
                p.close();
            }
            c.drawPath(p, paint);
            paint.setStrokeWidth(1.82f * unit);
            paint.setColor(track);
            c.drawCircle(x, y, r, paint);
            if (done <= 0) return;
            paint.setStrokeWidth(2.6f * unit);
            paint.setColor(arc);
            paint.setShadowLayer(3 * unit, 0, 0, Colors.alpha(arc, 0x99));
            c.drawArc(x - r, y - r, x + r, y + r, -90, 360 * done, false, paint);
            paint.clearShadowLayer();
        }

        @Override public void setAlpha(int a) { paint.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
