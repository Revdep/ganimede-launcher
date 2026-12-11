package org.ganimede.launcher;

import org.ganimede.launcher.Apps.Item;
import org.ganimede.launcher.core.Badge;
import org.ganimede.launcher.core.Colors;
import org.ganimede.launcher.core.FolderLook;
import org.ganimede.launcher.core.Gestures;
import org.ganimede.launcher.core.Inbox;
import org.ganimede.launcher.core.Morph;
import org.ganimede.launcher.core.Safe;
import org.ganimede.launcher.core.UiPalette;

import android.app.ActivityOptions;
import android.app.Dialog;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.Person;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Parcelable;
import android.service.notification.StatusBarNotification;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

/** Notifications on the home screen: the bubble under an app's name, the pop-up of all of them, one opened whole. */
final class Notices {
    private final Ui ui;
    private final Apps apps;
    private final View root;
    private final BiConsumer<Item, View> launch;
    private final VoicePlayer voice;
    private static final int BIND_WAIT_MS = 2000, BIND_STEP_MS = 100;
    /** Waiting for the listener to bind (right after the grant or a cold start); cleared by pause(), which comes before any destroy. */
    private Runnable binding;

    Notices(Ui ui, Apps apps, View root, BiConsumer<Item, View> launch) {
        this.ui = ui;
        this.apps = apps;
        this.root = root;
        this.launch = launch;
        voice = new VoicePlayer(ui);
    }

    /** A notification was re-posted: the open pop-up, message and bubbles show its voice notes as they are now. */
    void renew() {
        voice.renew(NotifService.all());
    }

    /** The home is leaving the screen: a voice note stops and its copy is deleted. */
    void pause() {
        voice.stop();
        if (binding != null) root.removeCallbacks(binding); // also on destroy: no tick reaches a closed screen
        binding = null;
    }

    /**
     * The newest notification under an app's name: a small rounded bubble with the sender in bold and the message on
     * a second line, so it reads as one clear message instead of a run-on line. Tapping it opens the message.
     */
    View bubble(StatusBarNotification sbn, Item it, int count, int accent) {
        Safe.Shown shown = text(sbn, apps.label(it), NotifService.safeText(sbn.getNotification().extras, "android.text"), null);
        CharSequence title = shown.title(), body = shown.body();
        LinearLayout bubble = new LinearLayout(ui.a);
        bubble.setId(R.id.home_notice_row);
        bubble.setOrientation(LinearLayout.VERTICAL);
        bubble.setPaddingRelative(ui.dp(12), ui.dp(7), ui.dp(12), ui.dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ui.pal().card);
        bg.setCornerRadius(ui.dp(14));
        bg.setStroke(Math.max(1, ui.dp(1)), Colors.alpha(accent, 0x55));
        bubble.setBackground(new RippleDrawable(ColorStateList.valueOf(ui.pal().ripple), bg, null));
        LinearLayout head = new LinearLayout(ui.a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView who = ui.plain(13, true, ui.pal().text);
        who.setId(R.id.home_notice_title);
        who.setSingleLine(true);
        who.setEllipsize(TextUtils.TruncateAt.END);
        who.setText(title == null ? apps.label(it) : title);
        head.addView(who, new LinearLayout.LayoutParams(0, -2, 1));
        TextView when = ui.plain(11, false, ui.pal().subText);
        when.setText((count > 1 ? "+" + (count - 1) + " · " : "") + ago(sbn.getPostTime()));
        when.setPaddingRelative(ui.dp(8), 0, 0, 0);
        head.addView(when);
        bubble.addView(head);
        if (body != null && body.length() > 0) {
            TextView msg = ui.plain(13, false, ui.pal().subText);
            msg.setMaxLines(2);
            msg.setEllipsize(TextUtils.TruncateAt.END);
            msg.setText(body);
            msg.setPaddingRelative(0, ui.dp(2), 0, 0);
            bubble.addView(msg);
        }
        voice.addRows(sbn, bubble, ui.pal());
        // Tap or swipe: a scrollable preview of this app's messages; tapping one there opens it.
        List<String> own = List.of(it.notifGroup);
        bubble.setOnClickListener(v -> show(own));
        //noinspection ClickableViewAccessibility: the swipe opens what the click opens
        bubble.setOnTouchListener(swipeOpens(own));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = ui.dp(5);
        bubble.setLayoutParams(lp);
        return bubble;
    }

    /**
     * On Home, slide right for notifications; left opens widgets. Elsewhere the swipe follows handedness.
     * the view follows the finger a little and springs back. A touch listener runs before the view's own click
     * handling, so a clickable view keeps its tap.
     */
    View.OnTouchListener swipeOpens(Collection<String> groups) {
        float slop = ui.slop();
        float[] down = new float[2];
        boolean[] fired = new boolean[1];
        boolean[] mirrored = new boolean[1];
        //noinspection ClickableViewAccessibility: a swipe; taps fall through to the view's own click
        return (v, e) -> {
            float dx = e.getRawX() - down[0], dy = e.getRawY() - down[1];
            if (mirrored[0]) dx = -dx;
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    mirrored[0] = ui.prefs.getBoolean("left_handed", false);
                    for (android.view.ViewParent p = v.getParent(); p instanceof View; p = p.getParent())
                        if (((View) p).getId() == R.id.home_screen) { mirrored[0] = false; break; }
                    down[0] = e.getRawX();
                    down[1] = e.getRawY();
                    fired[0] = false;
                    return false;
                case MotionEvent.ACTION_MOVE:
                    if (fired[0] || dx <= 0 || !Gestures.startsDrag(dx, dy * 2, slop)) return false; // a clearly sideways swipe, forwards only
                    ui.touchHasGesture = true;
                    v.cancelLongPress();
                    v.setPressed(false);
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                    v.animate().cancel(); // a snap-back still running must not fight the finger
                    v.setAlpha(1);
                    v.setTranslationY(0);
                    v.setTranslationX(Math.min(dx, ui.dp(48)) * (mirrored[0] ? -1 : 1));
                    if (dx > ui.dp(56)) {
                        fired[0] = true;
                        Anim.to(v, Morph.SNAP_MS).translationX(0).start();
                        show(groups);
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (v.getTranslationX() != 0) { Anim.to(v, Morph.SNAP_MS).translationX(0).start(); return true; }
                    return fired[0];
            }
            return false;
        };
    }

    /** TalkBack moves the focus with a swipe: the pop-up is also an action of the row while it has notifications (its badge's count). */
    void accessibleOpens(View row, Collection<String> groups) {
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (Badge.sum(groups, NotifService::count) > 0)
                    info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.action_notifications, ui.tr("Notifications")));
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action != R.id.action_notifications) return super.performAccessibilityAction(host, action, args);
                show(groups);
                return true;
            }
        });
    }

    /**
     * Access is on but the listener has not bound yet: the bind usually lands within moments, so wait for it (main thread, not
     * blocking) and open the pop-up then; only if it never comes, say how to bind it again. pause() cancels the wait, so a tick
     * runs only while the home is resumed (hasWindowFocus is false just after a sheet closes, which dropped a pop-up before: 091).
     */
    private void awaitBind(Collection<String> groups, int leftMs) {
        binding = () -> {
            binding = null;
            if (ui.a.isDestroyed()) return;
            if (NotifService.link.connected()) show(groups);
            else if (leftMs > 0) awaitBind(groups, leftMs - BIND_STEP_MS);
            else {
                // Access on but never bound: only switching it off and on binds it again (requestRebind cannot)
                ui.toast(ui.tr("Notifications disconnected: turn notification access off and on again for Ganimede"));
                ui.settings();
            }
        };
        root.postDelayed(binding, BIND_STEP_MS);
    }

    /**
     * All notifications (groups null) or those of the given groups (an app's, a folder's apps'), grouped by app: a header with
     * the app's own icon and name, then its messages as joined tiles (2F, issue 268), each with its title, text, how long ago and
     * its own dismiss button. Its ground, opacity and text size are Settings › Notifiche's.
     */
    void show(Collection<String> groups) {
        if (!NotifService.link.connected()) {
            if (binding != null) return; // already waiting for this tap's bind
            if (Ui.notifAllowed(ui.a)) awaitBind(groups, BIND_WAIT_MS);
            else {
                ui.toast(ui.tr("Allow notification access in settings first"));
                ui.settings();
            }
            return;
        }
        List<StatusBarNotification> all = Inbox.within(NotifService.all(), s -> NotifService.group(s.getPackageName(), s.getUser()), groups);
        int ground = ground(false);
        UiPalette p = Inbox.palette(ground);
        LinearLayout box = Sheets.box(ui, null); // rounded on top, with the grip, as every menu from the bottom
        box.setId(R.id.notification_panel);
        ((GradientDrawable) box.getBackground()).setColor(ground);
        ((GradientDrawable) box.findViewById(R.id.menu_sheet_grip).getBackground()).setColor(p.handle);
        Dialog[] dlg = new Dialog[1];

        LinearLayout head = new LinearLayout(ui.a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = label(20, 600, p.text);
        title.setId(R.id.notification_title);
        title.setPaddingRelative(ui.dp(4), 0, ui.dp(8), 0);
        head.addView(title);
        TextView count = label(15, 500, p.subText);
        count.setId(R.id.notification_count);
        head.addView(count, new LinearLayout.LayoutParams(0, -2, 1));
        TextView clear = label(14, 500, p.subText);
        clear.setId(R.id.notification_clear_all);
        clear.setText(ui.tr("Clear all"));
        clear.setGravity(Gravity.CENTER);
        clear.setMinHeight(ui.dp(48));
        clear.setPaddingRelative(ui.dp(14), 0, ui.dp(4), 0);
        clear.setOnClickListener(v -> { // only what the panel shows: an app's or a folder's panel leaves the others (254)
            NotifService.clear(groups == null ? null : all);
            dlg[0].dismiss();
        });
        head.addView(clear);
        box.addView(head);
        IntConsumer counted = n -> {
            title.setText(ui.tr(n == 0 ? "No notifications" : "Notifications"));
            count.setText(n == 0 ? "" : String.valueOf(n));
            clear.setVisibility(n == 0 ? View.GONE : View.VISIBLE);
        };
        counted.accept(all.size());

        int[] remaining = {all.size()};
        String lastPkg = null, lastName = null;
        LinearLayout group = null;
        for (StatusBarNotification s : all) {
            String grp = NotifService.group(s.getPackageName(), s.getUser());
            Item it = apps.byGroup(grp);
            if (!grp.equals(lastPkg)) {
                if (group != null) tiles(group, p);
                lastPkg = grp;
                lastName = it == null ? Apps.appName(ui.a, s.getPackageName()) : apps.label(it); // once per group, not per message
                group = new LinearLayout(ui.a);
                group.setOrientation(LinearLayout.VERTICAL);
                box.addView(group);
                LinearLayout app = new LinearLayout(ui.a);
                app.setGravity(Gravity.CENTER_VERTICAL);
                app.setPaddingRelative(ui.dp(4), ui.dp(14), 0, ui.dp(8));
                if (it != null) app.addView(icon(it, ui.dp(24), p), new LinearLayout.LayoutParams(ui.dp(24), ui.dp(24)));
                TextView name = label(13, 500, Colors.alpha(p.text, 0xCC));
                name.setId(R.id.notification_app_name);
                name.setText(lastName);
                name.setPaddingRelative(ui.dp(10), 0, 0, 0);
                app.addView(name);
                group.addView(app);
            }
            String appName = lastName;
            // Notifications drawn by the app itself (timers, players) carry no text: say what a tap does.
            Safe.Shown shown = text(s, appName, fullText(s, talk(s), Colors.alpha(p.text, 0xE6)), ui.tr("Tap to open"));
            CharSequence t = shown.title(), body = shown.body();
            SwipeCard card = new SwipeCard();
            card.setId(R.id.notification_card);
            card.setTag(R.id.entry_key, s.getKey());
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setPaddingRelative(ui.dp(14), ui.dp(10), 0, ui.dp(12));
            LinearLayout text = new LinearLayout(ui.a);
            text.setOrientation(LinearLayout.VERTICAL);
            LinearLayout top = new LinearLayout(ui.a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView tt = label(15, 600, p.text);
            tt.setId(R.id.notification_card_title);
            tt.setSingleLine(true);
            tt.setEllipsize(TextUtils.TruncateAt.END);
            tt.setText(t == null ? "" : t);
            top.addView(tt, new LinearLayout.LayoutParams(0, -2, 1));
            TextView when = label(12, 400, p.subText);
            when.setText(ago(s.getPostTime()));
            when.setPaddingRelative(ui.dp(8), 0, 0, 0);
            top.addView(when);
            text.addView(top);
            if (body != null && body.length() > 0) {
                TextView b = label(14, 400, p.subText);
                b.setId(R.id.notification_card_body);
                b.setText(body);
                b.setLineSpacing(ui.dp(3), 1);
                b.setPaddingRelative(0, ui.dp(3), 0, 0);
                // The whole message, scrolling inside its own card when it's long (up to about eight lines tall).
                text.addView(capped(b, ui.dp(160)));
                addLinkButtons(text, body, p);
            }
            card.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
            card.setOnLongClickListener(v -> { showOne(s, it, appName, t, dlg[0], card); return true; });
            // The text and its scroll box take touches too: a tap or a long-press anywhere on the card does the same.
            passTouches(text, card);
            voice.addRows(s, text, p); // after passTouches: the players keep their own touches
            if (s.isClearable()) {
                ImageView x = new ImageView(ui.a);
                x.setId(R.id.notification_dismiss);
                x.setImageDrawable(new Glyph("close", p.subText)); // two thin strokes in a 48 dp target
                x.setPadding(ui.dp(12), ui.dp(12), ui.dp(12), ui.dp(12));
                x.setContentDescription(ui.tr("Dismiss"));
                x.setOnClickListener(v -> card.throwAway());
                LinearLayout.LayoutParams xl = new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48));
                xl.topMargin = -ui.dp(4); // level with the title, not pushing the card taller
                card.addView(x, xl);
            }
            card.setOnClickListener(v -> { dlg[0].dismiss(); open(s, it); });
            LinearLayout cardGroup = group;
            if (s.isClearable()) card.setDismiss(() -> {
                NotifService.dismiss(s.getKey());
                cardGroup.removeView(card);
                if (cardGroup.getChildCount() == 1) box.removeView(cardGroup);
                else tiles(cardGroup, p);
                counted.accept(--remaining[0]);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = ui.dp(3);
            group.addView(card, lp);
        }
        if (group != null) tiles(group, p);
        dlg[0] = Motion.sheet(ui, box).themed(); // a full-width sheet from the bottom, like the other menus
        dlg[0].setOnDismissListener(x -> voice.stop());
        dlg[0].show();
    }

    /** The panel's ground (opaque for the opened message): Settings › Notifiche's colour and opacity, by default Automatic at the widget panel's opacity. */
    private int ground(boolean popup) {
        return Inbox.ground(ui.prefs.getInt(Inbox.BACKGROUND_KEY, FolderLook.DEFAULT_BACKGROUND),
                ui.prefs.getInt(Inbox.ALPHA_KEY, FolderLook.defaultAlpha(ui.light())), popup, ui.systemDark());
    }

    /** A label of the panel and the opened message in the home's font, at Settings › Notifiche's text size. */
    private TextView label(float sp, int weight, int color) {
        return ui.plain(Inbox.textSp(sp, ui.prefs.getInt(Inbox.TEXT_KEY, FolderLook.DEFAULT_LABEL)), weight, color);
    }

    /** An app's icon as on the Home, its line icon (if the look has one) in the colours of the ground it lies on. */
    private ImageView icon(Item it, int size, UiPalette p) {
        ImageView icon = new ImageView(ui.a);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        Icons.apply(icon, it.icon, it.fromPack, it, ui.look, p.text, ui.accent, size);
        return icon;
    }

    /** An app's cards as joined tiles: 20 dp corners atop the first and under the last, 6 dp where two meet (child 0 is the header). */
    private void tiles(LinearLayout group, UiPalette p) {
        int last = group.getChildCount() - 1;
        for (int i = 1; i <= last; i++) {
            float top = ui.dp(i == 1 ? 20 : 6), bottom = ui.dp(i == last ? 20 : 6);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(p.faint);
            bg.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
            group.getChildAt(i).setBackground(new RippleDrawable(ColorStateList.valueOf(p.ripple), bg, null));
        }
    }

    /**
     * Long-press on a notification: it opens on its own, whole (3C, issue 268). A chat's messages are bubbles, the user's on
     * the right; the whole pop-up never grows past 70% of the screen, the messages scrolling inside it and opening on the
     * last ones. Its links open from here, and "Open in <app>" goes to the app's own screen for it.
     */
    private void showOne(StatusBarNotification s, Item it, String appName, CharSequence title, Dialog list, View from) {
        int ground = ground(true);
        UiPalette p = Inbox.palette(ground);
        LinearLayout content = new LinearLayout(ui.a);
        content.setOrientation(LinearLayout.VERTICAL);
        ScrollView messages = new ScrollView(ui.a);
        messages.setId(R.id.notification_messages);
        scrolls(messages, content);
        SwipeCard box = new SwipeCard() {
            @Override
            protected void onMeasure(int w, int h) { // everything at its size, then only the messages give way (Inbox.popupList)
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                int all = getMeasuredHeight(), natural = messages.getMeasuredHeight(),
                        fit = Inbox.popupList(all, natural, getResources().getDisplayMetrics().heightPixels);
                messages.measure(MeasureSpec.makeMeasureSpec(messages.getMeasuredWidth(), MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(fit, MeasureSpec.EXACTLY));
                setMeasuredDimension(getMeasuredWidth(), resolveSize(all - natural + fit, h));
            }
        };
        box.setId(R.id.notification_detail);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPaddingRelative(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(10));
        GradientDrawable sheet = new GradientDrawable();
        sheet.setColor(ground);
        sheet.setCornerRadius(ui.dp(28));
        box.setBackground(sheet);

        LinearLayout head = new LinearLayout(ui.a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPaddingRelative(0, 0, 0, ui.dp(12));
        if (it != null) head.addView(icon(it, ui.dp(40), p), new LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)));
        LinearLayout names = new LinearLayout(ui.a);
        names.setOrientation(LinearLayout.VERTICAL);
        names.setPaddingRelative(it == null ? 0 : ui.dp(12), 0, 0, 0);
        TextView t = label(18, 600, p.text);
        t.setText(title == null ? "" : title);
        names.addView(t);
        TextView app = label(12, 400, p.subText);
        app.setText(appName + "  ·  " + ago(s.getPostTime()));
        names.addView(app);
        head.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
        box.addView(head);

        Talk talk = talk(s);
        CharSequence words = text(s, appName, fullText(s, talk, Colors.alpha(p.text, 0xE6)), ui.tr("Tap to open")).body();
        boolean chat = words != null && talk != null && Inbox.bubbles(talk.messages()); // a secret one shows no words, so no bubbles either
        Inbox.Letter letter = words == null || chat ? null : letter(s);
        if (chat) {
            List<Inbox.Line> lines = Inbox.chat(talk.messages(), talk.me(), talk.group(), ui.tr("You"));
            for (int i = 0; i < lines.size(); i++) bubble(content, lines.get(i), i + 1 == lines.size() || lines.get(i + 1).first(), p);
        } else if (letter != null) { // one bubble, the subject semibold in the same text so it all stays selectable
            List<CharSequence> parts = new ArrayList<>();
            if (letter.subject() != null) { parts.add(strong(letter.subject(), p.text)); parts.add("\n"); }
            parts.addAll(letter.rest());
            words = TextUtils.concat(parts.toArray(new CharSequence[0])); // keeps each piece's spans
            bubble(content, new Inbox.Line(null, words, false, true), true, p);
        } else { // no words: «Tap to open», or nothing for a secret one
            TextView b = label(15, 400, p.text);
            b.setText(words == null ? "" : words);
            b.setTextIsSelectable(true);
            b.setLineSpacing(0, 1.2f);
            content.addView(b);
        }
        box.addView(messages);
        // A chat opens on its last messages, the earlier ones scrolling down into view; the rest at the top
        messages.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override
            public void onLayoutChange(View v, int l, int tp, int r, int b, int ol, int ot, int or, int ob) {
                v.removeOnLayoutChangeListener(this);
                messages.scrollTo(0, Inbox.openedAt(chat, content.getHeight(), messages.getHeight()));
            }
        });
        if (words != null) addLinkButtons(content, words, p);
        voice.addRows(s, content, p);
        Dialog[] d = new Dialog[1];
        TextView open = label(15, 600, p.text);
        open.setText(ui.f("Open in %s", appName));
        open.setGravity(Gravity.CENTER);
        open.setSingleLine(true);
        open.setEllipsize(TextUtils.TruncateAt.END);
        open.setMinHeight(ui.dp(48));
        open.setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(8));
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(ui.dp(24));
        pill.setColor(Colors.alpha(p.text, 0x1F));
        open.setBackground(new RippleDrawable(ColorStateList.valueOf(p.ripple), pill, null));
        open.setOnClickListener(v -> { d[0].dismiss(); if (list != null) list.dismiss(); open(s, it); });
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, -2);
        ol.topMargin = ui.dp(14);
        ol.bottomMargin = ui.dp(8);
        box.addView(open, ol);
        if (s.isClearable()) box.setDismiss(() -> {
            NotifService.dismiss(s.getKey());
            d[0].dismiss();
            if (list != null) list.dismiss();
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        lp.setMargins(ui.dp(20), ui.dp(24), ui.dp(20), ui.dp(24));
        box.setLayoutParams(lp);
        d[0] = Motion.pop(ui, box, from).themed(); // grows out of the card, shrinks back into it
        d[0].setOnDismissListener(x -> voice.stop());
        d[0].show();
    }

    /**
     * One message as a chat bubble: the user's on the right, the others' on the left; a run of one sender's messages joined
     * on its side (6 dp corners where two meet, 18 elsewhere), a group's sender named over the first of its run.
     */
    private void bubble(LinearLayout into, Inbox.Line l, boolean last, UiPalette p) {
        int gravity = l.own() ? Gravity.END : Gravity.START;
        if (l.label() != null) {
            TextView who = label(12, 600, p.subText);
            who.setText(l.label());
            who.setPaddingRelative(ui.dp(12), ui.dp(6), ui.dp(12), ui.dp(2));
            into.addView(who);
        }
        TextView b = label(15, 400, p.text);
        b.setId(R.id.notification_bubble);
        b.setText(l.text());
        if (l.own()) b.setContentDescription(ui.tr("You") + " " + l.text()); // the right side says it only to the eye
        b.setTextIsSelectable(true);
        b.setPadding(ui.dp(12), ui.dp(8), ui.dp(12), ui.dp(8));
        float big = ui.dp(18), top = ui.dp(l.first() ? 18 : 6), bottom = ui.dp(last ? 18 : 6);
        boolean senderLeft = l.own() == (ui.a.getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Colors.alpha(p.text, 0x1F));
        bg.setCornerRadii(senderLeft ? new float[]{top, top, big, big, big, big, bottom, bottom} // top-left, top-right, bottom-right, bottom-left
                : new float[]{big, big, top, top, bottom, bottom, big, big});
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = gravity;
        lp.topMargin = ui.dp(l.first() && l.label() == null ? 6 : 2);
        if (l.own()) lp.setMarginStart(ui.dp(48));
        else lp.setMarginEnd(ui.dp(48));
        into.addView(b, lp);
    }

    /** Opens what the notification points at, or else its app. */
    private void open(StatusBarNotification sbn, Item it) {
        voice.stop(); // opening the message ends private playback and removes every cached copy first
        PendingIntent pi = sbn.getNotification().contentIntent;
        try {
            if (pi == null) throw new PendingIntent.CanceledException();
            if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions o = ActivityOptions.makeBasic()
                        .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                pi.send(ui.a, 0, null, null, null, null, o.toBundle());
            } else {
                pi.send();
            }
        } catch (PendingIntent.CanceledException e) {
            if (it != null) launch.accept(it, root);
        }
    }

    /**
     * A notification's chat: its messages {sender, text, sender's Person key}, the user in it (android.messagingUser) and
     * whether the app calls it a group.
     */
    private record Talk(List<CharSequence[]> messages, Inbox.User me, boolean group) {}

    private static Talk talk(StatusBarNotification s) {
        try {
            Bundle ex = s.getNotification().extras;
            List<CharSequence[]> msgs = new ArrayList<>();
            Parcelable[] raw = ex.getParcelableArray("android.messages");
            if (raw != null) for (Parcelable m : raw) {
                if (m instanceof Bundle b) msgs.add(new CharSequence[] {b.getCharSequence("sender"), b.getCharSequence("text"),
                        Build.VERSION.SDK_INT >= 28 && b.getParcelable("sender_person") instanceof Person p ? p.getKey() : null});
            }
            Inbox.User me = new Inbox.User(ex.getCharSequence("android.selfDisplayName"), null);
            if (Build.VERSION.SDK_INT >= 28 && ex.getParcelable("android.messagingUser") instanceof Person user)
                me = new Inbox.User(user.getName(), user.getKey());
            return new Talk(msgs, me, ex.getBoolean("android.isGroupConversation"));
        } catch (RuntimeException unreadable) { // an app's own classes inside: Android can't unpack them here
            return null;
        }
    }

    /**
     * All of a notification's words, from its extras and its {@code talk} (null: none); core chooses and orders the pieces,
     * spans stay on them. Who wrote a line, when it says, is semibold in {@code who}.
     */
    private CharSequence fullText(StatusBarNotification s, Talk talk, int who) {
        try {
            Bundle ex = s.getNotification().extras;
            List<CharSequence[]> msgs = new ArrayList<>();
            if (talk != null) for (CharSequence[] m : talk.messages()) msgs.add(new CharSequence[] {strong(m[0], who), m[1], m[2]});
            List<CharSequence> parts = Inbox.fullText(msgs, talk == null ? null : talk.me(), talk != null && talk.group(),
                    strong(ui.tr("You"), who), ex.getCharSequenceArray("android.textLines"), ex.getCharSequence("android.bigText"),
                    ex.getCharSequence("android.text"), ex.getCharSequence("android.subText"));
            if (parts.isEmpty()) return null;
            if (parts.size() == 1) return parts.get(0);
            SpannableStringBuilder out = new SpannableStringBuilder(); // append(CharSequence) keeps each piece's spans
            for (CharSequence p : parts) out.append(p);
            return out;
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** A notification that is no chat as one bubble's subject and rest (core decides); null: no words, or unreadable. */
    private static Inbox.Letter letter(StatusBarNotification s) {
        try {
            Bundle ex = s.getNotification().extras;
            return Inbox.letter(ex.getCharSequenceArray("android.textLines"), ex.getCharSequence("android.bigText"),
                    ex.getCharSequence("android.text"), ex.getCharSequence("android.subText"));
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** A sender's name semibold in {@code color}; null stays null. */
    private CharSequence strong(CharSequence name, int color) {
        if (name == null) return null;
        SpannableString out = new SpannableString(name);
        out.setSpan(Build.VERSION.SDK_INT >= 28 ? new TypefaceSpan(ui.face(600)) : new StyleSpan(Typeface.BOLD), 0, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        out.setSpan(new ForegroundColorSpan(color), 0, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return out;
    }

    private static Safe.Shown text(StatusBarNotification s, String appName, CharSequence body, CharSequence hint) {
        Notification n = s.getNotification();
        return Safe.notice(Safe.secret(n.visibility), NotifService.safeText(n.extras, "android.title"), body, appName, hint);
    }

    /** Taps and long-presses on the pieces of a card (but not its own buttons) act as on the card itself. */
    private static void passTouches(View v, View card) {
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) passTouches(((ViewGroup) v).getChildAt(i), card);
        if (v.hasOnClickListeners()) return; // "Open link" keeps its own job
        v.setOnLongClickListener(x -> card.performLongClick());
        if (v instanceof TextView || v instanceof ScrollView) v.setOnClickListener(x -> card.performClick());
    }

    /** A view inside a scroll box that grows with it up to maxPx, then scrolls (inside a scrolling pop-up too). */
    private View capped(View v, int maxPx) {
        ScrollView s = new ScrollView(ui.a) {
            @Override
            protected void onMeasure(int w, int h) {
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(maxPx, MeasureSpec.AT_MOST));
            }
        };
        scrolls(s, v);
        return s;
    }

    /** {@code v} in the scroll box, its scroll bar showing while it moves and its edges fading where more words are. */
    private void scrolls(ScrollView s, View v) {
        s.setNestedScrollingEnabled(true);
        s.setVerticalScrollBarEnabled(true);
        s.setFadingEdgeLength(ui.dp(16));
        s.setVerticalFadingEdgeEnabled(true);
        s.addView(v);
    }

    /** "Open link" buttons for the web addresses in a message, so a link can be seen without opening the app. */
    private void addLinkButtons(LinearLayout into, CharSequence text, UiPalette p) {
        java.util.regex.Matcher m = android.util.Patterns.WEB_URL.matcher(text);
        List<String> found = new ArrayList<>();
        while (m.find()) found.add(m.group());
        List<String> seen = Safe.webLinks(found);
        for (String url : seen) {
            int fg = ui.accentText(p);
            TextView b = ui.plain(14, true, fg);
            b.setId(R.id.notification_open_link);
            Glyph g = new Glyph("link", fg);
            g.setBounds(0, 0, ui.dp(18), ui.dp(18));
            b.setCompoundDrawablesRelative(g, null, null, null);
            b.setCompoundDrawablePadding(ui.dp(6));
            b.setText(seen.size() > 1 ? ui.tr("Open link") + " · " + Uri.parse(url).getHost() : ui.tr("Open link"));
            b.setPaddingRelative(ui.dp(12), ui.dp(8), ui.dp(14), ui.dp(8));
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(ui.dp(18));
            pill.setColor(Colors.alpha(ui.accent, 0x26));
            b.setBackground(pill);
            // Safe.webLinks only lets http(s) addresses through
            b.setOnClickListener(v -> ui.open(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.topMargin = ui.dp(8);
            into.addView(b, lp);
        }
    }

    /** A card claims a horizontal drag before its clickable children or either surrounding scroll gesture can. */
    private class SwipeCard extends LinearLayout {
        private final float slop = ui.slop();
        private float startX, startY;
        private boolean dragging;
        private Runnable dismiss;

        SwipeCard() {
            super(ui.a);
        }

        void setDismiss(Runnable dismiss) {
            this.dismiss = dismiss;
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent e) {
            if (dismiss == null) return super.onInterceptTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                startX = e.getRawX();
                startY = e.getRawY();
                dragging = false;
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && horizontal(e)) {
                beginDrag();
                return true;
            }
            return dragging || super.onInterceptTouchEvent(e);
        }

        //noinspection ClickableViewAccessibility: a throw-away swipe (the list cards have a Dismiss button too); taps go to super
        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (dismiss == null) return super.onTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                startX = e.getRawX();
                startY = e.getRawY();
                dragging = false;
            } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE && horizontal(e)) {
                beginDrag();
            }
            if (!dragging) return super.onTouchEvent(e);
            if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
                float dx = e.getRawX() - startX;
                setTranslationX(dx);
                setAlpha(Math.max(0.15f, 1 - Math.abs(dx) / Math.max(1, getWidth())));
            } else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
                setLayerType(LAYER_TYPE_NONE, null); // so that the settle puts it back this way
                if (e.getActionMasked() == MotionEvent.ACTION_UP && Gestures.thrown(getTranslationX(), getWidth())) throwAway();
                else Anim.to(this, Morph.SNAP_MS).translationX(0).alpha(1).start();
                dragging = false;
            }
            return true;
        }

        private boolean horizontal(MotionEvent e) {
            float dx = e.getRawX() - startX, dy = e.getRawY() - startY;
            return Gestures.startsDrag(dx, dy, slop);
        }

        private void beginDrag() {
            if (dragging) return;
            dragging = true;
            animate().cancel(); // a spring-back still running must not fight the finger
            setLayerType(LAYER_TYPE_HARDWARE, null); // drawn once, then only moved and faded
            getParent().requestDisallowInterceptTouchEvent(true);
            setPressed(false);
            cancelLongPress();
        }

        void throwAway() {
            if (dismiss == null) return;
            float side = getTranslationX() == 0 ? 1 : Math.signum(getTranslationX());
            if (ui.haptics()) performHapticFeedback(HapticFeedbackConstants.CONFIRM);
            Anim.to(this, Morph.SNAP_MS).translationX(side * Math.max(1, getWidth())).alpha(0).withEndAction(dismiss).start();
        }
    }

    private String ago(long when) {
        Inbox.Ago a = Inbox.ago((System.currentTimeMillis() - when) / 60_000);
        switch (a.unit()) {
            case NOW: return ui.tr("now");
            case DATE: return DateFormat.getDateFormat(ui.a).format(new Date(when));
            default: return ui.f(a.format(), a.n());
        }
    }
}
