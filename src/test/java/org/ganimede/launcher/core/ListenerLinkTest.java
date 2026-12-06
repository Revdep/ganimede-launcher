package org.ganimede.launcher.core;

import static org.ganimede.launcher.Expect.eq;

/**
 * Issue 224: after an update and quick force-stops Android no longer recognises the notification listener, so
 * getActiveNotifications() throws SecurityException at every read; NotifService.read() returned in silence and the home kept
 * believing it was connected, with zero badges and no log. The decision moves to core, as ListenerLink (expected API):
 * <pre>
 * public final class ListenerLink {
 *     public boolean connected();                     // what NotifService.connected says today
 *     public void connect();                          // onListenerConnected: connected, and the next failure is logged again
 *     public void disconnect();                       // onListenerDisconnected
 *     public boolean readFailed(RuntimeException e);  // a read threw: true when it is to be logged
 * }
 * </pre>
 * A SecurityException counts as not connected (so Notices.show reaches "Notifications are not connected: switch access off
 * and on again") and is logged once per connection; any other failure leaves the link as it is. requestRebind is not part of
 * it: issue 091 showed from AOSP that it does nothing unless the listener was unbound with requestUnbind, which Ganimede never calls.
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
        eq(true, bound().readFailed(unknownListener()), "the first SecurityException since the listener connected is logged");
    }

    public static void testSecurityFailureMeansNotConnected() {
        ListenerLink link = bound();
        link.readFailed(unknownListener());
        eq(false, link.connected(), "Android no longer recognises the listener: it counts as not connected");
    }

    public static void testRepeatedSecurityFailureIsLoggedOnce() {
        ListenerLink link = bound();
        link.readFailed(unknownListener());
        eq(false, link.readFailed(unknownListener()), "the second SecurityException in a row is not logged again");
        eq(false, link.readFailed(unknownListener()), "nor the third: every read throws, the log says it once");
    }

    public static void testReconnectLogsTheNextFailureAgain() {
        ListenerLink link = bound();
        link.readFailed(unknownListener());
        link.connect(); // onListenerConnected: Android bound it again
        eq(true, link.connected(), "bound again: connected");
        eq(true, link.readFailed(unknownListener()), "a SecurityException after the new connection is logged again");
    }

    public static void testOtherFailureLeavesTheListenerConnected() {
        ListenerLink link = bound();
        link.readFailed(new RuntimeException("a notification could not be unpacked")); // as BadParcelableException, a RuntimeException
        eq(true, link.connected(), "a failure that is not a SecurityException does not disconnect the listener");
    }

    public static void testOtherFailureDoesNotUseUpTheSecurityLog() {
        ListenerLink link = bound();
        link.readFailed(new RuntimeException("a notification could not be unpacked")); // as BadParcelableException, a RuntimeException
        eq(true, link.readFailed(unknownListener()), "a SecurityException after another kind of failure is still logged");
    }
}
