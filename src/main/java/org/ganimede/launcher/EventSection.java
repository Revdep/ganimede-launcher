package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.EventList;
import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.Wx;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

/**
 * The calendar section, one class for the home and its preview: up to {@link EventList#MAX_ROWS} rows, one per event, and
 * one tap target for the agenda. It reads the calendar itself, so both draw the same rows from the same settings.
 */
final class EventSection extends LinearLayout {
    private final Context c;
    private final Handler handler = new Handler(Looper.getMainLooper());
    /** The smallest text a fixed box shrinks a row to. */
    static final int MIN_SP = 10;
    private int textColor, sizeSp = 16;
    /** The rows' face: MagnetFrame measures the box with it. */
    Typeface face = Typeface.DEFAULT;
    private float shadow;
    private String shown;
    private boolean reading, again;
    /** The process's last calendar read and the hidden calendars it skipped, as Apps keeps its list: main thread only (issue 258). */
    private static List<Agenda.Event> lastRead;
    private static Set<String> lastHidden;

    EventSection(Context c, int id) {
        super(c);
        this.c = c;
        setId(id);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(dp(Bricks.TARGET)); // one row alone is still a 48 dp target
        setVisibility(GONE);
        setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (host.hasOnClickListeners())
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, T.t(c, "Your agenda")));
            }
        });
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    /**
     * Size, face, colours and background from the section's settings. Over the wallpaper the text is the home's;
     * once the background covers, it is the colour readable on it, with no shadow ({@link EventList#COVERS}).
     */
    void look(SharedPreferences p, int homeText, Typeface face, boolean homeShadow, boolean systemDark) {
        int alpha = p.getInt(EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA);
        FolderLook back = back(p, EventList.BACKGROUND_KEY, alpha, systemDark);
        textColor = EventList.textColor(alpha, homeText, back.text());
        shadow = EventList.shadowed(alpha, homeShadow) ? dp(5) : 0;
        this.face = face;
        sizeSp = p.getInt("event_size", Bricks.find("event").sdef());
        setBackground(plate(this, back.color(), 0));
        for (int i = 0; i < getChildCount(); i++) style((TextView) getChildAt(i));
        requestLayout();
    }

    /** The background of a part under its own colour setting and {@code alpha} (this section's, the player's: issue 252 D16). */
    static FolderLook back(SharedPreferences p, String backgroundKey, int alpha, boolean systemDark) {
        return FolderLook.resolve(p.getInt(backgroundKey, FolderLook.DEFAULT_BACKGROUND), alpha, null,
                FolderLook.DEFAULT_BACKGROUND, EventList.DEFAULT_ALPHA, FolderLook.DEFAULT_COLUMNS, systemDark);
    }

    /** Its plate behind {@code v}: 12 dp corners, as the widgets on the Home (WidgetColumn); a 1 dp outline unless 0, as the app's frames. */
    static GradientDrawable plate(View v, int color, int outline) {
        float dp = v.getResources().getDisplayMetrics().density;
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(Math.round(12 * dp));
        if (outline != 0) bg.setStroke(Math.max(1, Math.round(dp)), outline);
        return bg;
    }

    /**
     * Reads the next events off the main thread and shows them (nothing when the section is off or Calendar not allowed);
     * a read asked for while one runs is repeated once it ends. Meanwhile it shows the process's last read for the same hidden
     * calendars, so it never starts empty when the Home already has them. {@code tap} opens the agenda; null where the section
     * is only drawn.
     */
    void update(SharedPreferences p, Runnable tap) {
        if (!p.getBoolean("event_preview", true) || !Agenda.allowed(c)) {
            again = false;
            apply(List.of(), tap);
            return;
        }
        Set<String> hidden = p.getStringSet("cal_hidden", Set.of());
        if (hidden.equals(lastHidden)) show(lastRead, tap);
        if (reading) { again = true; return; }
        reading = true;
        Outlook.CALENDAR.execute(() -> {
            if (c instanceof Activity a && a.isDestroyed()) return;
            List<Agenda.Event> next = Agenda.upcoming(c, EventList.DAYS, hidden);
            handler.post(() -> {
                lastRead = next;
                lastHidden = hidden;
                if (c instanceof Activity a && a.isDestroyed()) return;
                reading = false;
                if (again) { again = false; update(p, tap); }
                else if (p.getBoolean("event_preview", true) && Agenda.allowed(c)) apply(next, tap);
                else apply(List.of(), tap);
            });
        });
    }

    /** Whether something was shown yet (rows, or none to show). */
    boolean read() {
        return shown != null;
    }

    /** Shows a read; the tag (rows shown) and the new layout tell whoever waits that a read was applied. */
    private void apply(List<Agenda.Event> read, Runnable tap) {
        setTag(show(read, tap));
        requestLayout();
    }

    /** Shows at most {@link EventList#rows} of the events, and returns how many. Rows with the same texts are kept: a time tick rebuilds nothing. */
    private int show(List<Agenda.Event> read, Runnable tap) {
        long now = System.currentTimeMillis();
        SimpleDateFormat day = new SimpleDateFormat("EEE d", T.locale(c));
        List<CharSequence> texts = new ArrayList<>();
        List<String> descriptions = new ArrayList<>();
        for (int i = 0; i < EventList.rows(read.size()); i++) {
            Agenda.Event e = read.get(i);
            String when = when(e, now, day);
            SpannableString s = new SpannableString("● " + when + "  " + e.title);
            s.setSpan(new ForegroundColorSpan(e.color), 0, 1, 0);
            texts.add(s);
            descriptions.add(when + ", " + e.title);
        }
        String signature = texts + "|" + descriptions;
        if (!signature.equals(shown)) {
            shown = signature;
            removeAllViews();
            for (int i = 0; i < texts.size(); i++) {
                TextView t = new TextView(c);
                t.setId(R.id.home_event_row);
                t.setSingleLine();
                t.setEllipsize(TextUtils.TruncateAt.END);
                t.setMaxLines(1);
                t.setPaddingRelative(dp(8), dp(Bricks.TEXT_PAD), dp(8), dp(Bricks.TEXT_PAD));
                Ui.fixedLine(t);
                t.setText(texts.get(i));
                t.setContentDescription(descriptions.get(i));
                style(t);
                addView(t, new LayoutParams(-1, -2));
            }
            setVisibility(texts.isEmpty() ? GONE : VISIBLE);
        }
        setOnClickListener(tap == null ? null : v -> tap.run());
        setClickable(tap != null);
        return texts.size();
    }

    /** The words before a title: Now, Today, Tomorrow or the date, and the time unless it is all day or already on. */
    private String when(Agenda.Event e, long now, SimpleDateFormat day) {
        String label = EventList.label(e.allDay, e.begin, now);
        String date = label != null ? T.t(c, label) : Wx.daysBetween(now, e.begin) > 0 ? day.format(new Date(e.begin)) : null;
        if (e.allDay || "Now".equals(label)) return date;
        String time = Prefs.time(c, e.begin);
        return date == null ? time : date + " " + time;
    }

    /** A longer row shrinks to fit the section's fixed box, down to a readable size, then ends in "…" (issue 184, spec 7). */
    @Override
    protected void onMeasure(int w, int h) {
        if (MeasureSpec.getMode(w) == MeasureSpec.EXACTLY)
            for (int i = 0; i < getChildCount(); i++) Ui.fit(MeasureSpec.getSize(w), sizeSp, MIN_SP, (TextView) getChildAt(i));
        super.onMeasure(w, h);
    }

    private void style(TextView t) {
        t.setTextColor(textColor);
        t.setTypeface(face);
        t.setTextSize(sizeSp);
        t.setShadowLayer(shadow, 0, shadow == 0 ? 0 : dp(1), shadow == 0 ? 0 : 0x66000000);
    }
}
