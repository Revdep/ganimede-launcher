# Issue 194, rule 26: photos of Personalizza for the user's configuration (the 184 seed): the new editor with the clock tab and
# with the apps tab, each with the "More for" sheet open. Not a test: run.sh skips it unless asked (ONLY=shots194); the photos
# are in $OUT. Only this build is used, so the same section also photographs main's editor (the ids it lacks are skipped).
SEED194=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true)
tapid() { local x y; read -r x y <<<"$(rcx "$1")" && A shell input tap "$x" "$y"; } # tapid resource-id
# tab194 tab name: the tab picked (its column shows), photographed, then its "More for" sheet open, photographed, closed by Back
tab194() {
  tapid "settings_brick_$1" && wait_until 10 eval 'rcx magnet_handle >/dev/null'; wait_until 10 settled
  shot "194-$1"
  if tapid personalize_more; then
    wait_until 10 eval 'rcx menu_sheet >/dev/null'; wait_until 10 settled
    shot "194-$1-more"
    A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx menu_sheet >/dev/null'; wait_until 10 settled
  fi
}

step "Issue 194 photos: Personalizza with the clock tab and the apps tab, and the More for sheet of each"
seed "${SEED194[@]}"; wait_until 10 settled
pg_settings; stap "Personalizza"; wait_until 10 settled; wait_until 5 eval 'rcx preview_clock_mark >/dev/null'
shot 194-start
tab194 clock
tab194 apps
for f in 194-start 194-clock 194-clock-more 194-apps 194-apps-more; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
