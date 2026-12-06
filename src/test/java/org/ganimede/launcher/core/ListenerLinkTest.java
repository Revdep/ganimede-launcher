package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/**
 * Issue 224: after an update and quick force-stops Android no longer recognises the notification listener, so
 * getActiveNotifications() throws SecurityException at every read; NotifService.read() returned in silence and the home kept
 * believing it was connected, with zero badges and no log. The decision is in core, as ListenerLink.
 * A SecurityException counts as not connected (so Notices.show reaches "Notifications are not connected: switch access off
 * and on again") and is logged once per connection; any other failure leaves the link as it is. requestRebind is not part of
 * it: issue 091 showed from AOSP that it does nothing unless the listener was unbound with requestUnbind, which Ganimede never calls.
 * A failure belongs to the connection it was read under (lot-1206 review): connect() starts a new connection,
 * {@code int connection()} is the current one, which NotifService.read() takes before getActiveNotifications(), and
 * {@code boolean readFailed(RuntimeException e, int connection)} changes nothing and returns false for an older connection, so
 * an old instance's refused read landing after onListenerConnected cannot mark the new one not connected.
 */
public class ListenerLinkTest {
    private static ListenerLink bound() {
        ListenerLink link = new ListenerLink();
        link.connect();
        return link;
    }

    private static SecurityException unknownListener() {
        return new SecurityException("Disallowed call from unknown notification listener"); // AOSP's text for this case
    }

    public static void testFirstSecurityFailureIsLogged() {
        ListenerLink link = bound();
        eq(true, link.readFailed(unknownListener(), link.connection()), "the first SecurityException since the listener connected is logged");
    }

    public static void testSecurityFailureMeansNotConnected() {
        ListenerLink link = bound();
        link.readFailed(unknownListener(), link.connection());
        eq(false, link.connected(), "Android no longer recognises the listener: it counts as not connected");
    }

    public static void testRepeatedSecurityFailureIsLoggedOnce() {
        ListenerLink link = bound();
        link.readFailed(unknownListener(), link.connection());
        eq(false, link.readFailed(unknownListener(), link.connection()), "the second SecurityException in a row is not logged again");
        eq(false, link.readFailed(unknownListener(), link.connection()), "nor the third: every read throws, the log says it once");
    }

    public static void testReconnectLogsTheNextFailureAgain() {
        ListenerLink link = bound();
        link.readFailed(unknownListener(), link.connection());
        link.connect(); // onListenerConnected: Android bound it again
        eq(true, link.connected(), "bound again: connected");
        eq(true, link.readFailed(unknownListener(), link.connection()), "a SecurityException after the new connection is logged again");
    }

    public static void testOtherFailureLeavesTheListenerConnected() {
        ListenerLink link = bound();
        link.readFailed(new RuntimeException("a notification could not be unpacked"), link.connection()); // as BadParcelableException, a RuntimeException
        eq(true, link.connected(), "a failure that is not a SecurityException does not disconnect the listener");
    }

    public static void testOtherFailureDoesNotUseUpTheSecurityLog() {
        ListenerLink link = bound();
        link.readFailed(new RuntimeException("a notification could not be unpacked"), link.connection()); // as BadParcelableException, a RuntimeException
        eq(true, link.readFailed(unknownListener(), link.connection()), "a SecurityException after another kind of failure is still logged");
    }

    public static void testFailureFromAnOlderConnectionKeepsTheNewOneConnected() {
        ListenerLink link = bound();
        int old = link.connection(); // the old instance's read starts
        link.connect(); // onListenerConnected of the new instance, before the old read is refused
        link.readFailed(unknownListener(), old);
        eq(true, link.connected(), "a SecurityException read under an older connection does not disconnect the newer one");
    }

    public static void testFailureFromAnOlderConnectionIsNotLogged() {
        ListenerLink link = bound();
        int old = link.connection();
        link.connect();
        eq(false, link.readFailed(unknownListener(), old), "a refused read of an older connection is not logged (and clears no badge)");
    }

    public static void testFailureFromAnOlderConnectionDoesNotUseUpTheNewLog() {
        ListenerLink link = bound();
        int old = link.connection();
        link.connect();
        link.readFailed(unknownListener(), old);
        eq(true, link.readFailed(unknownListener(), link.connection()), "the newer connection's own first SecurityException is still logged");
    }
}
