package org.ganimede.fixture;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

/** Saves only on OK; Back, Cancel and activity recreation leave the stored choice alone. */
public final class WidgetConfiguration extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        Intent result = new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        setResult(RESULT_CANCELED, result);
        AppWidgetProviderInfo provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(id);
        if (provider == null || !getPackageName().equals(provider.provider.getPackageName())) {
            finish();
            return;
        }

        LinearLayout content = new LinearLayout(this);
        content.setId(R.id.widget_configuration);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setFitsSystemWindows(true); // Target 35 puts the first row behind the status bar unless insets are applied.
        TextView widgetId = new TextView(this);
        widgetId.setId(R.id.configuration_widget_id);
        widgetId.setText(String.valueOf(id));
        content.addView(widgetId);
        RadioGroup choices = new RadioGroup(this);
        RadioButton first = new RadioButton(this);
        first.setId(R.id.configuration_first);
        first.setText(R.string.widget_choice_first);
        choices.addView(first);
        RadioButton second = new RadioButton(this);
        second.setId(R.id.configuration_second);
        second.setText(R.string.widget_choice_second);
        choices.addView(second);
        choices.check(ChoiceWidget.choices(this).getBoolean(String.valueOf(id), false)
                ? R.id.configuration_second : R.id.configuration_first);
        content.addView(choices);

        Button ok = new Button(this);
        ok.setId(R.id.configuration_ok);
        ok.setText(android.R.string.ok);
        ok.setOnClickListener(v -> {
            ChoiceWidget.choices(this).edit().putBoolean(String.valueOf(id),
                    choices.getCheckedRadioButtonId() == R.id.configuration_second).commit();
            ChoiceWidget.update(this, id);
            setResult(RESULT_OK, result);
            finish();
        });
        content.addView(ok);
        Button cancel = new Button(this);
        cancel.setId(R.id.configuration_cancel);
        cancel.setText(android.R.string.cancel);
        cancel.setOnClickListener(v -> finish());
        content.addView(cancel);
        setContentView(content);
    }
}
