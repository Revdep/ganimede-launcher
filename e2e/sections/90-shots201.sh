# Issue 201, rule 26: photos of "Personalizza cartella" on a realistic folder, no personal data: "Sette", 7 launcher apps of
# the emulator, its own 3 columns, 44 dp icons and opacity 79. The folder's sheet by day and by night, the folders' global
# one (Impostazioni › Personalizza › Altro › Cartelle) and the folder's sheet at Android's 200 % font.
# Not a test: run.sh skips it unless asked (ONLY=shots201); the photos are in $OUT, 201-*: main's build first
# (e2e/legacy/ganimede-main.apk: today's dialog and Cartelle page), then this build over it. "Before" is local main:
# gh workflow run e2e.yml --ref <branch> --field only=shots201 --field legacy=<local main's commit>.
# Behaviour belongs to FolderCustomizeFaderFlow, not to shell taps.
CAL201=com.google.android.calendar/com.android.calendar.AllInOneActivity
tapid201() { # tapid201 resource-id: taps the view, scrolling the page or sheet up to three times to find it
  local n x y
  for n in 0 1 2 3; do
    read -r x y <<<"$(rcx "$1")" && { A shell input tap "$x" "$y"; return 0; }
    _scroll
  done
  return 1
}
seed201() { # the Home with Calendar and the folder "Sette" in the favourites
  local apps; apps=$(launcher_comps | grep -v "^$PK/" | head -7 | sed 's/.*/"&"/' | paste -sd, -)
  seed string folder:sette "{\"name\":\"Sette\",\"where\":\"fav\",\"cols\":3,\"icon\":44,\"alpha\":79,\"apps\":[$apps]}" \
    string fav "$CAL201&#10;f:sette"
  wait_until 10 settled
}
night201() { A shell cmd uimode night "$1"; rm -f "$SCR"; wait_until 10 settled; } # night201 yes|no
sheet201() { # sheet201 photo-name: the folder long-pressed, "Personalizza cartella", at rest, photographed, closed by Back
  local fx fy
  wait_until 10 eval 'rcx folder_row >/dev/null' || { ko "no folder_row for $1"; return 1; }
  read -r fx fy <<<"$(rcx folder_row)"; A shell input swipe "$fx" "$fy" "$fx" "$fy" 1000
  wait_until 5 eval 'rcx menu_customize_folder >/dev/null' && tapid201 menu_customize_folder || { ko "no Personalizza cartella for $1"; return 1; }
  wait_until 10 eval 'rcx folder_look_content >/dev/null' && wait_until 10 settled || { ko "Personalizza cartella did not open for $1"; return 1; }
  shot "$1"
  A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx folder_look_content >/dev/null'; wait_until 10 settled
}
global201() { # global201 photo-name: Impostazioni › Personalizza › Altro › Cartelle (today's page, or the folders' sheet), photographed
  pg_settings; stap "Personalizza"; wait_until 10 settled
  tapid201 personalize_more && wait_until 10 eval 'rcx settings_folders >/dev/null' && tapid201 settings_folders \
    || { ko "no Cartelle row for $1"; return 1; }
  wait_until 10 eval 'rcx folder_background_automatic >/dev/null' && wait_until 10 settled || { ko "the folders' values did not open for $1"; return 1; }
  shot "$1" # the next photo restarts the Home (start_home), Settings goes with it
}
photos201() { # photos201 prefix: the four photos of one build
  seed201
  night201 no; sheet201 "$1-day"
  night201 yes; sheet201 "$1-night"
  night201 no; global201 "$1-folders"
  setting system font_scale 2.0 && start_home && sheet201 "$1-font200"
  A shell settings put system font_scale 1.0; start_home
}

step "Issue 201 photos: Personalizza cartella before (main's build) and after, by day, by night, the folders' sheet and at 200 %"
was201=$(A shell cmd uimode night | tr -d '\r' | awk '{print $NF}'); defer "A shell cmd uimode night ${was201:-auto}"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home
  photos201 201-before
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
photos201 201
A shell cmd uimode night "${was201:-auto}"
for f in 201-before-day 201-before-night 201-before-folders 201-before-font200 201-day 201-night 201-folders 201-font200; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
