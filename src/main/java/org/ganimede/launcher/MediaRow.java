package org.ganimede.launcher;

import org.ganimede.launcher.core.Colors;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

/**
 * The media player's row, one class for the home and its preview: the title and the three transport buttons, or, in the
 * preview while nothing plays, an outline with the part's name. Its text is as large as the "media_size" setting says.
 */
final class MediaRow extends LinearLayout {
    static final String SIZE_KEY = "media_size";
    private static final int SIZE_DEFAULT = 15;
    private final float dp = getResources().getDisplayMetrics().density;

    MediaRow(Context c, int id) {
        super(c);
        setId(id);
        setGravity(Gravity.CENTER_VERTICAL);
        setPaddingRelative(px(4), px(6), 0, px(6));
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
        setBackground(null);
        setAlpha(1);
        MediaMetadata md = m.getMetadata();
        CharSequence title = md == null ? null : md.getText(MediaMetadata.METADATA_KEY_TITLE);
        CharSequence artist = md == null ? null : md.getText(MediaMetadata.METADATA_KEY_ARTIST);
        boolean playing = m.getPlaybackState() != null && m.getPlaybackState().getState() == PlaybackState.STATE_PLAYING;
        float sp = p.getInt(SIZE_KEY, SIZE_DEFAULT);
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
            TextView b = Ui.label(getContext(), sp * 22 / SIZE_DEFAULT, true, fg, face, light);
            b.setId(i == 0 ? R.id.media_previous : i == 2 ? R.id.media_next : R.id.media_play_pause);
            b.setText(glyphs[i]);
            b.setContentDescription(T.t(getContext(), i == 0 ? "Previous" : i == 2 ? "Next" : playing ? "Pause" : "Play"));
            b.setGravity(Gravity.CENTER);
            b.setMinimumWidth(px(48));
            b.setMinimumHeight(px(48));
            b.setPaddingRelative(px(12), px(4), px(4), px(4));
            int k = i;
            if (open != null) b.setOnClickListener(v -> {
                MediaController.TransportControls c = m.getTransportControls();
                if (k == 0) c.skipToPrevious(); else if (k == 2) c.skipToNext(); else if (playing) c.pause(); else c.play();
            });
            addView(b);
        }
    }

    /** What the preview draws while there is nothing to show: the part's name in a dashed outline, half faded. */
    void sample(String name, SharedPreferences p, int fg, Typeface face, boolean light) {
        removeAllViews();
        TextView t = Ui.label(getContext(), p.getInt(SIZE_KEY, SIZE_DEFAULT), false, fg, face, light);
        t.setText(name);
        t.setPadding(px(12), 0, px(12), 0);
        t.setMinHeight(px(32));
        t.setGravity(Gravity.CENTER_VERTICAL);
        addView(t);
        setBackground(outline(fg, dp));
        setAlpha(0.5f);
    }

    /** The dashed outline of a part that has nothing to show yet. */
    static GradientDrawable outline(int fg, float dp) {
        GradientDrawable outline = new GradientDrawable();
        outline.setCornerRadius(Math.round(8 * dp));
        outline.setStroke(Math.round(1.5f * dp), Colors.alpha(fg, 0x66), Math.round(6 * dp), Math.round(4 * dp));
        return outline;
    }
}
