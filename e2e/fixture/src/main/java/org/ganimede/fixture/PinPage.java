package org.ganimede.fixture;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.net.Uri;

/**
 * Stands in for a browser's "Add to home screen" (issue 235): a page in the foreground asks the home app to pin its
 * shortcut, as Firefox and Chrome do through ShortcutManager.requestPinShortcut.
 */
public final class PinPage extends Activity {
    private boolean asked;

    // On first focus, not in onCreate: otherwise the home's dialog starts under this page's splash window.
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || asked) return;
        asked = true;
        ShortcutManager shortcuts = getSystemService(ShortcutManager.class);
        shortcuts.requestPinShortcut(new ShortcutInfo.Builder(this, "page-235").setShortLabel("Pagina")
                .setIcon(Icon.createWithResource(this, R.drawable.square_icon))
                .setIntent(new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org/"))).build(), null);
    }
}
