# Issue 197, rule 26: photos of folder pop-ups on the user's configuration (the 184 seed): a 2-app folder at 4 columns (today's
# 80 % width, Specifica 4), a 12-app folder at 4 columns with today's height, the same with 2 rows, and with names hidden
# ("nessuno"). The CI emulator has about 4 launcher apps, so "12" is one row: the rows show on 4 apps in one column (Automatico,
# then 2 rows that scroll) and in two columns at 1 row.
# Not a test: run.sh skips it unless asked (ONLY=shots197); the photos are in $OUT: main's build first
# (e2e/legacy/ganimede-main.apk), then this build over it. "Before" is local main:
# gh workflow run e2e.yml --ref <branch> --field only=shots197 --field legacy=<local main's commit>.
SEED197=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true)
CAL197=com.google.android.calendar/com.android.calendar.AllInOneActivity
CLK197=com.google.android.deskclock/com.android.deskclock.DeskClock
CON197=com.google.android.contacts/com.android.contacts.activities.PeopleActivity
apps197() { # up to $1 launcher activities of the device as a folder's JSON app list (as 90-shots191)
  A shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | tr -d '\r' \
    | grep -oE '[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+' | grep -v "^$PK/" | sort -u | head -"$1" | sed 's/.*/"&"/' | paste -sd, -
}
popup197() { # popup197 photo-name: the Home's folder opened, at rest, photographed, closed
  wait_until 10 eval 'rcx folder_row >/dev/null' || { ko "no folder_row to open for $1"; return 1; }
  read -r fx fy <<<"$(rcx folder_row)"; A shell input tap "$fx" "$fy"
  wait_until 10 eval 'rcx folder_card >/dev/null' && wait_until 10 settled || ko "the pop-up of $1 did not open"
  shot "$1"
  A shell input keyevent KEYCODE_BACK
  wait_until 10 eval '! rcx folder_card >/dev/null' && wait_until 10 settled
}
case197() { # case197 photo-name columns extra-folder-json apps-json
  seed "${SEED197[@]}" string folder:fix "{\"name\":\"Fixture\",\"cols\":$2$3,\"apps\":[$4]}" string fav "$CAL197&#10;f:fix"
  wait_until 10 settled
  popup197 "$1"
}

step "Issue 197 photos: folder pop-ups before (main's build) and after: 2 apps, 12 apps, 12 apps at 2 rows, names hidden, rows on 4 apps"
small="\"$CLK197\",\"$CON197\""; big=$(apps197 12); four=$(apps197 4)
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home; wait_until 15 bpref line_positions_migrated
  case197 197-before-two 4 "" "$small"
  case197 197-before-many 4 "" "$big"
  case197 197-before-four-1col 1 "" "$four"
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
case197 197-two 4 "" "$small"
case197 197-many 4 "" "$big"
case197 197-many-2rows 4 ",\"rows\":2" "$big"
case197 197-many-nonames 4 ",\"label\":0" "$big"
case197 197-four-1col 1 "" "$four"
case197 197-four-1col-2rows 1 ",\"rows\":2" "$four"
case197 197-four-2cols-1row 2 ",\"rows\":1" "$four"
for f in 197-before-two 197-before-many 197-before-four-1col 197-two 197-many 197-many-2rows 197-many-nonames \
    197-four-1col 197-four-1col-2rows 197-four-2cols-1row; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
