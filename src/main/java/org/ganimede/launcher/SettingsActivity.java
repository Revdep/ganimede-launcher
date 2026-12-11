package org.ganimede.launcher;

import org.ganimede.launcher.core.Bricks;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.History;
import org.ganimede.launcher.core.SettingsOpen;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings: a home page with a live preview of the home screen and one card per category, each opening its own
 * page in this same activity (Back goes up one level). Built in code; every text goes through T (Italian in ItSettings).
 */
public class SettingsActivity extends Activity implements Ui.Owner {

    private SettingsKit kit;
    private SettingsPerms perms;
    private SettingsLook look;
    private final ArrayDeque<Page> stack = new ArrayDeque<>();
    private final Bundle scrolls = new Bundle(); // page → scroll y, saved as is when Android rebuilds the screen
    private String shown = "";
    private int flash; // the view id of the row the page opened on flashes once it is drawn (issue 237); 0: none
    private FrameLayout slot;
    private ScrollView sv;
    private LinearLayout wizBar, topBar;
    private TextView title, back, wizPrev, wizNext;
    private SettingsPreview preview;
    private SettingsWizard wizard;
    private SettingsBricks bricks;
    private SettingsPages pages;
    private SettingsBadge badge;
    private final List<Dialog> dialogs = new ArrayList<>(); // the ones open now, closed with this screen

    /** What goes on to the screen Android builds in place of this one, as a ViewModel would: a file job, the undo steps. */
    private record Kept(Object job, History<Map<String, Object>> undo) {}

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences p = Prefs.of(this);
        kit = new SettingsKit(this, p, this::render, this::open, () -> { if (preview.isAttachedToWindow()) preview.refresh(); }); // a page without the preview leaves it detached
        perms = new SettingsPerms(kit);
        SettingsSamples samples = new SettingsSamples(kit);
        pages = new SettingsPages(kit, perms, () -> { start(Page.W_LANG); render(); },
                this::restored, () -> look.askPack());
        look = new SettingsLook(kit, perms, samples, pages::pickButtonIcon, pages::backupThenAsk, () -> preview.home.keepClockPlace());
        wizard = new SettingsWizard(kit, perms, look, pages);
        badge = new SettingsBadge(kit);
        Kept kept = (Kept) getLastNonConfigurationInstance();
        if (kept != null) pages.adopt(kept.job); // a file job the screen before this one started
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | (Ui.night(this) ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));

        LinearLayout root = new LinearLayout(this) {
            @Override
            protected void onMeasure(int w, int h) {
                super.onMeasure(w, h);
                if (slot.findViewById(R.id.settings_preview) == null || kit.pinned.getVisibility() == GONE) return;
                // The controls pinned under the preview stay whole (spec 184, a 360 dp phone at the largest font), and so
                // do the rows under them (spec 248: the button page's switch): the preview gives them what they lack,
                // measured at their full height (the scroll view measures its box unbounded), and takes back what the page leaves.
                int got = kit.pinned.getMeasuredHeight();
                kit.pinned.measure(MeasureSpec.makeMeasureSpec(kit.pinned.getMeasuredWidth(), MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
                int free = Bricks.scrollFree(sv.getMeasuredHeight(), kit.box.getMeasuredHeight(), kit.box.getChildCount());
                if (preview.makeRoom(free, kit.pinned.getMeasuredHeight() - got)) super.onMeasure(w, h);
            }
        };
        root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = topBar = new LinearLayout(this);
        top.setId(R.id.settings_top_bar);
        top.setGravity(Gravity.CENTER_VERTICAL);
        back = new TextView(this);
        back.setText("←");
        back.setTextSize(24);
        back.setTextColor(kit.ui.pal().text);
        back.setGravity(Gravity.CENTER);
        back.setBackground(new RippleDrawable(ColorStateList.valueOf(kit.ui.pal().ripple), null, SettingsKit.oval(Colors.WHITE)));
        back.setOnClickListener(v -> onBackPressed());
        top.addView(back, new LinearLayout.LayoutParams(kit.ui.dp(48), kit.ui.dp(48)));
        title = kit.text("", 28, kit.ui.pal().text);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setId(R.id.settings_title);
        title.setPadding(kit.ui.dp(8), 0, 0, 0);
        // One line always: the bar keeps its height when "Undo" appears; a long title shrinks instead of wrapping.
        title.setMaxLines(1);
        title.setAutoSizeTextTypeUniformWithConfiguration(14, 28, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView undo = kit.pill("", () -> bricks.undo());
        undo.setId(R.id.settings_undo);
        top.addView(undo);
        TextView reset = kit.pill("", () -> bricks.reset());
        reset.setId(R.id.settings_reset);
        top.addView(reset);
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        slot = new FrameLayout(this); // the preview sits here, over the bare wallpaper
        root.addView(slot, new LinearLayout.LayoutParams(-1, -2));
        root.addView(kit.pinned, new LinearLayout.LayoutParams(-1, -2));

        sv = new ScrollView(this);
        sv.setClipToPadding(false);
        kit.box.setOrientation(LinearLayout.VERTICAL);
        sv.addView(kit.box);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        sv.getViewTreeObserver().addOnPreDrawListener(this::fitFavourites);
        sv.getViewTreeObserver().addOnGlobalLayoutListener(this::stickSearch);
        sv.setOnScrollChangeListener((v, x, y, oldX, oldY) -> stickSearch()); // in the scroll itself: a fling moves the bar in the same frame

        // Setup wizard: a fixed bar with Back and a big Next.
        wizBar = new LinearLayout(this);
        wizBar.setGravity(Gravity.CENTER_VERTICAL);
        wizBar.setBackgroundColor(kit.ui.pal().sheet);
        wizPrev = kit.text("", 16, kit.ui.pal().subText);
        wizPrev.setGravity(Gravity.CENTER);
        wizPrev.setMinWidth(kit.ui.dp(88));
        wizPrev.setMinHeight(kit.ui.dp(48));
        wizPrev.setOnClickListener(v -> onBackPressed());
        wizBar.addView(wizPrev);
        wizBar.addView(new View(this), new LinearLayout.LayoutParams(0, 0, 1)); // pushes Next to the right
        wizNext = kit.text("", 16, Colors.on(kit.ui.accent));
        wizNext.setId(R.id.wizard_next);
        wizNext.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        wizNext.setGravity(Gravity.CENTER);
        wizNext.setPadding(kit.ui.dp(28), 0, kit.ui.dp(28), 0);
        wizNext.setMinHeight(kit.ui.dp(52));
        wizNext.setOnClickListener(v -> wizard.next(stack.size() == 1 && stack.peek() == Page.W_HOME ? Page.W_DONE : stack.peek()));
        wizBar.addView(wizNext);
        wizBar.setVisibility(View.GONE);
        root.addView(wizBar, new LinearLayout.LayoutParams(-1, -2));

        root.setOnApplyWindowInsetsListener((v, in) -> {
            // Reserve a real viewport: ScrollView can scroll controls into its padding, under system gestures; edge to edge
            // the window is not resized for the keyboard, so its room comes off the bottom too.
            if (Build.VERSION.SDK_INT >= 30) {
                Insets safe = Insets.max(in.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()),
                        Insets.max(in.getInsets(WindowInsets.Type.mandatorySystemGestures()), in.getInsets(WindowInsets.Type.ime())));
                root.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            } else root.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(), in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            top.setPadding(kit.ui.dp(8), kit.ui.dp(8), kit.ui.dp(16), kit.ui.dp(8));
            wizBar.setPadding(kit.ui.dp(12), kit.ui.dp(10), kit.ui.dp(16), kit.ui.dp(10));
            return in;
        });
        setContentView(root);
        android.util.Log.i("Ganimede", "window blurs drawn: " + WindowBlur.enabled(getWindow()) + ", sdk " + Build.VERSION.SDK_INT); // issue 213: read on a phone that shows none
        WindowBlur.follow(getWindow(), this::render); // the blur controls and the preview's blur follow the system's switch (issue 203)

        preview = new SettingsPreview(this);
        preview.edit.onPicked = this::pick;
        preview.onButton = () -> {
            if (Bricks.openButtonFromPreview(stack.peek().step(), stack.peek() == Page.BUTTON)) open(Page.BUTTON);
        };
        bricks = new SettingsBricks(kit, pages, look, samples, preview, undo, reset);
        if (kept != null) bricks.adopt(kept.undo);
        if (b == null) {
            start(getIntent().getBooleanExtra("wizard", false) ? Page.W_LANG : page(getIntent()));
            flash = flash(getIntent());
        }
        else { // rebuilt by Android (rotation): back where it was
            for (String page : b.getStringArray("stack")) stack.addLast(Page.valueOf(page));
            scrolls.putAll(b.getBundle("scrolls"));
            bricks.pick(b.getString("brick", Brick.SCREEN));
            pages.reopen(b); // the dialog turned with the screen
            look.reopen(b);
            badge.reopen(b);
            perms.reopen(b);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putStringArray("stack", stack.stream().map(Page::name).toArray(String[]::new));
        scrolls.putInt(shown, sv.getScrollY());
        out.putBundle("scrolls", scrolls);
        out.putString("brick", bricks.picked());
        pages.save(out);
        look.save(out);
        badge.save(out);
        perms.save(out);
    }

    /** Android rebuilds this screen (rotation): a running file job and the undo steps go on to the new one. */
    @Override
    public Object onRetainNonConfigurationInstance() { return new Kept(pages.running(), bricks.history()); }

    @Override
    public void own(Dialog d) {
        dialogs.removeIf(o -> !o.isShowing());
        dialogs.add(d);
    }

    @Override
    protected void onDestroy() {
        bricks.stop(); // first: a switch a dialog puts back off below is no undo step
        pages.stop();
        boolean turning = isChangingConfigurations();
        for (Dialog d : dialogs) {
            // A rebuild (rotation) is not the person's answer: no OnDismiss, and save() opened it again on the new screen.
            // Any other end runs it, so a guarded switch is never left on without access.
            if (turning) d.setOnDismissListener(null);
            if (d.isShowing()) {
                if (d instanceof Motion motion) motion.dismissNow();
                else d.dismiss();
            }
        }
        super.onDestroy();
    }

    /**
     * A brick was touched in the preview: show its controls, back on the home-screen page when it lies under this one
     * (the button's page opened from it), else opening it.
     */
    private void pick(String brick) {
        bricks.pick(brick);
        if (!stack.contains(Page.HOMESCREEN)) { open(Page.HOMESCREEN); return; }
        while (stack.peek() != Page.HOMESCREEN) scrolls.remove(stack.pop().name());
        render();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        // Already in the wizard (e.g. Android recreated the home screen after "set as default"): carry on, don't restart.
        if (!stack.isEmpty() && stack.peek().step() >= 0) return;
        if (i.getBooleanExtra("wizard", false)) start(Page.W_LANG); // onResume, next, shows it
        else { // opened anew from the launcher: the first page (or the one it names), and Customize on the whole screen
            start(page(i));
            flash = flash(i);
            bricks.pick(Brick.SCREEN);
            scrolls.clear();
            shown = "";
        }
    }

    /**
     * A restore ended on the page showing now. On a wizard step it is the whole setup: ask only for the home app if
     * Ganimede is not it yet (a wizard that starts at W_HOME ends after that step), else leave for the home screen.
     */
    private void restored() {
        if (stack.peek().step() < 0) render();
        else if (perms.isHome()) wizard.next(Page.W_DONE);
        else { start(Page.W_HOME); render(); }
    }

    /**
     * The settings page an intent names ("page", issue 237: a Page's name; SettingsOpen.page); none, no settings page, or an
     * intent Recents relaunches (with the extras it first came with): the first page.
     */
    private static Page page(Intent i) {
        Map<String, Integer> steps = new HashMap<>();
        for (Page p : Page.values()) steps.put(p.name(), p.step());
        return Page.valueOf(SettingsOpen.page(fromRecents(i) ? null : i.getStringExtra("page"), steps, Page.HOME.name()));
    }

    /** The view id of the row an intent asks to flash ("flash", issue 237); 0: none, nor when Recents relaunches it. */
    private static int flash(Intent i) {
        return fromRecents(i) ? 0 : i.getIntExtra("flash", 0);
    }

    private static boolean fromRecents(Intent i) {
        return (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0;
    }

    /** First run (or "Run setup again") opens the wizard; otherwise the settings home. */
    private void start(Page first) {
        stack.clear();
        stack.push(first);
    }

    /** Whether Settings are on screen: the Home coming back while they are comes back from them (issue 256). */
    static boolean onScreen;

    @Override
    protected void onStart() {
        super.onStart();
        onScreen = true;
    }

    @Override
    protected void onStop() {
        onScreen = false;
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        badge.resume();
        render(); // permissions may have changed while away
    }

    @Override
    public void onBackPressed() {
        if (stack.size() > 1) {
            scrolls.remove(stack.pop().name());
            render();
            Anim.enter(kit.box, -kit.ui.dp(24), 0, 0); // back from the side it was left on
        } else {
            super.onBackPressed();
        }
    }

    private void open(Page page) {
        scrolls.putInt(shown, sv.getScrollY());
        stack.push(page);
        render();
        Anim.enter(kit.box, kit.ui.dp(24), 0, 0);
    }

    /** Rebuilds the current page (and the preview) in the current language, keeping the scroll position. */
    private void render() {
        Page page = stack.peek();
        String view = page == Page.HOMESCREEN ? page + bricks.picked() : page.name(); // another brick's controls start at their top
        int y = view.equals(shown) ? sv.getScrollY() : scrolls.getInt(view, 0);
        shown = view;
        kit.ui.read();
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(sv.getWindowToken(), 0); // the favourites search goes
        kit.box.removeAllViews();
        int step = page.step();
        boolean wiz = step >= 0;
        back.setVisibility(stack.size() > 1 && !wiz ? View.VISIBLE : View.GONE);
        wizBar.setVisibility(wiz ? View.VISIBLE : View.GONE);
        boolean canBack = step > 0 && stack.size() > 1; // a wizard started at W_HOME by a restore has no step behind it
        wizPrev.setText(canBack ? kit.ui.tr("Back") : "");
        wizPrev.setEnabled(canBack);
        wizPrev.setVisibility(canBack ? View.VISIBLE : View.INVISIBLE); // keeps its place, not reachable by focus
        wizNext.setText(kit.ui.tr(page == Page.W_DONE ? "Start" : "Next"));
        wizNext.setTextColor(Colors.on(kit.ui.accent));
        wizNext.setBackground(new RippleDrawable(ColorStateList.valueOf(kit.ui.pal().ripple), kit.ui.round(kit.ui.accent, 26), null));
        // The wizard is a full-screen flow of its own: no settings header, a deep scrim so text reads on any wallpaper.
        topBar.setVisibility(wiz ? View.GONE : View.VISIBLE);
        // Both editors stand on the sheet's solid ground; the other pages on the veil over the wallpaper.
        boolean editor = page == Page.HOMESCREEN || page == Page.BUTTON;
        int ground = editor ? kit.ui.pal().sheet : kit.ui.pal().scrim;
        topBar.setBackgroundColor(ground);
        kit.pinned.setBackgroundColor(ground); // stays in view under the preview while the page scrolls
        slot.setBackgroundColor(editor ? ground : Color.TRANSPARENT);
        sv.setBackground(wiz ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{Colors.alpha(kit.ui.pal().sheet, 0xF0), kit.ui.pal().sheet}) : new ColorDrawable(ground));
        int side = kit.ui.dp(wiz ? 20 : 16), top = kit.ui.dp(!wiz ? 12 : page.preview ? 16 : 20);
        kit.box.setPadding(side, top, side, kit.ui.dp(24));
        back.setContentDescription(kit.ui.tr("Back"));
        bricks.track(editor || page == Page.THEMES, page == Page.HOMESCREEN); // shared Undo, Reset only on Customize
        title.setText(kit.ui.tr(page.title));
        slot.removeAllViews();
        kit.pinned.removeAllViews();
        if (page.preview) {
            int screen = getResources().getDisplayMetrics().heightPixels;
            // At most half the screen, less where the controls need the room: the settings get the rest.
            preview.setHeight(editor ? customizeHeight() : wiz ? screen * 2 / 5 : screen / 2 - kit.ui.dp(16));
            // The preview is the way in: touch a brick on any settings page to open its controls, move it on its page.
            // The wizard keeps its own flow: a touch there never leaves it.
            preview.edit.mode = page == Page.BUTTON ? BrickOverlay.BUTTON : page == Page.HOMESCREEN ? BrickOverlay.EDIT : wiz ? BrickOverlay.OFF : BrickOverlay.PICK;
            preview.refresh();
            if (preview.getParent() != null) ((android.view.ViewGroup) preview.getParent()).removeView(preview);
            if (page == Page.HOME || page == Page.W_FAVS) kit.box.addView(preview, new LinearLayout.LayoutParams(-1, -2)); // scrolls away
            else if (editor) { // on the left, in a row: the controls' column (SettingsBricks) joins it on the right
                LinearLayout row = new LinearLayout(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.setMarginStart(kit.ui.dp(16));
                row.addView(preview, lp);
                slot.addView(row, new FrameLayout.LayoutParams(-1, -2));
            } else slot.addView(preview, new FrameLayout.LayoutParams(-1, -2));
        }
        slot.setVisibility(slot.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        slot.setPadding(0, wiz ? kit.ui.dp(8) : 0, 0, 0);
        switch (page) {
            case HOME -> pages.home();
            case HOMESCREEN -> bricks.page();
            case THEMES -> look.themes();
            case BUTTON -> bricks.button();
            case WIDGETS -> pages.widgets();
            case WEATHER -> pages.weather();
            case CALENDAR -> pages.calendar();
            case SEARCH -> pages.search();
            case SHORTCUTS -> pages.shortcuts();
            case GESTURES -> pages.gestures();
            case NOTIFICATIONS -> pages.notifications();
            case BADGE_LOOK -> badge.page();
            case BAND -> badge.band();
            case WELLBEING -> pages.wellbeing();
            case PRIVACY -> pages.privacy();
            case HIDDEN -> pages.hidden();
            case BACKUP -> pages.backup();
            case LANGUAGE -> pages.language();
            case ABOUT -> pages.about();
            case W_LANG, W_HOME, W_CUSTOM, W_FAVS, W_ICONS, W_FONT, W_CLOCK, W_BUTTON, W_DONE -> wizard.page(page);
        }
        kit.pinned.setVisibility(kit.pinned.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        sv.scrollTo(0, y);
        SettingsKit.afterLayout(sv, () -> sv.scrollTo(0, y));
        View row = flash == 0 ? null : kit.box.findViewById(flash);
        flash = 0;
        if (row != null) SettingsKit.afterLayout(sv, () -> kit.flash(row));
    }

    /**
     * The wizard's favourites step (issue 188), before each frame: the list gets 2/5 of the screen from the preview above
     * it (spec 1) and is never shorter than the screen under its search bar, so the bar can always reach the top (spec 2).
     * False, and laid out again first, when a height changed.
     */
    private boolean fitFavourites() {
        View list = stack.peek() == Page.W_FAVS ? kit.box.findViewById(R.id.wizard_fav_list) : null;
        if (list == null) return true;
        int min = Bricks.listLeast(sv.getHeight(), ((View) kit.box.findViewById(R.id.wizard_fav_search).getParent()).getHeight());
        boolean grown = list.getMinimumHeight() != min;
        if (grown) list.setMinimumHeight(min); // it lays out again: only on a change, not at every frame
        boolean resized = preview.makeRoomForList(sv.getHeight() - list.getTop());
        return !grown && !resized;
    }

    /** The favourites step's search bar stays on top of the page while it scrolls (spec 2), after each scroll and layout. */
    private void stickSearch() {
        View search = stack.peek() == Page.W_FAVS ? kit.box.findViewById(R.id.wizard_fav_search) : null;
        if (search == null) return;
        View bar = (View) search.getParent();
        int stuck = Bricks.searchShift(sv.getScrollY(), bar.getTop());
        bar.setTranslationY(stuck);
        bar.setTranslationZ(stuck > 0 ? kit.ui.dp(2) : 0); // drawn and touched over the rows passing under it
    }

    /** Customize's preview height (px) in this window (Bricks.customizeHeight). */
    private int customizeHeight() {
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        return Bricks.customizeHeight(getWindow().getDecorView().getWidth(), m.widthPixels, m.heightPixels, m.density);
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] names, int[] res) {
        if (req != SettingsPerms.REQ_PERM) return;
        perms.result(names, res);
        render();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == SettingsPerms.REQ_HOME) perms.homeResult(res); // onResume, next, shows the page again
        else pages.fileResult(req, res, data);
    }
}
