# widgets add/remove
hostviews() { dump | grep -o 'class="android.appwidget.AppWidgetHostView"' | wc -l; }

step "Widgets: grant bind, add the Clock widget, remove it"
# Stopwatch: the Clock app's widgets Analog/Digital/World open a style screen of the Clock app (system UI, not driven here).
noclock
seed
A shell appwidget grantbind --package $PK
before=$(hostviews)
home_menu "Aggiungi widget"
tap "Aggiungi widget"   # the in-app picker lists "App · widget"
expect "Clock · Stopwatch" && tap "Clock · Stopwatch"
wait_until 10 eval '[ "$(hostviews)" -gt "$before" ]'
[ "$(hostviews)" -gt "$before" ] && ok "Stopwatch widget block appears on the home" || ko "no widget on the home after picking it"
pref stack | grep -q '[0-9]' && ok "the stack holds the widget" || ko "no widget id in the stack: $(pref stack)"
shot 152-widget-added
home_menu "Rimuovi un widget"; tap "Rimuovi un widget"
tap "Stopwatch"
wait_until 5 eval '[ "$(hostviews)" -le "$before" ]'
[ "$(hostviews)" -le "$before" ] && ok "Rimuovi un widget: the widget is gone" || ko "widget still on the home"
pref_lacks stack '[0-9]' && ok "the stack is empty again" || ko "widget still in the stack (or prefs unreadable)"
