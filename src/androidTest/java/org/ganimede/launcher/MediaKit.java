package org.ganimede.launcher;

/**
 * A playing music session for the flows (issue 168): the fixture app's Media receiver publishes it, Ganimede's notification
 * listener lets the home see it. Close stops both. The session's text is the fixture's own, invented.
 */
final class MediaKit implements AutoCloseable {
    MediaKit() { this(null); }

    MediaKit(String title) {
        Notifications.listenerOn();
        Shell.run("am broadcast -n " + Notifications.FIXTURE + "/.Media"
                + (title == null ? "" : " --es title " + title)); // the shell command is split on spaces, with no quoting: no space in a title
    }

    /** The home's media row drawn: shown, with its height, and no layout pass pending. */
    static void awaitHomeRow(android.view.View row) {
        ViewConditionIdlingResource.await("the home's media row is drawn", row,
                v -> v.getVisibility() == android.view.View.VISIBLE && v.findViewById(R.id.media_play_pause) != null && v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
    }

    /** The same in the Settings preview. */
    static void awaitPreviewRow(android.view.View row) {
        ViewConditionIdlingResource.await("the preview's media row is drawn", row,
                v -> v.isShown() && v.findViewById(R.id.media_play_pause) != null && v.getHeight() > 0 && !v.getRootView().isLayoutRequested());
    }

    @Override public void close() {
        Notifications.listenerOff();
        Shell.run("am force-stop " + Notifications.FIXTURE);
    }
}
