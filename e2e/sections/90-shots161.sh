# Issue 161, rule 26: photos of the badge and the Notifiche page on the user's configuration (the 184 seed, no badge_* key: the
# default look, but for "Colore secondo il numero", off by default since issue 230 and turned on here so the photos keep the
# bands), no personal data. The fixture app (three launcher entries, one package) is among the favourites and posts n
# notifications, so its badge counts n: 2, 6, 11 and 15, one photo each (one package has one count). Before and after: the Home
# at each count, the first Settings page, Benessere. After only: Notifiche, Aspetto del badge with the preview, the same with
# "Colore secondo il numero" off, Modifica fascia of the 4–8 band.
# Not a test: run.sh skips it unless asked (ONLY=shots161); the photos are in $OUT, 161-*: main's build first
# (e2e/legacy/ganimede-main.apk), then this build over it. "Before" is the merge-base, or any commit:
# gh workflow run e2e.yml --ref <branch> --field only=shots161 [--field legacy=<commit>].
SEED161=(int icon_size 32 int fav_gap 0 boolean hide_labels true string font sans-serif-condensed string clock_style dayofweek int alpha_size 12
  boolean event_preview true boolean show_weather true boolean media_player true int list_clock_size 160 int clock_offset 200
  int list_clock_y -40 int line_offset 240 int list_line_y -300 string last_moved list_line_y int home_bottom 64
  boolean line_positions_migrated true boolean badge_by_count true
  string fav "com.google.android.calendar/com.android.calendar.AllInOneActivity&#10;$FIX/$FIX.Open&#10;$FIX/$FIX.Mono&#10;$FIX/$FIX.TwoTone")
tapid161() { # tapid161 resource-id: taps the view, scrolling the page up to three times to find it
  local n x y
  for n in 0 1 2 3; do
    read -r x y <<<"$(rcx "$1")" && { A shell input tap "$x" "$y"; return 0; }
    _scroll
  done
  return 1
}
badge161() { screen | grep -q "text=\"$1\""; } # a node whose text is exactly the count
shown161() { local pid; pid=$(A shell pidof $PK | tr -d '\r'); [ -n "$pid" ] && A logcat -d -b main --pid="$pid" -s Ganimede:I | grep -q 'badges shown'; } # the new process drew its badges
homes161() { # homes161 prefix cap seed|update: the Home with the fixture's badge at 2, 6, 11 and 15 (cap: what main's badge says from 10 on, "9+")
  local have=0 n i want
  if [ "$3" = seed ]; then seed "${SEED161[@]}"; notif_on
  else # the user's path after an update: no force-stop, Android re-binds the listener by itself
    A shell input keyevent KEYCODE_HOME; wait_until 20 notif_bound || ko "the listener was not re-bound after the update"
    wait_until 20 shown161 || ko "the new process showed no badges"; wait_until 10 settled
  fi
  A shell am broadcast -n $FIX/.Post --ez cancelAll true >/dev/null
  for n in 2 6 11 15; do
    for i in $(seq $((have + 1)) $n); do A shell am broadcast -n $FIX/.Post --ei id "$i" --ez quiet true >/dev/null; done
    have=$n
    want=$n; [ -n "${2:-}" ] && [ "$n" -gt 9 ] && want=$2
    wait_until 20 badge161 "$want" || ko "no badge counting $want on the Home ($1)"
    wait_until 10 settled; shot "$1-home-$n"
  done
  A shell am broadcast -n $FIX/.Post --ez cancelAll true >/dev/null
}
settings161() { # settings161 prefix wellbeing-row-text: the first Settings page scrolled to its Notifiche / Benessere rows, then that page
  local n
  if [ "$1" = 161-before ]; then # main's build (the last release) may predate the settings_customize id pg_settings waits for (f7f4ebbf): its settings home by the Personalizza row
    home_menu; tap "Impostazioni Ganimede"; expect "Personalizza"
  else pg_settings; fi
  wait_until 10 settled
  for n in 1 2 3; do has "$2" && break; _scroll; rm -f "$SCR"; done
  wait_until 10 settled; shot "$1-settings"
  stap "$2"; wait_until 10 settled
  shot "$1-wellbeing"
}

step "Issue 161 photos: badges on the Home, Settings and Benessere before (main's build) and after; Notifiche and Aspetto del badge after"
was161=$(A shell cmd uimode night | tr -d '\r' | awk '{print $NF}'); defer "A shell cmd uimode night ${was161:-auto}"
A shell cmd uimode night no; rm -f "$SCR"
icons_fixture; A shell pm grant $FIX android.permission.POST_NOTIFICATIONS # Android 13+: no permission, no notification
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
defer "A shell am broadcast -n $FIX/.Post --ez cancelAll true"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  start_home; wait_until 15 bpref line_positions_migrated
  homes161 161-before "9+" seed # main's badge stops at 9+
  settings161 161-before "Notifiche e benessere" # main's one page for both
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
  homes161 161 "" update
else ko "no $LEGACY_APK"; homes161 161 "" seed; fi
settings161 161 "Benessere"
# Notifiche, Aspetto del badge (preview), Modifica fascia of 4–8, the preview with the colour by count off
A shell input keyevent KEYCODE_BACK; wait_until 10 settled # Benessere closed: the settings home again
tapid161 settings_notifications || ko "no Notifiche row"
wait_until 10 eval 'rcx settings_badge_look >/dev/null' && wait_until 10 settled || ko "the Notifiche page did not open"
shot 161-notifications
tapid161 settings_badge_look
wait_until 10 eval 'rcx badge_preview >/dev/null' && wait_until 10 settled || ko "Aspetto del badge did not open"
shot 161-badge-look
for n in 0 1 2 3; do
  b=$(bounds "desc:Modifica fascia 4–8"); [ -n "$b" ] && break; _scroll
done
if [ -n "${b:-}" ]; then
  set -- $b; A shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2))
  wait_until 10 eval 'rcx badge_band_from >/dev/null || rcx badge_band_header >/dev/null' && wait_until 10 settled || ko "Modifica fascia did not open"
  shot 161-band-edit
  A shell input keyevent KEYCODE_BACK; wait_until 10 eval 'rcx badge_preview >/dev/null'; wait_until 10 settled
else ko "no Modifica fascia 4–8 button"; fi
for n in 0 1 2 3; do
  rm -f "$SCR"; has "Colore secondo il numero" && break; _scroll
done
tap "Colore secondo il numero"
wait_until 10 eval 'rcx badge_single_note >/dev/null' && wait_until 10 settled || ko "the colour by count did not turn off"
shot 161-badge-look-single
for p in 161-before 161; do
  for f in home-2 home-6 home-11 home-15 settings wellbeing; do
    [ -s "$OUT/$p-$f.png" ] && ok "photo $p-$f.png taken" || ko "no photo $p-$f.png"
  done
done
for f in 161-notifications 161-badge-look 161-band-edit 161-badge-look-single; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
