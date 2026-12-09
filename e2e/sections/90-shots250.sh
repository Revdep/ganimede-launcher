# Issues 250 and 252 (one lot), rule 26: photos only, no checks of the layout (MediaCompactFlow and MediaCentredFlow check
# it, MediaLayoutTest and MagnetsTest the rule). ONLY=shots250: gh workflow run e2e.yml --ref <branch> --field only=shots250 --field legacy=e542c7dba
# The user's Home of img/252-1.png (rule 25, no personal data): SEED194 (the clock and the line at the top, the player above
# the favourites, icons without names, the alphabet on) with the Ganimede button at its start, an audiobook playing (the
# fixture's: an invented title and author, a cover, its own rewind and fastForward, 38 s into 100 s). Before = local main's
# build (e2e/legacy), which saves the start places; after = this build installed over it, the real update. For each build:
# the alphabet on, off, on with the left hand, on with the light theme (dark text), on a 360 dp Home (252 D10: the ring gives
# way, the text and the glyphs keep their size), and with an opaque white background and a sky outline (252 D16; before
# the update main has no such settings): the Home with the player, and Personalizza › Lettore musicale.
SEED252=("${SEED194[@]}" boolean fab true)
book252() { # the fixture's audiobook, playing
  A shell "am broadcast -n $FIX/.Media --es title 'Il sentiero delle acque lontane, capitolo tredici' --es artist 'Marta Ferri' --ez art true --ez book true" >/dev/null
}
CASES252="on off left light narrow look"
photos252() { # photos252 before|after: the cases, each the Home and Personalizza › Lettore musicale
  local c
  local plain=(del media_bg del media_alpha del media_outline) # the look of the last case, gone (see-through, no outline)
  for c in $CASES252; do
    case $c in
      on) setp boolean alpha_home true boolean left_handed false string text_color light "${plain[@]}" ;;
      off) setp boolean alpha_home false boolean left_handed false string text_color light "${plain[@]}" ;;
      left) setp boolean alpha_home true boolean left_handed true string text_color light "${plain[@]}" ;;
      light) setp boolean alpha_home true boolean left_handed false string text_color dark "${plain[@]}" ;;
      narrow) A shell wm density $((W * 160 / 360)) >/dev/null # the screen 360 dp wide, as MediaSeekFlow's narrow Home
        setp boolean alpha_home true boolean left_handed false string text_color light "${plain[@]}" ;;
      look) A shell wm density reset >/dev/null
        setp boolean alpha_home true boolean left_handed false string text_color light \
          int media_bg -1 int media_alpha 100 int media_outline -7686920 ;; # white #FFFFFFFF at 100 %, outline sky #FF8AB4F8
    esac
    notif_on # after the restart, as every step that reads the sessions
    book252
    wait_until 15 eval 'rcx home_media_row >/dev/null' && wait_until 10 settled || { ko252 "252-$1-$c: no player on the Home"; return 1; }
    shot "252-$1-$c-home"
    pg_settings || { ko252 "252-$1-$c: no Settings"; return 1; }
    stap "Personalizza"; wait_until 10 settled; wait_until 5 eval 'rcx personalize_more >/dev/null'
    tabin settings_brick_media && wait_until 10 settled || { ko252 "252-$1-$c: no Lettore musicale tab"; return 1; }
    shot "252-$1-$c-customize"
  done
  echo "  info: $1, the saved player x is $(pref m_media_x) dp"
}
ko252() { A shell wm density reset >/dev/null; ko "$1"; } # a failure on the 360 dp case leaves the screen as it was

step "Issues 250 and 252 photos: the player on the Home and in Personalizza › Lettore musicale, before (local main) and after the update, alphabet on, off, left hand, light theme, 360 dp, opaque background with an outline"
icons_fixture
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: local main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || { ko "local main's build did not install"; return 1; }
  seed "${SEED252[@]}"; wait_until 15 bpref m_placed || ko "local main's build saved no start places"
  # Notification access before the Home's next start (CI 48338955298, fail-1.png: no player before): the Home asks for the
  # sessions and their changes when it resumes, and a Home resumed without the access never hears the fixture's session.
  notif_on
  photos252 before
else
  ko "no $LEGACY_APK for the before photos"
  seed "${SEED252[@]}"; notif_on
fi
A install -r -d "$APK" >/dev/null || { ko "this build did not install over local main's"; return 1; }
photos252 after
for b in before after; do
  for c in $CASES252; do
    for f in "252-$b-$c-home" "252-$b-$c-customize"; do
      [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
    done
  done
done
