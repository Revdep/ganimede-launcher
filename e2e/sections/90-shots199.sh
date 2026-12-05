# Issue 199, rule 26: photos of a folder pop-up opening, frame after frame, on the user's configuration (the 184 seed): the
# favourite folder Zeta from the Home, then the folder Alfa from the empty search (191), its keyboard up. The animations run
# ten times slower only while the frames are taken (animator_duration_scale 10, back to the run's value after).
# Not a test: run.sh skips it unless asked (ONLY=shots199); the photos are in $OUT: main's build first
# (e2e/legacy/ganimede-main.apk), then this build over it. "Before" is local main:
# gh workflow run e2e.yml --ref <branch> --field only=shots199 --field legacy=<local main's commit>.
SEED199=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true)
CAL199=com.google.android.calendar/com.android.calendar.AllInOneActivity
APPS199="\"$CAL199\",\"com.google.android.deskclock/com.android.deskclock.DeskClock\",\"com.google.android.contacts/com.android.contacts.activities.PeopleActivity\""
frames199() { # frames199 photo-name x y: taps there with the animations slowed, takes four frames back to back, closes the pop-up
  setting global animator_duration_scale 10
  A shell input tap "$2" "$3"
  local i; for i in 1 2 3 4; do shot "$1-$i"; done # back to back: each screencap is a few hundred ms of the 2.5 s opening
  A shell settings put global animator_duration_scale "${ANIM:-0}"
  wait_until 10 eval 'rcx folder_card >/dev/null' && wait_until 10 settled || ko "the pop-up of $1 did not open"
  A shell input keyevent KEYCODE_BACK
  wait_until 10 eval '! rcx folder_card >/dev/null' && wait_until 10 settled
}
case199() { # case199 prefix: the Home's favourite folder, then the empty search's Alfa
  seed "${SEED199[@]}" string folder:zeta "{\"name\":\"Zeta\",\"where\":\"fav\",\"apps\":[$APPS199]}" \
    string folder:alfa "{\"name\":\"Alfa\",\"apps\":[$APPS199]}" string fav "$CAL199&#10;f:zeta"
  wait_until 10 settled
  wait_until 10 eval 'rcx folder_row >/dev/null' || { ko "no favourite folder on the Home for $1"; return 1; }
  read -r fx fy <<<"$(rcx folder_row)"; frames199 "$1-home" "$fx" "$fy"
  open_drawer; wait_until 10 settled
  local alfa; alfa=$(cx desc:Alfa) || { ko "the empty search does not list Alfa for $1"; return 1; }
  read -r fx fy <<<"$alfa"
  frames199 "$1-search" "$fx" "$fy"
}

step "Issue 199 photos: a folder pop-up opening from its icon, before (main's build) and after: from the Home, from the empty search"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home; wait_until 15 bpref line_positions_migrated
  case199 199-before
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
case199 199
for p in 199-before-home 199-before-search 199-home 199-search; do
  for i in 1 2 3 4; do [ -s "$OUT/$p-$i.png" ] && ok "photo $p-$i.png taken" || ko "no photo $p-$i.png"; done
done
