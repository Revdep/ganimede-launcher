package org.ganimede.launcher;

import static androidx.test.espresso.Espresso.onIdle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

import androidx.test.espresso.IdlingPolicies;
import androidx.test.espresso.IdlingPolicy;
import androidx.test.espresso.IdlingRegistry;
import androidx.test.espresso.IdlingResource;
import androidx.test.platform.app.InstrumentationRegistry;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/** Provider events delivered by the fixture, never logcat polling or a stable client held by the test. */
final class VoiceFixtureEvents implements AutoCloseable {
    private final Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
    private final Set<String> received = ConcurrentHashMap.newKeySet();
    private volatile IdlingResource waiting;
    private volatile IdlingResource.ResourceCallback callback;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            received.add(intent.getStringExtra("event"));
            IdlingResource idle = waiting;
            IdlingResource.ResourceCallback ready = callback;
            if (idle != null && idle.isIdleNow() && ready != null) ready.onTransitionToIdle();
        }
    };

    VoiceFixtureEvents() {
        IntentFilter filter = new IntentFilter("org.ganimede.fixture.NOTE_EVENT");
        if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        else app.registerReceiver(receiver, filter);
    }

    boolean received(String event) { return received.contains(event); }

    void await(String event) {
        waiting = new IdlingResource() {
            @Override public String getName() { return "fixture provider: " + event; }
            @Override public boolean isIdleNow() { return received.contains(event); }
            @Override public void registerIdleTransitionCallback(ResourceCallback value) {
                callback = value;
                if (isIdleNow()) value.onTransitionToIdle();
            }
        };
        IdlingPolicy old = IdlingPolicies.getDynamicIdlingResourceErrorPolicy();
        IdlingPolicies.setIdlingResourceTimeout(30, TimeUnit.SECONDS);
        IdlingRegistry.getInstance().register(waiting);
        try { onIdle(); } finally {
            IdlingRegistry.getInstance().unregister(waiting);
            waiting = null;
            callback = null;
            IdlingPolicies.setIdlingResourceTimeout(old.getIdleTimeout(), old.getIdleTimeoutUnit());
        }
    }

    @Override public void close() { app.unregisterReceiver(receiver); }
}
