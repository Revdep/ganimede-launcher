package org.ganimede.fixture;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.RemoteViews;

/** A real provider: the choice belongs to the widget id, not to the configuration activity. */
public class ChoiceWidget extends AppWidgetProvider {
    static SharedPreferences choices(Context context) {
        return context.getSharedPreferences("widget_choices", Context.MODE_PRIVATE);
    }

    static void update(Context context, int id) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.choice_widget);
        boolean second = choices(context).getBoolean(String.valueOf(id), false);
        views.setTextViewText(R.id.choice_widget_value, context.getString(
                second ? R.string.widget_choice_second : R.string.widget_choice_first));
        AppWidgetManager.getInstance(context).updateAppWidget(id, views);
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) update(context, id);
    }

    @Override public void onDeleted(Context context, int[] ids) {
        SharedPreferences.Editor editor = choices(context).edit();
        for (int id : ids) editor.remove(String.valueOf(id));
        editor.commit();
    }
}
