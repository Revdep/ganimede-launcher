# Issue 205, rule 26: photos of the Home's folder pop-up at Android's 200 % font, where today the names break inside a word
# ("Camer a", "Settin gs"): a folder of the emulator's Camera, Chrome, Settings, SIM app, Play Store and Drive (the apps of
# photo 201-font200, no personal data) at 3 columns (the names shrink to one shared size) and at 5 columns (at the 60 % floor,
# the words still too wide end in "…"), and at 3 columns at 100 % (nothing changes).
# Not a test: run.sh skips it unless asked (ONLY=shots205); the photos are in $OUT, 205-*: main's build first
# (e2e/legacy/ganimede-main.apk), then this build over it. "Before" is local main:
# gh workflow run e2e.yml --ref <branch> --field only=shots205 --field legacy=<local main's commit>.
# The rule is FolderLookTest's (nameSize, wordsFit), not shell taps.
CAL205=com.google.android.calendar/com.android.calendar.AllInOneActivity
apps205() { # the folder's JSON app list: for each package pattern, in order, the first launcher activity matching it
  local comps p; comps=$(launcher_comps)
  for p in camera chrome '/com.android.settings' stk vending apps.docs; do grep -m1 -- "$p" <<<"$comps"; done \
    | grep -v "^$PK/" | sed 's/.*/"&"/' | paste -sd, -
}
case205() { # case205 photo-name columns
  seed string folder:fix205 "{\"name\":\"Sette\",\"where\":\"fav\",\"cols\":$2,\"icon\":44,\"apps\":[$APPS205]}" \
    string fav "$CAL205&#10;f:fix205"
  wait_until 10 settled
  popup_shot "$1"
}
photos205() { # photos205 prefix: the three photos of one build
  setting system font_scale 2.0
  case205 "$1-font200-3cols" 3
  case205 "$1-font200-5cols" 5
  A shell settings put system font_scale 1.0
  case205 "$1-font100-3cols" 3
}

step "Issue 205 photos: the Home's folder pop-up before (main's build) and after, at 200 % with 3 and 5 columns, at 100 % with 3"
APPS205=$(apps205)
[ "$(tr -cd , <<<"$APPS205" | wc -c)" -ge 2 ] && ok "folder apps: $APPS205" || ko "fewer than 3 of the emulator's apps found: $APPS205"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home
  photos205 205-before
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
photos205 205
for f in 205-before-font200-3cols 205-before-font200-5cols 205-before-font100-3cols 205-font200-3cols 205-font200-5cols 205-font100-3cols; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
