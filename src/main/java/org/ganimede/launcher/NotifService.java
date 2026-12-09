package org.ganimede.launcher;

import org.ganimede.launcher.core.Inbox;
import org.ganimede.launcher.core.ListenerLink;
import org.ganimede.launcher.core.Summary;
import org.ganimede.launcher.core.Voice;

import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Notification access: unread notifications next to apps, the media player, and the notification summary
 * (non-urgent notifications of chosen apps are snoozed by Android until the next summary time).
 */
public class NotifService extends NotificationListenerService {
    static final Map<String, List<StatusBarNotification>> active = new HashMap<>();
    static volatile Runnable listener;
    static final ListenerLink link = new ListenerLink();
    private static volatile NotifService self;
    private static final Set<String> URGENT = Set.of(Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM,
            Notification.CATEGORY_REMINDER, Notification.CATEGORY_EVENT, Notification.CATEGORY_NAVIGATION,
            Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_ERROR, Notification.CATEGORY_SYSTEM,
            Notification.CATEGORY_STOPWATCH, Notification.CATEGORY_PROGRESS);

    @Override
    public void onListenerConnected() {
        link.connect();
        self = this;
        worker.post(() -> { // the notes posted while this app wasn't listening, as long as they are still shared
            lastSeen = ""; // reconnected, the same notifications must be read in again
            sweptKeys = "";
            try {
                VoicePlayer.keep(this, getActiveNotifications());
            } catch (RuntimeException e) {
                Log.w("Ganimede", "Voice notes not kept: " + e.getClass().getName());
            }
        });
        update();
    }

    @Override
    public void onListenerDisconnected() {
        link.disconnect();
        self = null;
        forget();
        // Not through the worker: onDestroy quits it before Android calls this. No access, no kept voice notes; a rebind
        // with access on keeps them, a note's grant may be gone by then.
        if (!Ui.notifAllowed(this)) VoicePlayer.sweep(this, null, 0);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification s, RankingMap rank) {
        try {
            // summary_held is read and written on the worker only: the hold below posts back to it, so no write is lost
            worker.post(() -> {
                try {
                    VoicePlayer.keep(this, s); // first, held for the summary or not: a chat app may withdraw the audio when it re-posts
                    if (!maybeBatch(s, rank)) update();
                } catch (RuntimeException e) {
                    Log.w("Ganimede", "Notification skipped: " + e.getClass().getName());
                }
            });
        } catch (RuntimeException e) { // runs in the home's process: one odd notification must not take it down
            Log.w("Ganimede", "Notification skipped: " + e.getClass().getName());
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification s) {
        sweepNext = true;
        try {
            update();
        } catch (RuntimeException e) {
            Log.w("Ganimede", "Notification skipped: " + e.getClass().getName());
        }
    }

    /** Keys whose hold is queued but not yet written; only the worker thread touches it. */
    private final Set<String> holding = new HashSet<>();

    /** Summary: snooze a non-urgent notification of a chosen app until the next summary time. */
    private boolean maybeBatch(StatusBarNotification s, RankingMap rank) {
        SharedPreferences p = Prefs.of(this), live = Prefs.live(this);
        // held keys are in prefs, not memory: after a process restart Android still re-posts them at the summary
        long at = System.currentTimeMillis();
        boolean on = p.getBoolean("summary", false);
        Set<String> stored = live.getStringSet("summary_held", Set.of());
        Set<String> held = on ? Summary.expire(stored, at) : Set.of();
        if (held.size() != stored.size()) live.edit().putStringSet("summary_held", held).apply(); // switched off or stale
        if (Summary.cameBack(Summary.due(held, s.getKey()), at)) {
            live.edit().putStringSet("summary_held", Summary.release(held, s.getKey())).apply();
            return false;
        }
        long was = live.getLong("summary_last", 0);
        if (Summary.isDue(was, at)) return false;
        Notification n = s.getNotification();
        Ranking r = new Ranking();
        boolean known = rank != null && rank.getRanking(s.getKey(), r);
        if (!Summary.waits(new Summary.Rules(on,
                p.getStringSet("summary_apps", Set.of()).contains(s.getPackageName()),
                p.getBoolean("summary_skip_chats", true), p.getBoolean("summary_silent", false)),
                new Summary.Note(s.isClearable(), (n.flags & (Notification.FLAG_ONGOING_EVENT | Notification.FLAG_FOREGROUND_SERVICE)) != 0,
                        n.category != null && URGENT.contains(n.category), n.fullScreenIntent != null,
                        Notification.CATEGORY_MESSAGE.equals(n.category) || (known && Build.VERSION.SDK_INT >= 31 && r.isConversation()),
                        known && r.getImportance() < android.app.NotificationManager.IMPORTANCE_DEFAULT))) return false;
        if (!holding.add(s.getKey())) return true; // a re-post inside the window: its hold is already queued
        long last = Summary.roll(was, at);
        live.edit().putLong("summary_last", last).apply();
        long wait = Summary.upcoming(last, at) - at;
        String key = s.getKey();
        // Held first, snoozed after: if the process dies in between, the hold is there for the re-post at the summary.
        // Taken back below when the snooze does not happen.
        long due = at + wait;
        int count = live.getInt("summary_count", 0), counted = Summary.counted(count, held, key, due);
        live.edit().putStringSet("summary_held", Summary.hold(held, key, due, at)).putInt("summary_count", counted).apply();
        // Snoozing revokes the chat app's audio grants at once (NotificationManagerService.SnoozeNotificationRunnable ->
        // cancelNotificationLocked -> updateUriPermissions(null, r, ...)): its voice notes are kept first.
        VoicePlayer.afterKept(() -> {
            try {
                if (!link.connected()) { // unbound meanwhile: snoozeNotification does nothing
                    unhold(live, key, counted > count);
                    return;
                }
                snoozeNotification(key, wait);
            } catch (RuntimeException e) { // access just lost: shown, not held
                Log.w("Ganimede", "Summary hold failed: " + e.getClass().getName());
                unhold(live, key, counted > count);
                update();
            } finally {
                later(() -> holding.remove(key));
            }
        });
        return true;
    }

    /** Takes back a hold whose snooze did not happen (counted: it had added to the count), in the small file {@code live}. */
    private void unhold(SharedPreferences live, String key, boolean counted) {
        later(() -> live.edit().putStringSet("summary_held", Summary.release(live.getStringSet("summary_held", Set.of()), key))
                .putInt("summary_count", Math.max(0, live.getInt("summary_count", 0) - (counted ? 1 : 0))).apply());
    }

    /** Reads the notifications off the main thread: each read crosses into the system and unpacks every one. */
    private Handler worker;
    private volatile boolean updatePending;
    private volatile boolean alive = true;

    /** Posts to the worker unless onDestroy has stopped it: a hold's snooze can finish after that, and a closed looper only logs. */
    private void later(Runnable r) {
        if (alive) worker.post(r);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        HandlerThread t = new HandlerThread("notifications");
        t.start();
        worker = new Handler(t.getLooper());
    }

    @Override
    public void onDestroy() {
        alive = false;
        worker.getLooper().quitSafely();
        super.onDestroy();
    }

    /**
     * Re-reads the notifications at most every 250 ms (the only throttle: the home redraws when told): a download's
     * progress posts many times a second. Throttled, not debounced, so a stream of updates still shows.
     */
    private void update() {
        if (updatePending) return;
        updatePending = true;
        if (!alive || !worker.postDelayed(() -> {
            updatePending = false;
            try {
                read();
            } catch (RuntimeException e) { // as in the callbacks: never take the home's process down
                Log.w("Ganimede", "Notifications not read: " + e.getClass().getName());
            }
        }, 250)) updatePending = false;
    }

    /** What the home was last told about (keys, texts and voice notes); only the worker thread touches it. */
    private String lastSeen = "";
    /** The signature (Voice.signature) the voice notes were last swept against (worker only), and a removal that asks for another sweep. */
    private String sweptKeys = "";
    private volatile boolean sweepNext;

    private void read() {
        StatusBarNotification[] all;
        long snapshot = System.currentTimeMillis(); // before the read: a note kept after it is not in `all`
        int connection = link.connection(); // before the read: its failure belongs to this connection, not a newer one
        try {
            all = getActiveNotifications();
        } catch (RuntimeException e) {
            if (link.readFailed(e, connection)) { // Android no longer recognises the listener: the home says so instead of keeping old badges
                Log.w("Ganimede", "Notifications not read, listener not recognised: " + e.getClass().getName());
                lastSeen = "";
                forget();
            }
            return;
        }
        if (all == null) all = new StatusBarNotification[0];
        String[] keys = new String[all.length];
        String[][] uris = new String[all.length][];
        for (int i = 0; i < all.length; i++) {
            keys[i] = all[i].getKey();
            uris[i] = VoicePlayer.notes(all[i]).stream().map(Object::toString).toArray(String[]::new);
        }
        String signature = Voice.signature(keys, uris);
        // the sweep reads the notifications twice more: only when they or their notes changed, or one was removed
        if (sweepNext || !signature.equals(sweptKeys)) {
            sweepNext = false;
            if (sweepVoice(all, snapshot)) sweptKeys = signature;
        }
        Map<String, List<StatusBarNotification>> m = new HashMap<>();
        // A download's progress re-posts the same notification many times: the home only hears when what it shows changes.
        StringBuilder sig = new StringBuilder();
        for (int i = 0; i < all.length; i++) {
            StatusBarNotification s = all[i];
            Notification n = s.getNotification();
            if (!Inbox.shown(s.isClearable(), (n.flags & Notification.FLAG_ONGOING_EVENT) != 0,
                    (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0)) continue;
            m.computeIfAbsent(group(s.getPackageName(), s.getUser()), k -> new ArrayList<>()).add(s);
            sig.append(Inbox.seen(keys[i], safeText(n.extras, "android.title"), safeText(n.extras, "android.text"), uris[i]));
        }
        String now = sig.toString();
        if (now.equals(lastSeen)) return;
        lastSeen = now;
        synchronized (active) {
            active.clear();
            active.putAll(m);
        }
        tell();
    }

    /** Kept voice notes stay while their notification is shown or held for the summary. */
    private boolean sweepVoice(StatusBarNotification[] all, long snapshot) {
        if (!VoicePlayer.hasKept(this)) return false; // nothing to delete: skip the call for the snoozed ones
        try {
            List<StatusBarNotification> l = new ArrayList<>(Arrays.asList(all));
            StatusBarNotification[] held = getSnoozedNotifications();
            if (held != null) l.addAll(Arrays.asList(held));
            l.addAll(Arrays.asList(getActiveNotifications())); // read again after the snoozed: one coming back between the two reads is in neither
            VoicePlayer.sweep(this, l, snapshot);
            return true;
        } catch (RuntimeException e) { // access revoked mid-read: the next read sweeps
            Log.w("Ganimede", "Voice notes not swept: " + e.getClass().getName());
            return false;
        }
    }

    /** Notifications are grouped per app and profile: the same app in the work profile is another group. */
    static String group(String pkg, android.os.UserHandle user) {
        return pkg + "@" + user;
    }

    /** A text from a notification's extras, or null when they can't be unpacked. */
    static CharSequence safeText(Bundle ex, String key) {
        try {
            return ex == null ? null : ex.getCharSequence(key);
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** No notifications known any more, and the home told. */
    private static void forget() {
        synchronized (active) {
            active.clear();
        }
        tell();
    }

    static void tell() {
        Runnable r = listener;
        if (r != null) new Handler(Looper.getMainLooper()).post(r);
    }

    /** Newest notification of a package, or null. */
    static StatusBarNotification latest(String pkg) {
        synchronized (active) {
            StatusBarNotification best = null;
            for (StatusBarNotification s : active.getOrDefault(pkg, List.of()))
                if (best == null || s.getPostTime() > best.getPostTime()) best = s;
            return best;
        }
    }

    static int count(String pkg) {
        synchronized (active) {
            return active.getOrDefault(pkg, List.of()).size();
        }
    }

    /** Dismisses one notification. */
    static void dismiss(String key) {
        cancel(s -> s.cancelNotification(key));
    }

    /**
     * A panel's Clear all, in one call: every clearable notification (shown null, the panel of all), else the shown ones and
     * the summaries they leave without messages (an app's or a folder's panel, issue 254).
     */
    static void clear(List<StatusBarNotification> shown) {
        cancel(s -> {
            if (shown == null) { s.cancelAllNotifications(); return; }
            List<String> keys = new ArrayList<>();
            for (StatusBarNotification n : shown) keys.add(n.getKey());
            List<Inbox.Active> on = new ArrayList<>();
            for (StatusBarNotification n : s.getActiveNotifications())
                on.add(new Inbox.Active(n.getKey(), group(n.getPackageName(), n.getUser()), n.getGroupKey(),
                        (n.getNotification().flags & Notification.FLAG_GROUP_SUMMARY) != 0, n.isClearable()));
            s.cancelNotifications(Inbox.toClear(on, keys).toArray(new String[0]));
        });
    }

    private static void cancel(Consumer<NotifService> call) {
        NotifService s = self;
        if (s == null) return;
        try {
            call.accept(s);
        } catch (Exception ignored) {
            // Listener just disconnected.
        }
    }

    /** Every unread notification, one run per app (for the pop-up's one header per app): newest first, apps by their newest. */
    static List<StatusBarNotification> all() {
        List<StatusBarNotification> flat = new ArrayList<>();
        synchronized (active) {
            for (List<StatusBarNotification> l : active.values()) flat.addAll(l);
        }
        return Inbox.order(flat, s -> group(s.getPackageName(), s.getUser()), StatusBarNotification::getPostTime);
    }

    /** Every active media session, in the system's order (issue 240); none without notification access. */
    static List<MediaController> media(Context c) {
        try {
            return c.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(c, NotifService.class));
        } catch (Exception ignored) {
            return List.of(); // No notification access yet.
        }
    }
}
