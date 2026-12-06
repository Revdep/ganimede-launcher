package org.ganimede.launcher.core;

import java.util.concurrent.atomic.AtomicBoolean;

/** Whether the notification listener is bound, read from the main thread and from the listener's worker. */
public final class ListenerLink {
    private final AtomicBoolean connected = new AtomicBoolean();

    public boolean connected() {
        return connected.get();
    }

    public void connect() {
        connected.set(true);
    }

    public void disconnect() {
        connected.set(false);
    }

    /**
     * A read threw. A SecurityException means Android no longer recognises the listener (224): not connected, and true only
     * the first time since it connected, so it is logged once. Any other failure changes nothing.
     */
    public boolean readFailed(RuntimeException e) {
        return e instanceof SecurityException && connected.getAndSet(false);
    }
}
