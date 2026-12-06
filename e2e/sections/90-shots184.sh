# Issue 184, rule 26: photos of the user's real configuration (MagnetStartFlow's seed, the favourites of the fixture) before and
# after the update from main's build. Not a test: run.sh skips it unless asked (ONLY=shots184); the photos are in $OUT.
SEED=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true)

step "Issue 184 photos: the user's Home before and after the update"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ ! -f "$LEGACY_APK" ]; then ko "no $LEGACY_APK"; else
  A install -r -d "$LEGACY_APK" >/dev/null || ko "main's build did not install"
  start_home; wait_until 15 bpref line_positions_migrated
  seed "${SEED[@]}"; wait_until 10 settled
  shot 184-before-home
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  start_home; shot 184-after-home
  pg_settings; stap "Personalizza"; wait_until 10 settled; wait_until 5 eval 'rcx preview_clock_mark >/dev/null'
  shot 184-after-preview
  p=$(rcx preview_clock_mark) || { ko "no preview_clock_mark to select"; return 1; }
  read -r cx0 cy0 <<<"$p"; A shell input tap $p; wait_until 5 eval 'rcx magnet_handle >/dev/null'; wait_until 10 settled
  shot 184-after-selected
  p=$(rcx preview_line) || { ko "no preview_line to drag the clock to"; return 1; }
  read -r lx0 ly0 <<<"$p"
  A shell input motionevent DOWN "$cx0" "$cy0"
  for i in 1 2 3; do mv_to $((cx0 + i * 12)) $((cy0 + i * 12)); done # the finger stays down: the guides are the photo
  shot 184-after-drag-guides
  for i in 1 2 3 4; do mv_to $((cx0 + (lx0 - cx0) * i / 4)) $((cy0 + (ly0 - cy0) * i / 4)); done
  shot 184-after-drag-red
  A shell input motionevent UP $lx0 $ly0
  wait_until 10 settled
  if p=$(rcx settings_undo); then A shell input tap $p; wait_until 5 settled; fi
  for f in before-home after-home after-preview after-selected after-drag-guides after-drag-red; do
    [ -s "$OUT/184-$f.png" ] && ok "photo 184-$f.png taken" || ko "no photo 184-$f.png"
  done
fi
