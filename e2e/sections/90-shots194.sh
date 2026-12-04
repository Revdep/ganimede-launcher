# Issue 194, rule 26: photos of Personalizza for the user's configuration (the 184 seed): the new editor with the clock tab and
# with the apps tab, each with the "More for" sheet open. Not a test: run.sh skips it unless asked (ONLY=shots194); the photos
# are in $OUT: main's editor first (e2e/legacy/ganimede-main.apk), then this build over it. "Before" is local main, not GitHub's
# (the last release): gh workflow run e2e.yml --ref <branch> --field only=shots194 --field legacy=<local main's commit>.
SEED194=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true)
tapid() { local x y; read -r x y <<<"$(rcx "$1")" && A shell input tap "$x" "$y"; } # tapid resource-id
# tabin id: the tabs are a strip that scrolls sideways; swipes it until the tab is whole on screen (a tab out of view is not even in the
# dump), then taps it
tabin() {
  local n=0 x y t
  while [ $n -lt 8 ]; do
    if read -r x y <<<"$(rcx "$1")" && [ "$x" -gt 80 ] && [ "$x" -lt $((W - 80)) ]; then A shell input tap "$x" "$y"; return 0; fi
    for t in screen clock line apps alpha media event; do read -r x y <<<"$(rcx "settings_brick_$t")" && break; done
    [ -n "$y" ] && A shell input swipe $((W - 100)) "$y" 100 "$y" 300
    rm -f "$SCR"; n=$((n + 1))
  done
  return 1
}
# tab194 tab name: the tab picked (its column shows), photographed, then its "More for" sheet open, photographed, closed by Back
tab194() {
  tabin "settings_brick_$1" && wait_until 10 eval 'rcx magnet_handle >/dev/null'; wait_until 10 settled
  shot "194-$1"
  if tapid personalize_more; then
    wait_until 10 eval 'rcx menu_sheet >/dev/null'; wait_until 10 settled
    shot "194-$1-more"
    A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx menu_sheet >/dev/null'; wait_until 10 settled
  fi
}

step "Issue 194 photos: Personalizza before (main's build) and after, with the clock tab, the apps tab and the More for sheet of each"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then # before: main's editor on the same Home, over which this build is then installed (as 90-shots184)
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home; wait_until 15 bpref line_positions_migrated
  seed "${SEED194[@]}"; wait_until 10 settled
  pg_settings; stap "Personalizza"; wait_until 10 settled; wait_until 5 eval 'rcx preview_clock_mark >/dev/null'
  shot 194-before-start
  tapid preview_clock_mark; wait_until 5 eval 'rcx magnet_handle >/dev/null'; wait_until 10 settled
  shot 194-before-clock
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home
else ko "no $LEGACY_APK"; fi
seed "${SEED194[@]}"; wait_until 10 settled
pg_settings; stap "Personalizza"; wait_until 10 settled; wait_until 5 eval 'rcx preview_clock_mark >/dev/null'
shot 194-start
tab194 clock
tab194 apps
for f in 194-before-start 194-before-clock 194-start 194-clock 194-clock-more 194-apps 194-apps-more; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
