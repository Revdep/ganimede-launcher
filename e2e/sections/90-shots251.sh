# Issue 251, rule 26: photos of Impostazioni › Meteo on the user's configuration (rule 25: SEED194, as shots238), before and
# after: the "Toccando il meteo si apre" tiles at the page's end («Previsioni» / «Breezy Weather» before, «Pop-up Ganimede» /
# «Apri Breezy Weather» after), and what "Scarica Breezy Weather" opens (before: a store or IzzyOnDroid in the browser, taken
# as it comes; after: the choice «Versione standard» / «Versione FOSS»). The emulator has no Breezy Weather: the row is there.
# Not a test: run.sh skips it unless asked (ONLY=shots251); behaviour belongs to SettingsPagesFlow. Before = local main's build
# (e2e/legacy/ganimede-main.apk), after = this build installed over it:
# gh workflow run e2e.yml --ref <branch> --field only=shots251 --field legacy=e542c7dba
open251() { # open251 photo-name: SEED194, Settings › Meteo at rest, at its top
  seed "${SEED194[@]}"; wait_until 10 settled
  pg_settings || return 1
  tapid settings_weather "$1" && wait_until 10 eval 'rcx settings_get_breezy >/dev/null' && wait_until 10 settled \
    || { ko "$1: the Meteo page did not open"; return 1; }
}
photos251() { # photos251 before|after: one build's photos
  open251 "251-$1-tiles" || return 1
  scroll_find false # scrolls to the page's end, where the tiles are (a photo: no check)
  shot "251-$1-tiles"
  open251 "251-$1-get" || return 1
  tapid settings_get_breezy "251-$1-get" || return 1
  if [ "$1" = after ]; then
    wait_until 10 eval 'rcx settings_breezy_standard >/dev/null' && wait_until 10 settled || { ko "251-after: no choice of the version"; return 1; }
    shot "251-after-get"
    A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx settings_breezy_standard >/dev/null'
  else # main's build opens another app: photographed as it comes, whatever it shows
    wait_until 10 eval '! rcx settings_get_breezy >/dev/null'; wait_until 10 settled
    shot "251-before-get"
  fi
}

step "Issue 251 photos: Impostazioni › Meteo, the weather tap's tiles and what Scarica Breezy Weather opens, before (local main) and after"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: local main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || { ko "local main's build did not install"; return 1; }
  photos251 before
else
  ko "no $LEGACY_APK for the before photos"
fi
A install -r -d "$APK" >/dev/null || { ko "this build did not install over local main's"; return 1; }
photos251 after
for f in 251-before-tiles 251-before-get 251-after-tiles 251-after-get; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
