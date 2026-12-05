package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.MediaSignature;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

/**
 * The media player's row on the Home and its preview: the title and three transport buttons, sized by its brick Spec.
 */
final class MediaRow extends LinearLayout {
    static final Bricks.Spec SPEC = Bricks.find("media");
    private final float dp = getResources().getDisplayMetrics().density;

    MediaRow(Context c, int id) {
        super(c);
        setId(id);
        setGravity(Gravity.CENTER_VERTICAL);
        setPaddingRelative(px(4), px(Bricks.MEDIA_ROW_PAD), 0, px(Bricks.MEDIA_ROW_PAD));
        setVisibility(GONE);
    }

    private int px(float v) { return Math.round(v * dp); }

    /** The session to show: the one playing (or paused last), while the player is switched on and notifications are readable. */
    static MediaController session(Context c, SharedPreferences p) {
        return p.getBoolean("media_player", true) && NotifService.connected ? NotifService.media(c) : null;
    }

    /** The row of a playing {@code m}; {@code open} starts the app on a tap on the title. Null: a picture only, nothing answers a touch. */
    void show(MediaController m, SharedPreferences p, int fg, Typeface face, boolean light, Consumer<Intent> open) {
        removeAllViews();
        CharSequence title = text(m, MediaMetadata.METADATA_KEY_TITLE), artist = text(m, MediaMetadata.METADATA_KEY_ARTIST);
        boolean playing = state(m) == PlaybackState.STATE_PLAYING;
        float sp = p.getInt(SPEC.ksize(), SPEC.sdef());
        TextView t = Ui.label(getContext(), sp, true, fg, face, light);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setText("♪ " + (title == null ? "" : title) + (artist == null ? "" : " · " + artist));
        if (open != null) t.setOnClickListener(v -> {
            Intent i = getContext().getPackageManager().getLaunchIntentForPackage(m.getPackageName());
            if (i != null) open.accept(i);
        });
        addView(t, new LayoutParams(0, -2, 1));
        String[] glyphs = {"⏮", playing ? "⏸" : "▶", "⏭"};
        for (int i = 0; i < 3; i++) {
            TextView b = Ui.label(getContext(), sp * 22 / SPEC.sdef(), true, fg, face, light);
            b.setId(i == 0 ? R.id.media_previous : i == 2 ? R.id.media_next : R.id.media_play_pause);
            b.setText(glyphs[i]);
            b.setContentDescription(T.t(getContext(), i == 0 ? "Previous" : i == 2 ? "Next" : playing ? "Pause" : "Play"));
            b.setGravity(Gravity.CENTER);
            b.setMinimumWidth(px(Bricks.TARGET)); // its height is the glyph's (Bricks.mediaRowDp): the 48 dp is RowTargets'
            int pad = px(Bricks.MEDIA_BUTTON_PAD);
            b.setPaddingRelative(px(12), pad, pad, pad);
            int k = i;
            if (open != null) b.setOnClickListener(v -> {
                MediaController.TransportControls c = m.getTransportControls();
                if (k == 0) c.skipToPrevious(); else if (k == 2) c.skipToNext(); else if (playing) c.pause(); else c.play();
            });
            addView(b);
        }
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

    /** Measure the natural row first, then give any remaining title room to the weighted, ellipsized label. */
    @Override
    protected void onMeasure(int w, int h) {
        int width = getPaddingLeft() + getPaddingRight();
        for (int i = 0; i < getChildCount(); i++) {
            android.view.View child = getChildAt(i);
            child.measure(MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
                    MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
            width += child.getMeasuredWidth();
        }
        super.onMeasure(MeasureSpec.makeMeasureSpec(resolveSize(width, w), MeasureSpec.EXACTLY), h);
    }
}
