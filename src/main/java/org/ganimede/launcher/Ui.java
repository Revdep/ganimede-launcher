package org.ganimede.launcher;

import org.ganimede.launcher.core.BadgeLook;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.UiPalette;
import org.ganimede.launcher.core.Fonts;
import org.ganimede.launcher.core.IconLook;
import org.ganimede.launcher.core.Safe;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

/** The home screen's look (read from settings on every refresh) and the small view helpers every part shares. */
final class Ui {
    final Activity a;
    final SharedPreferences prefs;
    int fg = Colors.WHITE, accent = Colors.ACCENT;
    Typeface face = Typeface.SANS_SERIF;
    IconLook look = IconLook.of(null, null, null, null);
    BadgeLook badge = BadgeLook.read(java.util.Map.of());
    /** Where the last touch on this screen began: a pop-up opens from the thing under it. */
    float touchX = -1, touchY = -1;
    boolean touchHasGesture; // the button or a row already owns this touch

    /** Clips a view round: the Ganimede button, the player's cover. */
    static final ViewOutlineProvider OVAL = new ViewOutlineProvider() {
        @Override public void getOutline(View v, Outline outline) { outline.setOval(0, 0, v.getWidth(), v.getHeight()); }
    };

    Ui(Activity a, SharedPreferences prefs) {
        this.a = a;
        this.prefs = prefs;
    }

    void read() {
        fg = darkText(prefs) ? Colors.INK : Colors.WHITE;
        accent = accent(prefs);
        face = font(a, prefs.getString("font", "sans-serif"));
        look = Icons.look(prefs);
        badge = BadgeLook.read(prefs.getAll());
    }

    /** Dark text chosen for a light wallpaper (shared by the home, the settings and their preview). */
    static boolean darkText(SharedPreferences p) {
        return "dark".equals(p.getString("text_color", "light"));
    }

    /** Whether the screen reads right to left (the badge then sits at the icon's top left). */
    static boolean rtl(Context c) {
        return c.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    static int accent(SharedPreferences p) {
        return p.getInt("accent", Colors.ACCENT);
    }

    /** Left-hand use mirrors the home (and its preview) against the locale's own direction; otherwise the locale's applies (inherited). */
    static int handDirection(SharedPreferences p, Context c) {
        if (!p.getBoolean("left_handed", false)) return View.LAYOUT_DIRECTION_INHERIT;
        return c.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL
                ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL;
    }

    /** The system's night mode is on. */
    boolean systemDark() {
        return night(a);
    }

    static boolean night(Context c) {
        return (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /** A context whose widgets (list rows, text fields) are drawn in the system theme, day or night, for the dialogs. */
    Context dialogContext() {
        return new android.view.ContextThemeWrapper(a, systemDark()
                ? android.R.style.Theme_DeviceDefault : android.R.style.Theme_DeviceDefault_Light);
    }

    /** The interface colours (sheets, dialogs, Settings, bubbles) for the system theme now. */
    UiPalette pal() {
        return UiPalette.of(systemDark());
    }

    /** The accent as text on the interface's ground. */
    int accentText() {
        return accentText(pal());
    }

    /** The accent as text on a ground whose colours are {@code p}. */
    int accentText(UiPalette p) {
        return p.text == Colors.WHITE ? Colors.onDark(accent) : Colors.onLight(accent);
    }

    /** The soft fill of {@code accent}: the ground of the tonal buttons, the chosen tiles and Customize's options button. */
    static int soft(int accent) {
        return Colors.alpha(accent, 0x33);
    }

    /** Light text on the wallpaper (the default), which gets a shadow; dark text gets none. */
    boolean light() {
        return fg == Colors.WHITE;
    }

    String tr(String en) {
        return T.t(a, en);
    }

    String f(String en, Object... args) {
        return T.f(a, en, args);
    }

    int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, a.getResources().getDisplayMetrics()));
    }

    /** A rounded fill (cards, tiles, buttons) with corners of `radiusDp`. */
    GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * a.getResources().getDisplayMetrics().density);
        return g;
    }

    float slop() {
        return ViewConfiguration.get(a).getScaledTouchSlop();
    }

    boolean haptics() {
        return prefs.getBoolean("haptics", true);
    }

    /** Says something to a screen reader. The one place to change when announceForAccessibility goes (deprecated from API 36). */
    static void announce(View v, CharSequence text) {
        v.announceForAccessibility(text);
    }

    /** Arms a long-press: the system's own tick (the view's haptic feedback) follows the "haptics" setting, not only ours. */
    void onLongPress(View v, View.OnLongClickListener l) {
        v.setHapticFeedbackEnabled(haptics());
        v.setOnLongClickListener(l);
    }

    /** The typeface a font choice names (the one place a font preference becomes a Typeface). */
    static Typeface font(Context c, String name) {
        return font(c, Fonts.face(name));
    }

    /** The typeface of a face: the system family, or the asset font Ganimede carries with the family as its fallback. */
    static Typeface font(Context c, Fonts.Face f) {
        if (f.asset() == null) return Typeface.create(f.family(), Typeface.NORMAL);
        // Builder caches by asset, axes and weight: refreshing the home does not read the file again
        return new Typeface.Builder(c.getAssets(), f.asset()).setFontVariationSettings(f.axes()).setWeight(f.weight())
                .setFallback(f.family()).build();
    }

    /** Text on the wallpaper, in the theme's colour and font. */
    TextView text(float sp, boolean bold) {
        return label(a, sp, bold, fg, face, light());
    }

    /** The same on any colour, font and light or dark wallpaper: the home's and the preview's. */
    static TextView label(Context c, float sp, boolean bold, int fg, Typeface face, boolean light) {
        TextView t = new TextView(c);
        t.setTextColor(fg);
        t.setTextSize(sp);
        t.setTypeface(Typeface.create(face, bold ? Typeface.BOLD : Typeface.NORMAL));
        if (light) t.setShadowLayer(5 * c.getResources().getDisplayMetrics().density, 0, c.getResources().getDisplayMetrics().density, 0x66000000);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** A plain label for dialogs (no wallpaper shadow). */
    TextView plain(float sp, boolean bold, int color) {
        TextView t = new TextView(a);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(Typeface.create(face, bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    /** The same at a font weight (500 medium, 600 semibold): the face's own from Android 9, before it bold from 600 on. */
    TextView plain(float sp, int weight, int color) {
        TextView t = plain(sp, false, color);
        t.setTypeface(face(weight));
        return t;
    }

    /** The home's font at a weight, as plain(sp, weight, color) draws it. */
    Typeface face(int weight) {
        return Build.VERSION.SDK_INT >= 28 ? Typeface.create(face, weight, false) : Typeface.create(face, weight >= 600 ? Typeface.BOLD : Typeface.NORMAL);
    }

    /** An app's icon (another profile's keeps its badge). */
    ImageView icon(Apps.Item it, int size, IconLook iconLook) {
        return icon(it.icon, it.fromPack, it, size, iconLook);
    }

    /** An icon that is no app's own: a picked one, a shortcut's. */
    ImageView icon(Drawable d, boolean fromPack, int size, IconLook iconLook) {
        return icon(d, fromPack, null, size, iconLook);
    }

    private ImageView icon(Drawable d, boolean fromPack, Apps.Item app, int size, IconLook iconLook) {
        ImageView icon = new ImageView(a);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Icons.apply(icon, d, fromPack, app, iconLook, fg, accent, size);
        return icon;
    }

    /** App-name sizes follow the "label size" setting (100% = the built-in size). */
    float labelSp(float base) {
        return base * prefs.getInt("label_scale", 100) / 100f;
    }

    /** A home-screen dialog: it grows out of what was touched and closes back onto it. */
    Ask ask() {
        return new Ask(this);
    }

    /** Asks `message` ("Cancel" / "Remove") before something is taken away, against an accidental touch. */
    void confirmRemove(String message, Runnable remove) {
        ask().setMessage(message).setNegativeButton(tr("Cancel"), null).setPositiveButton(tr("Remove"), (d, w) -> remove.run()).show();
    }

    /** A screen that closes its dialogs itself when it goes: no leaked window, and each dialog's OnDismiss runs. */
    interface Owner {
        void own(Dialog d);
    }

    /** The settings' dialogs, in the system's light or dark style; an Owner screen is told of each one. */
    static AlertDialog.Builder dialog(Context c) {
        return new AlertDialog.Builder(c, night(c) ? android.R.style.Theme_DeviceDefault_Dialog_Alert : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert) {
            @Override
            public AlertDialog create() {
                AlertDialog d = super.create();
                if (c instanceof Owner o) o.own(d);
                return d;
            }
        };
    }

    void open(Intent i) {
        start(a, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    static void appInfo(Context c) { start(c, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.getPackageName()))); }

    /** Starts a screen of another app, or says none can open it. */
    static void start(Context c, Intent i) {
        try {
            c.startActivity(i);
        } catch (RuntimeException e) {
            // not the exception itself: its message holds the whole Intent, data URI included
            Log.w("Ganimede", Safe.startFailure(i.getAction(), i.getComponent(), e));
            cantOpen(c);
        }
    }

    static void cantOpen(Context c) {
        toast(c, T.t(c, "No app can open this"), Toast.LENGTH_SHORT);
    }

    /** The one way a message is shown: from the application's context, so it also shows from a screen that just closed. */
    static void toast(Context c, String text, int length) {
        Toast.makeText(c.getApplicationContext(), text, length).show();
    }

    void toast(String s) { toast(a, s, Toast.LENGTH_SHORT); }

    /** A message with more to read. */
    void toastLong(String s) { toast(a, s, Toast.LENGTH_LONG); }

    /** Whether Ganimede's notification listener is switched on in Android. */
    static boolean notifAllowed(Context c) {
        ComponentName me = new ComponentName(c, NotifService.class);
        // Asked of the system itself where it can: the setting is written only after the listener is already unbound.
        if (Build.VERSION.SDK_INT >= 27) return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(me);
        String s = Settings.Secure.getString(c.getContentResolver(), "enabled_notification_listeners");
        return s != null && s.contains(me.flattenToString());
    }

    /** The notification-access explanation, then Android's screen; declined runs if the person does not go on (may be null). */
    static Dialog explainNotif(Activity a, Runnable declined) {
        return explainRestricted(a, "Notification access", T.t(a, "Turn on \"Ganimede\" on the next screen."),
                Build.VERSION.SDK_INT >= 30
                        ? new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(a, NotifService.class).flattenToString())
                        : new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), declined);
    }

    /** The Accessibility (Quick Lock and button actions) explanation, then Android's screen. */
    static Dialog explainLock(Activity a, Runnable declined) {
        // the label as Android's Accessibility screen shows it: in the system language, which may differ from Ganimede's
        return explainRestricted(a, "Quick Lock", T.f(a, "Turn on \"%s\" in Accessibility.", a.getString(R.string.lock_service_label)) + " " + T.t(a, SettingsPerms.LOCK_WHY),
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), declined);
    }

    /**
     * Notification access and Accessibility are "restricted settings" on Android 13+ for apps installed from a file:
     * their switch stays grey until the person allows it in App info. This says how, then opens the right screen.
     * Cancel, App info or a dismissed dialog run declined (may be null): the caller puts its switch back off.
     */
    private static Dialog explainRestricted(Activity a, String what, String message, Intent target, Runnable declined) {
        boolean[] opened = {false};
        Ui ui = new Ui(a, Prefs.of(a));
        ui.read();
        Dialog explanation = ui.ask()
                .setTitle(T.t(a, what))
                .setMessage(message + "\n\n" + T.t(a, "1. Open and turn it on.\n2. If Android blocks it, press OK.\n"
                        + "3. App info → ⋮ (top right) → \"Allow restricted settings\".\n4. Come back and turn it on again.\n"
                        + "Android asks this for every app installed from a file instead of a store."))
                .setPositiveButton(T.t(a, "Open"), (d, w) -> {
                    opened[0] = true;
                    try {
                        a.startActivity(target);
                    } catch (Exception e) {
                        if (Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS.equals(target.getAction()))
                            start(a, new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
                        else appInfo(a);
                    }
                })
                .setNeutralButton(T.t(a, "App info"), (d, w) -> appInfo(a))
                .setNegativeButton(T.t(a, "Cancel"), null)
                .create();
        if (a instanceof Owner o) o.own(explanation);
        explanation.setOnDismissListener(d -> {
            if (!opened[0] && declined != null) declined.run();
        });
        explanation.show();
        return explanation;
    }

    void settings() {
        a.startActivity(new Intent(a, SettingsActivity.class));
    }

    /** Settings on {@code page}, its row {@code flash} (a view id) in view and flashing (issue 237); Back is the Home. */
    void settings(Page page, int flash) {
        a.startActivity(new Intent(a, SettingsActivity.class).putExtra("page", page.name()).putExtra("flash", flash));
    }

    /**
     * A line of text as MagnetFrame's boxes measure it: the face's own height in whole pixels, with no font padding, and
     * no taller line for a glyph drawn from a fallback font (● or an emoji): a fixed box never makes it scroll (spec 184 point 7).
     */
    static void fixedLine(TextView t) {
        t.setIncludeFontPadding(false);
        if (Build.VERSION.SDK_INT >= 28) t.setFallbackLineSpacing(false);
    }

    /**
     * One-line texts side by side in a fixed width: from {@code maxSp} they go down together 1 sp at a time while they
     * do not fit, never under {@code minSp}; past that their ellipsis ends them. Issue 184: the Home's parts are fixed boxes.
     */
    static void fit(int widthPx, float maxSp, float minSp, android.widget.TextView... texts) {
        android.util.DisplayMetrics m = texts[0].getResources().getDisplayMetrics();
        float sp = maxSp;
        android.text.TextPaint paint = new android.text.TextPaint(texts[0].getPaint());
        while (sp > minSp) { // in px as setTextSize makes them (the font scale may not be linear)
            paint.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, m));
            float need = 0;
            for (android.widget.TextView t : texts)
                if (t.getVisibility() != android.view.View.GONE)
                    need += paint.measureText(t.getText(), 0, t.getText().length()) + t.getPaddingLeft() + t.getPaddingRight();
            if (need <= widthPx) break;
            sp--;
        }
        float px = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, m);
        for (android.widget.TextView t : texts) if (t.getTextSize() != px) t.setTextSize(sp);
    }
}
