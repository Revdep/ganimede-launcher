# Issue 238, spec point 7 (rule 26): photos of Personalizza on the user's configuration (SEED194), before and after the options
# button: the clock, apps and screen tabs with the button, the Whole screen sheet open, the Cartelle and Temi tabs, the Themes page
# and the folders' sheet opened from the button; then by night with the amber accent (not green), clock and apps tabs.
# Not a test: run.sh skips it unless asked (ONLY=shots238); the photos are in $OUT, 238-*: local main's build first
# (e2e/legacy/ganimede-main.apk: no Cartelle/Temi tabs, their rows in the Whole screen sheet), then this build over it:
# gh workflow run e2e.yml --ref <branch> --field only=shots238 --field legacy=<local main's commit>.
# Behaviour belongs to PersonalizeOptionsButtonFlow, not to shell taps.
AMBER238=-605833 # 0xFFF6C177, an accent of the palette (SettingsLook.accents)
night238() { A shell cmd uimode night "$1"; rm -f "$SCR"; wait_until 10 settled; } # night238 yes|no
open238() { # open238 [setp's settings ...]: SEED194 (and the given ones), Settings › Personalizza at rest
  seed "${SEED194[@]}" "$@"; wait_until 10 settled
  pg_settings; stap "Personalizza"; wait_until 10 settled; wait_until 5 eval 'rcx personalize_more >/dev/null'
}
tab238() { # tab238 photo-name tab: the tab picked (the button under it), photographed
  tabin "settings_brick_$2" || { ko "no tab $2 for $1"; return 1; }
  wait_until 10 settled; shot "$1"
}
open238in() { # open238in photo-name view-id [text]: the button tapped, what it opens (known by view-id, and by a text of its own when
  # given) at rest, photographed, closed by Back
  tapid personalize_more "$1" || return 1
  wait_until 10 eval "rcx $2 >/dev/null" && wait_until 10 settled || { ko "$2 did not open for $1"; return 1; }
  [ -z "${3:-}" ] || wait_until 5 has "$3" || { ko "$1: what opened is not the sheet with “$3”"; A shell input keyevent KEYCODE_BACK; return 1; }
  shot "$1"
  A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx '"$2"' >/dev/null'; wait_until 10 settled
}
row238() { # row238 photo-name row-id view-id: in the Whole screen sheet (main's build), the row tapped, what it opens photographed
  tabin settings_brick_screen && tapid personalize_more "$1" && wait_until 10 eval 'rcx menu_sheet >/dev/null' && tapid "$2" "$1" || return 1
  wait_until 10 eval "rcx $3 >/dev/null" && wait_until 10 settled || { ko "$3 did not open for $1"; return 1; }
  shot "$1"
}
photos238() { # photos238 prefix before|after: one build's photos
  open238
  tab238 "$1-clock" clock
  tab238 "$1-apps" apps
  tab238 "$1-screen" screen && open238in "$1-screen-sheet" menu_sheet "Uso con la mano sinistra" # the Whole screen sheet, not the last tab's
  if [ "$2" = after ]; then
    tab238 "$1-folders-tab" folders && open238in "$1-folders-sheet" folder_look_content
    tab238 "$1-themes-tab" look && open238in "$1-themes-page" settings_themes_title
  else # before 238: Temi and Cartelle are rows of the Whole screen sheet
    open238; row238 "$1-folders-sheet" settings_folders folder_look_content
    open238; row238 "$1-themes-page" settings_themes settings_themes_title
  fi
  night238 yes
  open238 int accent "$AMBER238"
  tab238 "$1-night-amber-clock" clock
  tab238 "$1-night-amber-apps" apps
  [ "$2" = after ] && tab238 "$1-night-amber-themes-tab" look
  night238 no
}

step "Issue 238 photos: Personalizza before (local main) and after, the options button, the Whole screen sheet, Cartelle and Temi, by night in amber"
was238=$(A shell cmd uimode night | tr -d '\r' | awk '{print $NF}'); defer "A shell cmd uimode night ${was238:-auto}"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home
  photos238 238-before before
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
photos238 238 after
A shell cmd uimode night "${was238:-auto}"
for f in 238-before-clock 238-before-apps 238-before-screen 238-before-screen-sheet 238-before-folders-sheet 238-before-themes-page \
  238-before-night-amber-clock 238-before-night-amber-apps 238-clock 238-apps 238-screen 238-screen-sheet 238-folders-tab \
  238-folders-sheet 238-themes-tab 238-themes-page 238-night-amber-clock 238-night-amber-apps 238-night-amber-themes-tab; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
