package org.ganimede.launcher.core;

/** Whether the notification listener is bound, read from the main thread and from the listener's worker. */
public final class ListenerLink {
    /** Counts the connections, so a read's failure is matched to the connection it was read under. */
    private int connection;
    private boolean connected;

    public synchronized boolean connected() {
        return connected;
    }

    public synchronized void connect() {
        connection++;
        connected = true;
    }

    public synchronized void disconnect() {
        connected = false;
    }

    /** The current connection, taken before a read and handed back to readFailed. */
    public synchronized int connection() {
        return connection;
    }

    /**
     * A read under the given connection threw. A SecurityException means Android no longer recognises the listener (224):
     * not connected, and true only the first time since it connected, so it is logged once. Any other failure, or one from an
     * older connection (an old instance's read refused after the new one connected), changes nothing.
     */
    public synchronized boolean readFailed(RuntimeException e, int connection) {
        if (!(e instanceof SecurityException) || connection != this.connection || !connected) return false;
        connected = false;
        return true;
    }
}
