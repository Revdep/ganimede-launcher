package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;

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
    private static final int PAD_DP = 6;
    /** The row's least height (dp): a 48 dp button between its paddings. The preview's placeholder takes the same. */
    static final int MIN_HEIGHT_DP = 2 * PAD_DP + Bricks.TARGET;
    private final float dp = getResources().getDisplayMetrics().density;

    MediaRow(Context c, int id) {
        super(c);
        setId(id);
        setGravity(Gravity.CENTER_VERTICAL);
        setPaddingRelative(px(4), px(PAD_DP), 0, px(PAD_DP));
        setVisibility(GONE);
    }

    private int px(float v) { return Math.round(v * dp); }

    /** The row's height in dp when its buttons' glyphs are {@code glyphDp} high: never under a 48 dp button. */
    static int heightDp(int glyphDp) {
        return 2 * PAD_DP + Math.max(Bricks.TARGET, glyphDp + 8);
    }

    /** The session to show: the one playing (or paused last), while the player is switched on and notifications are readable. */
    static MediaController session(Context c, SharedPreferences p) {
        return p.getBoolean("media_player", true) && NotifService.connected ? NotifService.media(c) : null;
    }

    /** The row of a playing {@code m}; {@code open} starts the app on a tap on the title. Null: a picture only, nothing answers a touch. */
    void show(MediaController m, SharedPreferences p, int fg, Typeface face, boolean light, Consumer<Intent> open) {
        removeAllViews();
        MediaMetadata md = m.getMetadata();
        CharSequence title = md == null ? null : md.getText(MediaMetadata.METADATA_KEY_TITLE);
        CharSequence artist = md == null ? null : md.getText(MediaMetadata.METADATA_KEY_ARTIST);
        boolean playing = m.getPlaybackState() != null && m.getPlaybackState().getState() == PlaybackState.STATE_PLAYING;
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
            b.setMinimumWidth(px(Bricks.TARGET));
            b.setMinimumHeight(px(Bricks.TARGET));
            b.setPaddingRelative(px(12), px(4), px(4), px(4));
            int k = i;
            if (open != null) b.setOnClickListener(v -> {
                MediaController.TransportControls c = m.getTransportControls();
                if (k == 0) c.skipToPrevious(); else if (k == 2) c.skipToNext(); else if (playing) c.pause(); else c.play();
            });
            addView(b);
        }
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
