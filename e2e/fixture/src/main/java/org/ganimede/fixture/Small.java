package org.ganimede.fixture;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

/**
 * Stands in for a small app window that leaves the screen under it in sight (issue 261): a person closes it after about a
 * second. A launcher entry disabled until a test enables it (pm enable), so no other test sees it in the app list.
 */
public final class Small extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView content = new TextView(this);
        content.setText("Fixture piccola");
        setContentView(content);
        content.postDelayed(this::finish, 1000);
    }
}
