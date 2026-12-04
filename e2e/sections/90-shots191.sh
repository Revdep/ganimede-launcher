# Issues 191 and 192, rule 26: photos of the user's configuration (the 184 seed) for the empty search with folders, and for the
# folder pop-up from the Home and from the A-Z list. Not a test: run.sh skips it unless asked (ONLY=shots191); the photos are
# in $OUT. Only this build is used, so the same section runs on a branch from before (main) and on the new one.
SEED191=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true)
CAL191=com.google.android.calendar/com.android.calendar.AllInOneActivity
CLK191=com.google.android.deskclock/com.android.deskclock.DeskClock
CON191=com.google.android.contacts/com.android.contacts.activities.PeopleActivity
# Up to $1 launcher activities of the device ("package/class") as the JSON list of a folder's apps. The brief listing puts the
# component on an indented line after a "priority=..." line, so the components are picked out of the text, not matched by line.
device_apps() {
  A shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | tr -d '\r' \
    | grep -oE '[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+' | grep -v "^$PK/" | sort -u | head -"$1" | sed 's/.*/"&"/' | paste -sd, -
}
# The Home's folder (the only folder_row on it) opened and at rest, photographed, closed again.
popup191() { # popup191 name
  wait_until 10 eval 'rcx folder_row >/dev/null' || { ko "no folder_row to open for $1"; return 1; }
  read -r fx fy <<<"$(rcx folder_row)"; A shell input tap "$fx" "$fy"
  wait_until 10 eval 'rcx folder_card >/dev/null' && wait_until 10 settled || ko "the pop-up of $1 did not open"
  shot "$1"
  A shell input keyevent KEYCODE_BACK
  wait_until 10 eval '! rcx folder_card >/dev/null' && wait_until 10 settled
}
folder191() { # folder191 name apps-json  -> the folder's JSON
  echo "{\"name\":\"$1\",\"apps\":[$2]}"
}

step "Issue 191/192 photos: the empty search, then a small and a full folder pop-up from the Home and one from the A-Z list"
big=$(device_apps 14); nbig=$(grep -o '"' <<<"$big" | wc -l); nbig=$((nbig / 2))
echo "  ($nbig apps for the full folder)"
[ "$nbig" -ge 12 ] && ok "the device has $nbig launcher apps for the full folder" || ko "only $nbig launcher apps on the device for the full folder, 12 wanted"
small="\"$CLK191\",\"$CON191\""

# 1. the search opened by a swipe up, the field empty: two folders, one a favourite and one not
seed "${SEED191[@]}" string folder:zeta "$(folder191 Zeta "$small")" string folder:alfa "$(folder191 Alfa "\"$CAL191\",\"$CON191\"")" \
  string fav "$CAL191&#10;f:zeta"; wait_until 10 settled
open_drawer; wait_until 10 settled
shot 191-search-empty

# 2. a small folder (2 apps) opened from the Home
seed "${SEED191[@]}" string folder:fix "$(folder191 Fixture "$small")" string fav "$CAL191&#10;f:fix"; wait_until 10 settled
popup191 192-popup-small-home

# 3. a full folder (12 or more apps) opened from the Home: the 50 % height, the apps scrolling inside
seed "${SEED191[@]}" string folder:fix "$(folder191 Fixture "$big")" string fav "$CAL191&#10;f:fix"; wait_until 10 settled
popup191 192-popup-many-home

# 4. the folder (not a favourite) opened from the bottom of the A-Z list
seed "${SEED191[@]}" string folder:fix "$(folder191 Fixture "$big")" string fav "$CAL191"; wait_until 10 settled
list_bottom
wait_until 10 eval 'rcx folder_row >/dev/null' || ko "no folder_row at the bottom of the A-Z list"
read -r fx fy <<<"$(rcx folder_row)"; A shell input tap "$fx" "$fy"
wait_until 10 eval 'rcx folder_card >/dev/null' && wait_until 10 settled || ko "the pop-up from the list did not open"
shot 192-popup-list

for f in 191-search-empty 192-popup-small-home 192-popup-many-home 192-popup-list; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
