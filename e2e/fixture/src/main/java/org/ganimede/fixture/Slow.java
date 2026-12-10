package org.ganimede.fixture;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;

/**
 * Stands in for an app slow to open (issue 261: Contacts at a cold start): no starting window, and its first frame comes
 * about a second after it starts, so the screen under it (the Home) stays in sight meanwhile. A launcher entry disabled
 * until a test enables it (pm enable), so no other test sees it in the app list.
 */
public final class Slow extends Activity {
    private boolean ready;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        View content = new View(this);
        content.setBackgroundColor(0xFF303030);
        setContentView(content);
        content.getViewTreeObserver().addOnPreDrawListener(() -> ready); // as SplashScreen's setKeepOnScreenCondition
        content.postDelayed(() -> {
            ready = true;
            content.invalidate();
        }, 1000);
    }
}
