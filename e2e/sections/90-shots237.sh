# Issue 237, rule 26: photos of folder widgets (issue 198's fixture, no personal data): the folder "Alfa" (Calendar, Clock and the
# fixture's wide widget, added through the UI) and a destination folder "Beta", the widget panel on. Before (main's build): the
# widget's menu has only "Rimuovi widget". After (this build): the three entries, the height handle, the "Sposta in…" sheet,
# the widget first in Beta, the panel's edit mode with "Sposta in…", and the question with the panel off.
# Not a test: run.sh skips it unless asked (ONLY=shots237); the photos are in $OUT, 237-*: main's build first
# (e2e/legacy/ganimede-main.apk), then this build over it (the widget's id stays bound to Ganimede's host):
# gh workflow run e2e.yml --ref <branch> --field only=shots237 --field legacy=<local main's commit>.
CONT237=com.google.android.contacts/com.android.contacts.activities.PeopleActivity
APPS237="\"$CAL\",\"com.google.android.deskclock/com.android.deskclock.DeskClock\""
seed237() { # seed237 widgets-of-Alfa(JSON list) panel(true|false): both folders in the favourites, the panel switched
  seed boolean panel_enabled "$2" \
    string folder:alfa "{\"name\":\"Alfa\",\"where\":\"fav\",\"apps\":[$APPS237],\"widgets\":[$1]}" \
    string folder:beta "{\"name\":\"Beta\",\"where\":\"fav\",\"apps\":[\"$CONT237\"]}" \
    string fav "$CAL&#10;f:alfa&#10;f:beta"
  wait_until 10 settled
}
open237() { # open237 name: that folder's pop-up open and at rest
  tap "$1" && wait_until 10 eval 'rcx folder_card >/dev/null' && wait_until 10 settled || ko "the pop-up of $1 did not open"
}
menu237() { # menu237: a long press on the open pop-up's widget, its menu open
  local p
  p=$(rcx folder_widget) || { ko "no folder_widget in the pop-up"; return 1; }
  hold $p; wait_until 5 eval 'rcx menu_sheet >/dev/null' && wait_until 10 settled || ko "the widget's menu did not open"
}
folder237() { pref folder:alfa | sed 's/&quot;/"/g'; } # Alfa's JSON as saved: the prefs file escapes its quotes
add237() { # add237: the fixture's wide widget added to Alfa through "Modifica pop-up" › "Aggiungi widget"; its id in id237
  seed237 "" true
  A shell appwidget grantbind --package $PK 2>&1 | grep -q "No shell command" && ko "appwidget grantbind is not available" # as WidgetPanelKit.bind
  open237 Alfa; tap "✎ Modifica pop-up"; tapid menu_add_widget
  wait_until 10 eval 'rcx widget_picker_list >/dev/null' || { ko "the widget list did not open"; return 1; }
  stap "Fixture · Wide widget fixture"
  wait_until 15 eval 'folder237 | grep -q "\"widgets\":\[[^]]"'
  id237=$(folder237 | sed -n 's/.*"widgets":\["\{0,1\}\([0-9][0-9]*\).*/\1/p')
}
after237() { # after237 id: the six photos of this build; each starts from a fresh seed
  local id=$1 p
  seed237 "$id" true; open237 Alfa; menu237 && shot 237-menu
  tapid menu_resize_widget && wait_until 10 eval 'rcx widget_panel_handle >/dev/null' && wait_until 10 settled && shot 237-resize \
    || ko "no height handle after Ridimensiona"
  seed237 "$id" true; open237 Alfa; menu237 && tapid menu_move_widget "Sposta in…" \
    && wait_until 10 eval 'rcx menu_move_to_panel >/dev/null' && wait_until 10 settled && shot 237-move-sheet \
    || ko "no destination sheet"
  tap Beta && wait_until 10 eval '! rcx menu_move_to_panel >/dev/null'
  start_home; open237 Beta; shot 237-moved
  rcx folder_widget >/dev/null && ok "the widget is in Beta" || ko "no widget in Beta after the move"
  menu237 && tapid menu_move_widget "Sposta in…" && tapid menu_move_to_panel # on to the panel, to photograph its edit mode
  start_home
  A shell input swipe $((W / 2)) $FREE_Y $((W / 10)) $FREE_Y 150
  wait_until 10 eval 'rcx widget_panel_cell >/dev/null' && p=$(rcx widget_panel_cell) || { ko "no widget in the panel"; return 1; }
  hold $p; wait_until 10 eval 'rcx widget_panel_move_out >/dev/null' && wait_until 10 settled && shot 237-panel-edit \
    || ko "no Sposta in… in the panel's edit mode"
  seed237 "$id" false; open237 Alfa; menu237 && tapid menu_move_widget "Sposta in…" && tapid menu_move_to_panel
  wait_until 10 eval 'rcx ask_positive >/dev/null' && wait_until 10 settled && shot 237-panel-off || ko "no question with the panel off"
}

step "Issue 237 photos: a folder widget's menu before (main's build) and after (Ridimensiona, Sposta in…, the panel)"
icons_fixture
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home
  add237
  [ -n "$id237" ] && ok "the fixture widget $id237 is in Alfa" || ko "no widget in Alfa: $(folder237)"
  seed237 "$id237" true; open237 Alfa; menu237 && shot 237-before-menu
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
after237 "$id237"
for f in before-menu menu resize move-sheet moved panel-edit panel-off; do
  [ -s "$OUT/237-$f.png" ] && ok "photo 237-$f.png taken" || ko "no photo 237-$f.png"
done
