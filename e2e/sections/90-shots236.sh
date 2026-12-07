# Issue 236, rule 26: photos of the user's configuration (the 184 seed, no personal data) with the search opened empty.
# Before (main's build): only the folder that is not a favourite. After (this build): the folder, then «App installate di
# recente» with the fixture app, installed by this section, at the top. Not a test: run.sh skips it unless asked (ONLY=shots236);
# the photos are in $OUT, 236-*: gh workflow run e2e.yml --ref <branch> --field only=shots236 --field legacy=<local main's commit>.
SEED236=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true
  string folder:zeta '{"name":"Zeta","apps":["com.google.android.deskclock/com.android.deskclock.DeskClock","com.google.android.contacts/com.android.contacts.activities.PeopleActivity"]}'
  string folder:alfa '{"name":"Alfa","apps":["com.google.android.calendar/com.android.calendar.AllInOneActivity","com.google.android.contacts/com.android.contacts.activities.PeopleActivity"]}'
  string fav "com.google.android.calendar/com.android.calendar.AllInOneActivity&#10;f:zeta")
search236() { # search236 photo: the user's Home seeded, the search opened by a swipe up with the field empty, photographed
  seed "${SEED236[@]}"; wait_until 10 settled
  open_drawer; wait_until 10 settled
  shot "$1"
}

step "Issue 236 photos: the empty search before (main's build) and after (folders, then the apps installed in the last 7 days)"
icons_fixture # installed now: the most recent app on the device
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home; search236 236-before
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
search236 236-after
rcx app_recent_section >/dev/null && ok "after: the recent section is on screen" || ko "after: no app_recent_section on screen"
for f in 236-before 236-after; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
