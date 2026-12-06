# Issue 185, rule 26: photos of the user's configuration (the 184 seed) with one fixture folder of two fixture apps among the
# favourites, before and after the update from main's build. Not a test: run.sh skips it unless asked (ONLY=shots185); the photos are in $OUT.
SEED185=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true
  string folder:fix '{"name":"Fixture","where":"fav","apps":["com.google.android.deskclock/com.android.deskclock.DeskClock","com.google.android.contacts/com.android.contacts.activities.PeopleActivity"]}'
  string fav 'com.google.android.calendar/com.android.calendar.AllInOneActivity&#10;f:fix')
step "Issue 185 photos: a folder among the favourites, before and after the update, then taken out of the favourites"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ ! -f "$LEGACY_APK" ]; then ko "no $LEGACY_APK"; else
  A install -r -d "$LEGACY_APK" >/dev/null || ko "main's build did not install"
  start_home; wait_until 15 bpref line_positions_migrated
  seed "${SEED185[@]}"; wait_until 10 settled
  shot 185-before-home
  list_bottom; shot 185-before-list-bottom
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home; shot 185-after-home
  list_bottom; shot 185-after-list-bottom
  A shell input keyevent KEYCODE_HOME; wait_until 10 focus; wait_until 10 settled
  # the names are hidden on the Home: the folder is found by its id, and so is the menu's favourite row
  wait_until 10 eval 'rcx folder_row >/dev/null' && p=$(rcx folder_row) || { ko "no folder_row on the home"; return 1; }
  hold $p; wait_until 5 eval 'rcx menu_favourite >/dev/null'
  shot 185-after-folder-menu
  wait_until 10 eval 'rcx menu_favourite >/dev/null' || { ko "no menu_favourite to tap for the folder menu"; return 1; } # an open menu does not scroll
  tapid menu_favourite || return 1; wait_until 10 settled
  wait_until 10 pref_lacks fav "f:fix" && ok "the folder left the favourites" || ko "f:fix is still in fav: $(pref fav)"
  shot 185-after-removed-home
  list_bottom; shot 185-after-removed-list-bottom
  for f in before-home before-list-bottom after-home after-list-bottom after-folder-menu after-removed-home after-removed-list-bottom; do
    [ -s "$OUT/185-$f.png" ] && ok "photo 185-$f.png taken" || ko "no photo 185-$f.png"
  done
fi
