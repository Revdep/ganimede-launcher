# Issue 202, rule 26: photos of the weather pop-up, dark and light, before (main's text pop-up) and after (the cards), from
# Breezy's real broadcast with a payload built on the device's clock and only Breezy's own fields (as WeatherPopupFlow):
# Kelvin as whole numbers, km/h, Unix seconds, 14 hours, 6 days; an invented place, no personal data. "bare" leaves out
# feels-like, UV, sunrise and sunset, as a source may: their tiles go. Issue 206: the hours' rain chances as the user's photo
# (3%, 0%, 20%, 15%) and then one hour without it (empty drop, no number). The behaviour belongs to WeatherPopupFlow.
# Not a test: run.sh skips it unless asked (ONLY=shots202); the photos are in $OUT: main's build first
# (e2e/legacy/ganimede-main.apk), then this build over it. "Before" is local main:
# gh workflow run e2e.yml --ref <branch> --field only=shots202 --field legacy=<local main's commit>.
BW202='nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER'
payload202() { # payload202 full|bare: Breezy's JSON around the device's clock
  local mode=$1
  local now h m s mid hour0 i fc= hr= day
  local -a temp=(285 286 287 288 288 287 286 284 283 282 281 281 280 280) code=(803 802 500 501 500 803 801 800 800 800 800 800 800 800) \
    pp=(3 0 20 15 '' 60 80 40 20 10 0 0 0 0) days=("801 289 279 0" "500 286 280 20" "501 284 278 60" "502 283 277 80" "800 287 276 5" "600 278 271 100")
  IFS=: read -r now h m s <<<"$(A shell date +%s:%H:%M:%S | tr -d '\r')"
  mid=$((now - 10#$h * 3600 - 10#$m * 60 - 10#$s)); hour0=$((now / 3600 * 3600))
  for day in "${days[@]}"; do
    set -- $day
    fc+="${fc:+,}{\"conditionCode\":$1,\"maxTemp\":$2,\"minTemp\":$3,\"precipProbability\":$4}"
  done
  for i in "${!temp[@]}"; do
    hr+="${hr:+,}{\"timestamp\":$((hour0 + i * 3600)),\"temp\":${temp[i]},\"conditionCode\":${code[i]}${pp[i]:+,\"precipProbability\":${pp[i]}}}"
  done
  printf '{"timestamp":%s,"location":"Zz Prova","currentTemp":285,"currentConditionCode":803,"currentHumidity":72,' "$now"
  printf '"todayMaxTemp":288,"todayMinTemp":280,"windSpeed":14.4,"precipProbability":10,'
  [ "$mode" = full ] && printf '"feelsLikeTemp":283,"uvIndex":2.6,"sunRise":%s,"sunSet":%s,' $((mid + 7 * 3600 + 1800)) $((mid + 16 * 3600 + 1800))
  printf '"forecasts":[%s],"hourly":[%s]}' "$fc" "$hr"
}
wx202() { { live_read && grep -q 'Zz Prova' <<<"$LIVE_XML"; } || { prefs_read && grep -q 'Zz Prova' <<<"$PREFS_XML"; }; } # builds before issue 222 keep wx in ganimede.xml
case202() { # case202 photo-name yes|no full|bare [scrolled]: the theme set, the weather received, the Home's weather tapped
  A shell cmd uimode night "$2" >/dev/null
  seed # a whole new prefs file: no weather of the case before
  A shell "am broadcast -f 32 -a $BW202 -p $PK --es WeatherJson '$(payload202 "$3")'" >/dev/null
  wait_until 10 wx202 || { ko "the Breezy broadcast of $1 was not stored"; return 1; }
  start_home
  wait_until 10 eval 'rcx home_weather >/dev/null' || { ko "no home_weather to tap for $1"; return 1; } # the Home does not scroll: tapid's swipes would open the list
  tapid home_weather "$1" || return 1
  wait_until 10 eval 'rcx ask_positive >/dev/null' && wait_until 10 settled || ko "the forecast of $1 did not open"
  if [ -n "${4:-}" ]; then
    for _ in 1 2 3; do A shell input swipe $((W / 2)) $((H * 2 / 3)) $((W / 2)) $((H / 4)) 300; done
    wait_until 10 settled
  fi
  shot "$1"
  A shell input keyevent KEYCODE_BACK
  wait_until 10 eval '! rcx ask_positive >/dev/null'
}

step "Issue 202 photos: the weather pop-up before (main's build) and after, dark and light, without the extras, scrolled"
old202=$(A shell cmd uimode night | tr -d '\r' | sed 's/.*: //')
defer "A shell cmd uimode night ${old202:-auto}"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || ko "main's build did not install"
  case202 202-before-dark yes full
  case202 202-before-light no full
  A install -r -d "$APK" >/dev/null || ko "this build did not install over main's"
else ko "no $LEGACY_APK"; fi
case202 202-dark yes full
case202 202-light no full
case202 202-dark-noextras yes bare
case202 202-dark-scrolled yes full scrolled
A shell cmd uimode night "${old202:-auto}" >/dev/null
for f in 202-before-dark 202-before-light 202-dark 202-light 202-dark-noextras 202-dark-scrolled; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
