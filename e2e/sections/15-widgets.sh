# widget panel
hostviews() { dump | grep -o 'class="android.appwidget.AppWidgetHostView"' | wc -l; }

step "Widgets: the Home has no strip; the panel adds and shows the Clock widget"
# Stopwatch: the Clock app's widgets Analog/Digital/World open a style screen of the Clock app (system UI, not driven here).
noclock
seed
A shell appwidget grantbind --package $PK
before=$(hostviews)
[ "$before" = 0 ] && ok "the Home has no widget strip" || ko "the Home already contains $before widget host views"
A shell input swipe $((W - 120)) 1900 180 1900 300
expect "Widget"
read -r addx addy <<<"$(cx "desc:Aggiungi widget")"
ints "$addx" "$addy" && A shell input tap "$addx" "$addy" || ko "the panel has no Aggiungi widget button"
expect "Aggiungi widget" # the in-app picker lists "App · widget"
expect "Clock · Stopwatch" && tap "Clock · Stopwatch"
wait_until 10 eval '[ "$(hostviews)" -gt "$before" ]'
[ "$(hostviews)" -gt "$before" ] && ok "Stopwatch appears in the widget panel" || ko "no widget in the panel after picking it"
pref stack | grep -q '[0-9]' && ok "the stack holds the widget" || ko "no widget id in the stack: $(pref stack)"
shot 152-widget-added
A shell input keyevent KEYCODE_BACK
wait_until 5 eval '[ "$(hostviews)" -eq 0 ]'
[ "$(hostviews)" = 0 ] && ok "closing the panel detaches its widget from the Home" || ko "a widget host view remains on the Home"
