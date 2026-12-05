# Issue 212, rule 26: photos of the Rows tile against the pop-up, on the user's words (no personal data): a folder of 12 neutral
# shortcuts ("App 1".."App 12") at 2 columns and 6 rows, its pop-up and "Personalizza cartella"; then 2 steps of Columns to 4
# in the sheet (the tile must say 3, as the pop-up draws), that pop-up; and the folders' sheet (Impostazioni › Personalizza ›
# Altro › Cartelle) at 2 columns x 6 rows, whose sample must show 6 rows.
# Not a test: run.sh skips it unless asked (ONLY=shots212); the photos are in $OUT, 212-*: main's build first
# (e2e/legacy/ganimede-main.apk), then this build over it. "Before" is local main:
# gh workflow run e2e.yml --ref <branch> --field only=shots212 --field legacy=<local main's commit>.
# The rule is FolderLookTest's (maxRows of the real card, rowsLimit, clampRows, sampleApps, lowersRows), not shell taps.
CAL212=com.google.android.calendar/com.android.calendar.AllInOneActivity
APPS212=$(for i in $(seq 1 12); do printf '"s:org.ganimede.e2e|a%d|App %d"\n' "$i" "$i"; done | paste -sd, -)
tapid212() { # tapid212 resource-id: taps the view, scrolling up to three times to find it
  local n x y
  for n in 0 1 2 3; do
    read -r x y <<<"$(rcx "$1")" && { A shell input tap "$x" "$y"; return 0; }
    _scroll
  done
  return 1
}
sheet212() { # sheet212 prefix: the folder's sheet at 2 columns, photographed, Columns + twice (to 4), photographed, closed by Back
  local fx fy
  wait_until 10 eval 'rcx folder_row >/dev/null' || { ko "no folder_row for $1"; return 1; }
  read -r fx fy <<<"$(rcx folder_row)"; A shell input swipe "$fx" "$fy" "$fx" "$fy" 1000
  wait_until 5 eval 'rcx menu_customize_folder >/dev/null' && tapid212 menu_customize_folder || { ko "no Personalizza cartella for $1"; return 1; }
  wait_until 10 eval 'rcx folder_look_content >/dev/null' && wait_until 10 settled || { ko "Personalizza cartella did not open for $1"; return 1; }
  shot "$1-sheet-2cols"
  tapid212 folder_fader_columns && wait_until 10 settled || ko "no Columns tile for $1"
  tapid212 magnet_size_plus && wait_until 10 settled && tapid212 magnet_size_plus && wait_until 10 settled || ko "no + for $1"
  shot "$1-sheet-4cols"
  A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx folder_look_content >/dev/null'; wait_until 10 settled
}
global212() { # global212 photo-name: the folders' sheet, photographed
  pg_settings; stap "Personalizza"; wait_until 10 settled
  tapid212 personalize_more && wait_until 10 eval 'rcx settings_folders >/dev/null' && tapid212 settings_folders \
    || { ko "no Cartelle row for $1"; return 1; }
  wait_until 10 eval 'rcx folder_look_preview >/dev/null' && wait_until 10 settled || { ko "the folders' sheet did not open for $1"; return 1; }
  shot "$1" # the next photo restarts the Home (start_home), Settings goes with it
}
photos212() { # photos212 prefix: the five photos of one build
  seed int folder_cols 2 int folder_rows 6 \
    string folder:dodici "{\"name\":\"Dodici\",\"where\":\"fav\",\"cols\":2,\"rows\":6,\"apps\":[$APPS212]}" string fav "$CAL212&#10;f:dodici"
  wait_until 10 settled
  popup_shot "$1-popup-2cols"
  sheet212 "$1"
  popup_shot "$1-popup-4cols"
  global212 "$1-folders"
}

step "Issue 212 photos: Rows tile and pop-up before (main's build) and after, 12 apps at 2 then 4 columns, the folders' sheet at 2 x 6"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home
  photos212 212-before
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
photos212 212
for p in 212-before 212; do
  for f in popup-2cols sheet-2cols sheet-4cols popup-4cols folders; do
    [ -s "$OUT/$p-$f.png" ] && ok "photo $p-$f.png taken" || ko "no photo $p-$f.png"
  done
done
