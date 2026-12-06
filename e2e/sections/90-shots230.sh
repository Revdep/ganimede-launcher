# Issue 230, rule 26: photos of the badge on the user's kind of setup (the 184 seed, no badge_* key saved), no personal data.
# Before (main's build, "Colore secondo il numero" on by default): the Home with the fixture's badge at 2 and at 6, two band
# colours. After the real update path (this build installed over main's, no force-stop: Android re-binds the listener): the
# same Home at 2 and 6, both badges the bubble red; Notifiche › Aspetto del badge with the switch off and no bands.
# The fixture app (three launcher entries, one package) is the only app that posts on demand: one package has one count, so
# the two counts are two photos. Not a test: run.sh skips it unless asked (ONLY=shots230); the photos are in $OUT, 230-*:
# gh workflow run e2e.yml --ref <branch> --field only=shots230 --field legacy=<local main's commit>.
SEED230=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true
  string fav "com.google.android.calendar/com.android.calendar.AllInOneActivity&#10;$FIX/$FIX.Open&#10;$FIX/$FIX.Mono&#10;$FIX/$FIX.TwoTone")
tapid230() { # tapid230 resource-id: taps the view, scrolling the page up to three times to find it
  local n p # not `read <<<"$(rcx)"`: read succeeds on rcx's empty miss, so it tapped nothing and never scrolled
  for n in 0 1 2 3; do
    p=$(rcx "$1") && { A shell input tap $p; return 0; }
    _scroll; wait_until 10 settled
  done
  return 1
}
badge230() { screen | grep -q "text=\"$1\""; } # a node whose text is exactly the count
shown230() { local pid; pid=$(A shell pidof $PK | tr -d '\r'); [ -n "$pid" ] && A logcat -d -b main --pid="$pid" -s Ganimede:I | grep -q 'badges shown'; } # the new process drew its badges
homes230() { # homes230 prefix seed|update: the Home with the fixture's badge at 2, then at 6
  local have=0 n i
  if [ "$2" = seed ]; then seed "${SEED230[@]}"; notif_on
  else # the user's path after an update: no force-stop, Android re-binds the listener by itself
    A shell input keyevent KEYCODE_HOME; wait_until 20 notif_bound || ko "the listener was not re-bound after the update"
    wait_until 20 shown230 || ko "the new process showed no badges"; wait_until 10 settled
  fi
  A shell am broadcast -n $FIX/.Post --ez cancelAll true >/dev/null
  for n in 2 6; do
    for i in $(seq $((have + 1)) $n); do A shell am broadcast -n $FIX/.Post --ei id "$i" --ez quiet true >/dev/null; done
    have=$n
    wait_until 20 badge230 "$n" || ko "no badge counting $n on the Home ($1)"
    wait_until 10 settled; shot "$1-home-$n"
  done
  A shell am broadcast -n $FIX/.Post --ez cancelAll true >/dev/null
}

step "Issue 230 photos: badges at 2 and 6 on the Home before (main's build, band colours) and after the update (bubble red); Aspetto del badge after"
was230=$(A shell cmd uimode night | tr -d '\r' | awk '{print $NF}'); defer "A shell cmd uimode night ${was230:-auto}"
A shell cmd uimode night no; rm -f "$SCR"
icons_fixture; A shell pm grant $FIX android.permission.POST_NOTIFICATIONS # Android 13+: no permission, no notification
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
defer "A shell am broadcast -n $FIX/.Post --ez cancelAll true"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home; wait_until 15 bpref line_positions_migrated
  homes230 230-before seed
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  homes230 230 update
else ko "no $LEGACY_APK"; homes230 230 seed; fi
# Notifiche › Aspetto del badge, scrolled to "Colore secondo il numero": off, so its single-colour note and no bands
pg_settings
tapid230 settings_notifications || ko "no Notifiche row"
wait_until 10 eval 'rcx settings_badge_look >/dev/null' && wait_until 10 settled || ko "the Notifiche page did not open"
tapid230 settings_badge_look
wait_until 10 eval 'rcx badge_preview >/dev/null' && wait_until 10 settled || ko "Aspetto del badge did not open"
for n in 0 1 2 3; do # the note sits right under the switch: on screen, the switch is too
  rcx badge_single_note >/dev/null && break; _scroll
done
wait_until 10 eval 'rcx badge_single_note >/dev/null' && wait_until 10 settled && ok "Colore secondo il numero is off after the update" \
  || ko "no single-colour note: Colore secondo il numero is not off after the update"
shot 230-badge-look
for f in 230-before-home-2 230-before-home-6 230-home-2 230-home-6 230-badge-look; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
