package org.ganimede.launcher;

import org.ganimede.launcher.core.EventList;
import org.ganimede.launcher.core.FolderLook;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** The home's calendar section: one row per event, as high as {@link EventList#rows} rows, scrolling past that. */
final class EventSection extends ScrollView {
    private final LinearLayout rows;
    private final Ui ui;
    private int textColor, sizeSp = 15;
    private Typeface face = Typeface.DEFAULT;
    private float shadow;

    EventSection(Ui ui) {
        super(ui.a);
        this.ui = ui;
        setId(R.id.home_event_list);
        rows = new LinearLayout(ui.a);
        rows.setOrientation(LinearLayout.VERTICAL);
        addView(rows);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setVisibility(GONE);
    }

    /** The section's background as the home and its preview both draw it: colour and opacity from the shared keys. */
    static int background(SharedPreferences p, boolean systemDark) {
        return FolderLook.resolve(p.getInt(EventList.BACKGROUND_KEY, FolderLook.DEFAULT_BACKGROUND),
                p.getInt(EventList.ALPHA_KEY, EventList.DEFAULT_ALPHA), null,
                FolderLook.DEFAULT_BACKGROUND, EventList.DEFAULT_ALPHA, FolderLook.DEFAULT_COLUMNS, systemDark).color();
    }

    /** Text colour, face, shadow and size for every row, now and for rows made later. */
    void look(int color, Typeface face, boolean shadowed, int sp, int background) {
        textColor = color;
        this.face = face;
        shadow = shadowed ? ui.dp(5) : 0;
        sizeSp = sp;
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(background);
        bg.setCornerRadius(ui.dp(12));
        setBackground(bg);
        for (int i = 0; i < rows.getChildCount(); i++) style((TextView) rows.getChildAt(i));
        requestLayout();
    }

    /** Replaces the rows; the list scrolls back to its start. */
    void show(List<CharSequence> texts, List<String> descriptions, Runnable tap) {
        rows.removeAllViews();
        for (int i = 0; i < texts.size(); i++) {
            TextView t = new TextView(ui.a);
            t.setId(R.id.home_event_row);
            t.setSingleLine();
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPaddingRelative(ui.dp(8), ui.dp(4), ui.dp(8), ui.dp(4));
            t.setIncludeFontPadding(false);
            t.setText(texts.get(i));
            t.setContentDescription(descriptions.get(i));
            t.setOnClickListener(v -> tap.run());
            style(t);
            rows.addView(t, new LinearLayout.LayoutParams(-2, -2));
        }
        scrollTo(0, 0);
        setVisibility(texts.isEmpty() ? GONE : VISIBLE);
    }

    private void style(TextView t) {
        t.setTextColor(textColor);
        t.setTypeface(face);
        t.setTextSize(sizeSp);
        t.setShadowLayer(shadow, 0, shadow == 0 ? 0 : ui.dp(1), shadow == 0 ? 0 : 0x66000000);
    }

    /** The section ends with its third row; a shorter list ends with its last. */
    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        super.onMeasure(widthSpec, heightSpec);
        int shown = EventList.rows(rows.getChildCount()), cap = getPaddingTop() + getPaddingBottom();
        for (int i = 0; i < shown; i++) cap += rows.getChildAt(i).getMeasuredHeight();
        setMeasuredDimension(getMeasuredWidth(), Math.min(getMeasuredHeight(), cap));
    }
}
