step "List mode: favourites, positions, reorder"
seed list
expect "Calendar"
read -r lx ly <<<"$(lx Calendar)"; read -r dax day <<<"$(cx "desc:Orologio, tocca per le sveglie")"
setp int apps_offset 80
read -r lx2 ly2 <<<"$(lx Calendar)"; read -r dax2 day2 <<<"$(cx "desc:Orologio, tocca per le sveglie")"
moved "apps" x "$lx" "$lx2" "$(dp 40)"; moved "clock (must stay)" y "$day" "$day2" 0
setp int list_apps_y -8
read -r lx3 ly3 <<<"$(cx Calendar)"; read -r dax3 day3 <<<"$(cx "desc:Orologio, tocca per le sveglie")"
moved "apps" y "$ly2" "$ly3" "-$(dp 8)"; moved "clock (must stay)" y "$day2" "$day3" 0
setp string last_moved list_apps_y int list_apps_y -600                                 # far too much: stops right under the clock block
rt=$(bounds "desc:Calendar" | awk '{print $2}')
wb=$(dump | grep -o 'text="[^"]*meteo"[^>]*bounds="[^"]*"' | head -1 | grep -o '\]\[[0-9]*,[0-9]*\]' | grep -o '[0-9]*\]$' | tr -d ']')
[ -n "$rt" ] && [ -n "$wb" ] && [ "$rt" -ge $((wb - $(dp 2))) ] && [ "$rt" -le $((wb + $(dp 12))) ] \
  && ok "apps stop under the date line, no overlap ($wb / $rt)" || ko "apps overlap or gap wrong (line bottom $wb, apps top $rt)"
saved=$(pref list_apps_y)
[ -n "$saved" ] && [ "$saved" -gt -600 ] && ok "the stop is saved back ($saved dp)" || ko "offset not limited in settings ($saved)"
setp int list_apps_y -8 int list_clock_y -600              # at the top of its range: stays 4 dp under the status bar
ct=$(bounds "desc:Orologio, tocca per le sveglie" | awk '{print $2}')
[ -n "$ct" ] && [ "$ct" -ge "$(dp 24)" ] && [ "$ct" -le "$(dp 64)" ] && ok "clock stays on screen at the top ($ct px)" || ko "clock top at ${ct:-none}"
setp int list_clock_y -60
read -r lx4 ly4 <<<"$(cx Calendar)"; read -r dax4 day4 <<<"$(cx "desc:Orologio, tocca per le sveglie")"
moved "clock" y "$day3" "$day4" "-$(dp 60)"; moved "apps (must stay)" y "$ly3" "$ly4" 0
setp int home_bottom 112   # +48 dp: the full-height favourites panel leaves less room above
read -r lx5 ly5 <<<"$(cx Calendar)"
moved "everything (bottom edge)" y "$ly4" "$ly5" "-$(dp 48)"
setp del apps_offset del list_apps_y del list_clock_y del home_bottom
shot 27-list

step "List mode: drag a favourite to reorder"
read -r a1x a1y <<<"$(cx Calendar)"
favs=$(dump | grep -o 'text="Calendar"\|text="Clock"\|text="Contacts"\|text="Cartella"' | tr '\n' ' ')
echo "  favourites now: $favs"
last=$(dump | grep -o 'text="[^"]*"[^>]*bounds' | grep -E 'text="(Calendar|Clock|Contacts)"' | tail -1 | cut -d'"' -f2)
read -r b1x b1y <<<"$(cx "$last")"
if [ -n "$b1y" ] && [ "$last" != "Calendar" ]; then
  A shell input draganddrop "$b1x" "$b1y" "$a1x" "$a1y" 1500
  above() { read -r _ y1 <<<"$(cx Calendar)"; read -r _ y2 <<<"$(cx "$last")"; [ -n "$y1" ] && [ -n "$y2" ] && [ "$y2" -lt "$y1" ]; }
  wait_until 5 above
  read -r _ n1y <<<"$(cx Calendar)"; read -r _ n2y <<<"$(cx "$last")"
  [ "$n2y" -lt "$n1y" ] && ok "$last dragged above Calendar" || ko "reorder failed ($last y $n2y, Calendar y $n1y)"
else ko "not enough favourites to reorder"; fi
shot 28-reordered

step "Long-press menu: Sposta su/giù only on a favourite, never in the alphabetical list"
seed list
open_drawer
read -r dx dy <<<"$(cx Calendar)"
hold "$dx" "$dy"
if expect "Rimuovi dai preferiti"; then   # Calendar is a favourite too: the menu is open, and has no move rows however far it scrolls
  scroll_find has "Sposta giù"
  hasnt "Sposta giù" && ok "alphabetical list: no Sposta giù" || ko "alphabetical list: the menu offers Sposta giù"
  hasnt "Sposta su" && ok "alphabetical list: no Sposta su" || ko "alphabetical list: the menu offers Sposta su"
fi
A shell input keyevent KEYCODE_HOME; wait_until 5 focus
seed list
read -r fx fy <<<"$(cx Calendar)"
hold "$fx" "$fy"
if expect "Rimuovi dai preferiti"; then
  scroll_find has "Sposta giù" && ok "favourite: the menu offers Sposta giù" || ko "favourite: no Sposta giù"
  hasnt "Sposta su" && ok "first favourite: no Sposta su" || ko "first favourite: Sposta su offered"
  tap "Sposta giù"
  below() { read -r _ cy <<<"$(cx Calendar)"; read -r _ ky <<<"$(cx Clock)"; [ -n "$cy" ] && [ -n "$ky" ] && [ "$cy" -gt "$ky" ]; }
  wait_until 5 below && ok "Sposta giù puts Calendar under Clock" || ko "Calendar did not move under Clock"
fi

SETTINGS=com.android.settings/com.android.settings.Settings
make_settings_often_used_favourite() {
  A shell input swipe 540 1900 540 1900 1500
  expect "Scegli i preferiti" && tap "Scegli i preferiti"
  tapn "Settings" 30; tap "Salva"
  wait_until 5 has "Settings" || ko "Settings did not become a favourite"
  for _ in 1 2 3; do
    tap "Settings"
    wait_until 5 eval '! focus' || ko "Settings did not open"
    A shell input keyevent KEYCODE_HOME; wait_until 5 focus
  done
  uses_three() { uses=$(pref "use:$SETTINGS"); [ "${uses:-0}" -ge 3 ]; }
  wait_until 5 uses_three && ok "Settings was opened at least three times" || ko "Settings launch count is ${uses:-missing}"
}

step "List suggestions: removing a favourite from its menu keeps it off the home"
seed list boolean suggest true
make_settings_often_used_favourite
read -r sx sy <<<"$(cx Settings)"
A shell input draganddrop "$sx" "$sy" "$sx" "$sy" 1500
expect "Rimuovi dai preferiti" && tap "Rimuovi dai preferiti"
wait_until 5 hasnt "Settings" && ok "removed favourite is neither a favourite nor a suggestion" \
  || ko "removed favourite came back as a suggestion"

step "List mode: a cold start never shows the \"no favourites\" hint while the apps load"
seed list                                                  # favourites saved; the process starts cold with an empty app list
A logcat -b main -c; A shell am force-stop $PK; A shell input keyevent KEYCODE_HOME
loaded() { A logcat -d -b main -s Ganimede:I | grep -q 'apps loaded'; }
wait_until 15 loaded && ok "the apps loaded" || ko "Ganimede never logged \"apps loaded\""
# the app logs a line when it adds the hint: it must not come before the apps are loaded (no screen polling: the log is the proof)
A logcat -d -b main -s Ganimede:I | sed '/apps loaded/q' | grep -q 'fav hint shown' \
  && ko "the hint showed while the app list was still empty" || ok "no hint before the apps are loaded"
expect "Calendar"

step "Smart sort: an app opened from the drawer rises within its letter after coming back"
seed list boolean smart_sort true
cy() { bounds "$1" | awk '{print $2}'; }
open_drawer; expect "Contacts"
[ "$(cy Calendar)" -lt "$(cy Contacts)" ] && ok "alphabetical before any use" || ko "Calendar is not above Contacts at the start"
tap "Contacts"; wait_until 10 hasnt "Cerca app"
A shell input keyevent KEYCODE_HOME; wait_until 5 focus
# the order rule is SearchTest.OrderIsLetterThenMostUsedThenName: here the launch is counted and the drawer redraws
launch_counted() { prefs_read && grep -q 'name="use:[^"]*" value="1"' <<<"$PREFS_XML"; }
wait_until 5 launch_counted && ok "a launch from the drawer is counted" || ko "the launch was not counted"
# what the user sees: the drawer reopened shows the new order (one use is enough to go above an unused app)
open_drawer; expect "Contacts"
[ "$(cy Contacts)" -lt "$(cy Calendar)" ] && ok "the app opened once is first in its letter" || ko "Contacts did not rise after a launch"
A shell input keyevent KEYCODE_BACK

step "List mode: hidden alphabet keeps its touch column clear"
alpha_offset=12
seed list boolean alpha_home false int alpha_offset "$alpha_offset" boolean left_handed false
for handed in false true; do
  [ "$handed" = false ] || setp boolean left_handed "$handed"
  if read -r x1 _ x2 _ <<<"$(bounds "desc:Calendar")" && [ -n "$x1" ]; then
    edge=$(dp $((58 + alpha_offset)))
    if [ "$handed" = true ]; then
      [ "$x1" -ge "$edge" ] && ok "hidden alphabet, left-handed: favourites stay right of its touch column" \
        || ko "hidden alphabet, left-handed: favourite starts at $x1 px, inside the ${edge}px touch column"
    else
      [ "$x2" -le $((W - edge)) ] && ok "hidden alphabet, right-handed: favourites stay left of its touch column" \
        || ko "hidden alphabet, right-handed: favourite ends at $x2 px, past the $((W - edge))px touch boundary"
    fi
  else ko "hidden alphabet, left-handed=$handed: Calendar favourite missing"; fi
done

step "Font: every choice changes the home's drawing; Sottile and Maiuscoletto are chosen in Settings"
# The user's path for each choice: Settings → Personalizza → Temi → the font, Back to the home. Its home is set against the
# Default's, written right after (setp) in the same minute: the clock draws the time, a turning minute would change it too.
# Date, label and alphabet don't follow the time: every two choices must draw them apart as well (issue 092: on a phone
# whose system font replaces Roboto, choices fall back to the same font in silence).
FONT_OPTS=("Leggero:sans-serif-light" "Sottile:sans-serif-thin" "Medio:sans-serif-medium" "Condensato:sans-serif-condensed"
  "Con grazie:serif" "Monospaziato:monospace" "Informale:casual" "Corsivo:cursive" "Maiuscoletto:sans-serif-smallcaps")
acrop="$(dp 58)x1100+$((W - $(dp 58)))+1000" # the alphabet's letters
font_pick() { # font_pick label value: the choice made in Settings (the saved pref proves the right row was tapped), then Back home
  FV=$2; picked() { [ "$(pref font)" = "$FV" ]; }
  pg_settings && stap "Personalizza" && pill "Temi" && tap "Temi" && tapn "$1" 12 || { ko "$1: not found in Settings"; return 1; }
  wait_until 5 picked || { ko "$1: tapped, font saved as “$(pref font)”, not $2"; return 1; }
  local n; for n in 1 2 3 4; do A shell input keyevent KEYCODE_BACK; wait_until 3 focus && return 0; done
  ko "$1: Back did not reach the home"; return 1
}
fcut() { [ -n "$6" ] && magick "$1.png" -crop "$(($5 - $3))x$(($6 - $4))+$3+$4" +repage "$1-$2.png"; } # fcut base part x1 y1 x2 y2
fshot() { # fshot name: the home once still (two pictures alike under the status bar), cut into clock, date, label and alphabet
  local p="$OUT/font-$1" n dt
  rm -f "$p"*.png
  for n in 1 2 3 4 5; do
    A exec-out screencap -p > "$p.png"; A exec-out screencap -p > "$p-next.png"
    [ "$(fdiff "$p.png" "$p-next.png" "${W}x$((H - $(dp 40)))+0+$(dp 40)")" = 0 ] && break
  done
  rm -f "$SCR"
  fcut "$p" clock $(bounds "desc:Orologio, tocca per le sveglie")
  dt=$(screen | grep -oE 'text="[^", ]{2,5}, [0-9]{1,2} [^" ]{2,6}"' | head -1 | cut -d'"' -f2) # "sab, 28 nov"
  [ -n "$dt" ] && fcut "$p" date $(bounds "$dt")
  fcut "$p" label $(bounds Calendar)
  magick "$p.png" -crop "$acrop" +repage "$p-alpha.png"
}
# apart a.png b.png: drawn differently (another size counts: the text took another width); a missing picture is never apart
apart() { [ -s "$1" ] && [ -s "$2" ] || return 1; [ "$(magick identify -format %wx%h "$1")" != "$(magick identify -format %wx%h "$2")" ] || differ "$1" "$2"; }
fsearch() { # fsearch name: the typed search text, cut where the first one was (the rows under it change with the font too)
  open_drawer; typ "Zz Prova Zz Prova"
  if [ -z "$sgeo" ]; then read -r sx1 sy1 sx2 sy2 <<<"$(bounds "Zz Prova Zz Prova")"; [ -n "$sy2" ] && sgeo="$(dp 170)x$((sy2 - sy1))+$((sx1 + $(dp 18)))+$sy1"; fi
  [ -n "$sgeo" ] && A exec-out screencap -p | magick png:- -crop "$sgeo" +repage "$OUT/font-search-$1.png"
  close_search; wait_until 5 focus
}
early() { [ $((10#$(A shell date +%S | tr -d '\r'))) -lt 30 ]; } # the two pictures are ~15 s apart
seed list
sgeo=
# Piramide: the choice → font/weight/width map is proved in core (FontsTest); here the UI path is walked once, for Sottile and
# Maiuscoletto (the user's reports), the other choices set the pref and only show that the font draws (label differs from Default).
FLOW=" Sottile Maiuscoletto "
ref= # the Default home's drawing, for the way back
for o in "${FONT_OPTS[@]}"; do
  name=${o%%:*}; val=${o#*:}
  [[ $FLOW == *" $name "* ]] && continue
  for try in 1 2; do
    setp string font "$val"
    [ "$val" = monospace ] && fsearch mono
    wait_until 35 early; m0=$(A shell date +%H%M); fshot "$val"
    setp string font sans-serif; fshot "def-$val"; m1=$(A shell date +%H%M)
    [ "$val" = monospace ] && fsearch def
    [ "$m0" = "$m1" ] && break
    echo "  WARN: the minute turned between $name and its Default ($m0 → $m1): $name again"
  done
  [ -n "$ref" ] || ref="$OUT/font-def-$val"
  apart "$OUT/font-$val-label.png" "$OUT/font-def-$val-label.png" && ok "$name ($val): the label draws differently from Default" \
    || ko "$name ($val) draws its label like Default"
done
s=$(fdiff "$OUT/font-search-def.png" "$OUT/font-search-mono.png")
[ "${s:-0}" -gt 300 ] && ok "the search text follows the font ($s px differ)" || ko "the search text ignores the font (${s:-0} px differ)" # the cursor blinks: a few dozen px are noise
for o in "${FONT_OPTS[@]}"; do # the full user path: Settings → the choice, then Settings → Predefinito
  name=${o%%:*}; val=${o#*:}
  [[ $FLOW == *" $name "* ]] || continue
  for try in 1 2; do
    font_pick "$name" "$val" || continue 2
    wait_until 35 early; m0=$(A shell date +%H%M); fshot "$val"
    font_pick Predefinito sans-serif || continue 2
    fshot "def-$val"; m1=$(A shell date +%H%M)
    [ "$m0" = "$m1" ] && break
    echo "  WARN: the minute turned between $name and its Default ($m0 → $m1): $name again"
  done
  same_as=
  for part in clock date label alpha; do
    [ $part = clock ] && [ "$m0" != "$m1" ] && { same_as="$same_as clock(minute turned)"; continue; }
    apart "$OUT/font-$val-$part.png" "$OUT/font-def-$val-$part.png" || same_as="$same_as $part"
  done
  [ -z "$same_as" ] && ok "$name ($val): clock, date, label and alphabet all differ from Default" \
    || ko "$name ($val) draws like Default:$same_as"
  back=
  for part in date label alpha; do apart "$OUT/font-def-$val-$part.png" "$ref-$part.png" && back="$back $part"; done
  [ -s "$OUT/font-def-$val-label.png" ] && [ -z "$back" ] && ok "Predefinito in Settings brings the default home back (after $name)" \
    || ko "after Predefinito the home is not the default one (after $name):${back:- no picture}"
done

step "Breezy weather broadcast: only its own action is read"
seed list
BW='nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER'
wx_place() { A exec-out run-as $PK cat shared_prefs/ganimede.xml | grep -c 'Zz Prova'; }
A shell am force-stop $PK
# am broadcast returns when the receiver is done ("Broadcast completed"): that is the signal, then the check that nothing was stored
out=$(A shell "am broadcast -f 32 -n $PK/.BreezyReceiver -a nodomain.example.OTHER --es WeatherJson '{\"location\":\"Zz Prova\",\"currentTemp\":293}'")
[[ $out == *"Broadcast completed"* ]] && [ "$(wx_place)" = 0 ] && ok "another action with the same extras is ignored" || ko "a foreign action changed the weather"
A shell "am broadcast -f 32 -a $BW -p $PK --es WeatherJson '{\"location\":\"Zz Prova\",\"currentTemp\":293}'" >/dev/null
wait_until 10 eval '[ "$(wx_place)" != 0 ]' && ok "the Breezy action stores the weather" || ko "the Breezy broadcast was not stored"
