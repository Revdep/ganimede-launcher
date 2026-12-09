# Issue 248, spec point 7 (rule 26): photos only, no checks of the layout (ButtonOptionsButtonFlow checks it); the menu's
# new "button" glyph is seen only here (rule 23: no pixels in the tests).
# ONLY=shots248: gh workflow run e2e.yml --ref <branch> --field only=shots248 --field legacy=<local main's commit>
# The user's configuration of the first test (rule 25, ButtonEditorKit.seed: SEED194 and their button with their own image, here
# a plain test picture, no personal data), with the amber accent, not the green one. Before = local main's build (e2e/legacy),
# after = this build installed over it, the real update. By day and by night: the settings menu with the Pulsante Ganimede row
# and its icon in view, the Pulsante Ganimede page (the options button under the hint); by day, the sheet the button opens.
AMBER248=-605833 # 0xFFF6C177, an accent of the palette (SettingsLook.accents), as shots238
SEED248=("${SEED194[@]}" boolean fab true boolean fab_left false float fab_y 0.9 string fab_tap popup string fab_icon custom int accent "$AMBER248")
PIC248="$OUT/fab-icon-248.png"
night248() { A shell cmd uimode night "$1"; rm -f "$SCR"; wait_until 10 settled; } # night248 yes|no
photos248() { # photos248 before|after: the test picture written (seed keeps files/), by day, then by night
  local t
  A shell "run-as $PK sh -c 'mkdir -p files && cat > files/fab-icon.png'" < "$PIC248" || ko "248-$1: the test picture was not written"
  for t in day night; do
    night248 "$([ "$t" = night ] && echo yes || echo no)"
    seed "${SEED248[@]}"; wait_until 10 settled
    pg_settings || return 1
    scroll_find has "Pulsante Ganimede" && wait_until 10 settled || { ko "248-$1-$t: no Pulsante Ganimede row in the settings menu"; return 1; }
    shot "248-$1-$t-menu"
    stap "Pulsante Ganimede"; wait_until 10 eval 'rcx button_hint >/dev/null' && wait_until 10 settled \
      || { ko "248-$1-$t: the Pulsante Ganimede page did not open"; return 1; }
    shot "248-$1-$t-page"
    [ "$t" = day ] || continue
    tapid button_more "248-$1-sheet" && wait_until 10 eval 'rcx menu_sheet >/dev/null' && wait_until 10 settled \
      || { ko "248-$1: the button's sheet did not open"; return 1; }
    shot "248-$1-day-sheet"
    A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx menu_sheet >/dev/null'; wait_until 10 settled
  done
}

step "Issue 248 photos: the Pulsante Ganimede page, its sheet and the settings menu's icon, before (local main) and after, by day and by night in amber"
was248=$(A shell cmd uimode night | tr -d '\r' | awk '{print $NF}'); defer "A shell cmd uimode night ${was248:-auto}"
magick -size 192x192 xc:none -fill '#18C89A' -draw 'circle 96,96 96,1' "$PIC248" || ko "the test picture was not made"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: local main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || { ko "local main's build did not install"; return 1; }
  photos248 before
else
  ko "no $LEGACY_APK for the before photos"
fi
A install -r -d "$APK" >/dev/null || { ko "this build did not install over local main's"; return 1; }
photos248 after
A shell cmd uimode night "${was248:-auto}"
for f in 248-before-day-menu 248-before-day-page 248-before-day-sheet 248-before-night-menu 248-before-night-page \
  248-after-day-menu 248-after-day-page 248-after-day-sheet 248-after-night-menu 248-after-night-page; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
