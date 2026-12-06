# Issue 196, rule 26: photos only, with SEED194 and the user's button (colour instead of the private image).
# ONLY=shots196; before = local main da9ba9ea, not GitHub's last release:
# gh workflow run e2e.yml --ref <branch> --field only=shots196 --field legacy=da9ba9ea
# The old page has its options inline, no More sheet: its second photo opens the existing tap-action sheet.
# The after photos show the new page and its open More sheet. Behaviour belongs to ButtonFaderLayoutFlow, not shell taps.
SEED196=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true boolean fab true boolean fab_left false float fab_y 0.9 string fab_tap popup string fab_icon colour)
tapid196() { local x y; read -r x y <<<"$(rcx "$1")" && A shell input tap "$x" "$y"; }
scrolltap196() {
  local n
  for n in 0 1 2 3; do
    tapid196 "$1" && return 0
    _scroll
  done
  return 1
}
page196() {
  seed "${SEED196[@]}"; wait_until 10 settled
  pg_settings; stap "Pulsante Ganimede"; wait_until 10 settled
  wait_until 5 eval 'rcx settings_button_toggle >/dev/null'
}

step "Issue 196 photos: the user's button page and open sheet, before local main da9ba9ea and after"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: local main at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || { ko "local main did not install"; return 1; }
  page196
  shot 196-before-page
  # Old page has no More: open Tocco, scrolling the old page until its real row is visible.
  scrolltap196 settings_button_tap
  wait_until 5 eval 'rcx menu_sheet >/dev/null'; wait_until 10 settled
  shot 196-before-sheet
else
  ko "no $LEGACY_APK for the before photos"
fi
A install -r -d "$APK" >/dev/null || { ko "this build did not install over local main"; return 1; }
page196
shot 196-after-page
scrolltap196 button_more
wait_until 5 eval 'rcx menu_sheet >/dev/null'; wait_until 10 settled
shot 196-after-sheet
A shell input keyevent KEYCODE_BACK
for f in 196-before-page 196-before-sheet 196-after-page 196-after-sheet; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
