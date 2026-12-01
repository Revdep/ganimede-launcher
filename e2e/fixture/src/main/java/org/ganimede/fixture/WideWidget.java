package org.ganimede.fixture;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.widget.RemoteViews;

/** Fixed natural height for host sizing; a reconfigurable flag without configure also checks #160's eligibility. */
public final class WideWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) manager.updateAppWidget(id, new RemoteViews(context.getPackageName(), R.layout.wide_widget));
    }
}
