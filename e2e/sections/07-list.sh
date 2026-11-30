SETTINGS=com.android.settings/com.android.settings.Settings

step "List mode: favourites, positions, reorder"
seed list
expect "Calendar"
# The limits and the saved stop are core's (FitTest.testStackBoundaries, testSaveBack): here the home applies the offsets.
read -r lx ly <<<"$(lx Calendar)"; read -r _ day <<<"$(cx "desc:Orologio, tocca per le sveglie")"
setp int apps_offset 80 int list_apps_y -8 int list_clock_y -60
read -r lx2 ly2 <<<"$(lx Calendar)"; read -r _ day2 <<<"$(cx "desc:Orologio, tocca per le sveglie")"
if [ -n "$lx$ly$day$lx2$ly2$day2" ] && [ -n "$lx" ] && [ -n "$ly" ] && [ -n "$day" ] && [ -n "$lx2" ] && [ -n "$ly2" ] && [ -n "$day2" ]; then
  moved "apps" x "$lx" "$lx2" "$(dp 40)"; moved "apps" y "$ly" "$ly2" "-$(dp 8)"; moved "clock" y "$day" "$day2" "-$(dp 60)"
else ko "list positions unread (apps $lx,$ly → $lx2,$ly2; clock $day → $day2)"; fi
setp int home_bottom 112   # +48 dp: the full-height favourites panel leaves less room above
read -r _ ly3 <<<"$(cx Calendar)"
[ -n "$ly3" ] && moved "everything (bottom edge)" y "$ly2" "$ly3" "-$(dp 48)" || ko "Calendar missing after home_bottom"
shot 27-list

step "List mode: a 20 dp icon keeps a 48 dp row"
# Fable c5 M1: the icon alone makes a 46 dp row; the touch target stays 48 dp (the rule itself is proved in core: BricksTest).
seed list int icon_size 20
expect "Calendar"
read -r rx1 ry1 rx2 ry2 <<<"$(bounds "desc:Calendar")"
[ -n "$ry2" ] && [ $((ry2 - ry1)) -ge $(($(dp 48) - 1)) ] && ok "a favourite row at 20 dp icons is $((ry2 - ry1)) px (>= 48 dp)" || ko "a favourite row at 20 dp icons is ${ry2:+$((ry2 - ry1))} px, under 48 dp"
setp del icon_size

step "List mode: drag a favourite to reorder"
seed list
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

step "Font: Sottile and Maiuscoletto are chosen in Settings, Monospaziato draws the home and the search"
# The user's path for each choice: Settings → Personalizza → Temi → the font, Back to the home. Its home is set against the
# Default's, written right after (setp) in the same minute: the clock draws the time, a turning minute would change it too.
# Date, label and alphabet don't follow the time: every two choices must draw them apart as well (issue 092: on a phone
# whose system font replaces Roboto, choices fall back to the same font in silence).
FONT_OPTS=("Sottile:sans-serif-thin" "Maiuscoletto:sans-serif-smallcaps")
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
sgeo=
# Piramide: the choice → face map (asset, weight, width) is FontsTest. Here only what the phone draws: the user's path in Settings
# for Sottile and Maiuscoletto (the user's reports: the Roboto axes and the small-caps asset), and Monospaziato set as a pref (the
# RobotoMono asset, the search text). The label does not draw the time: no wait for the minute, one Default picture.
seed list
fshot def-monospace
ref="$OUT/font-def-monospace" # the Default home's drawing, taken first like a fresh start: the way back is compared with it
setp string font monospace
fsearch mono; fshot monospace
setp string font sans-serif; fsearch def
apart "$OUT/font-monospace-label.png" "$OUT/font-def-monospace-label.png" && ok "Monospaziato (monospace): the label draws differently from Default" \
  || ko "Monospaziato (monospace) draws its label like Default"
s=$(fdiff "$OUT/font-search-def.png" "$OUT/font-search-mono.png")
[ "${s:-0}" -gt 300 ] && ok "the search text follows the font ($s px differ)" || ko "the search text ignores the font (${s:-0} px differ)" # the cursor blinks: a few dozen px are noise
for o in "${FONT_OPTS[@]}"; do # the full user path: Settings → the choice, then Settings → Predefinito
  name=${o%%:*}; val=${o#*:}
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
wx_place() { prefs_read && grep -c 'Zz Prova' <<<"$PREFS_XML"; } # a file not read whole prints nothing: neither 0 nor a count
stored() { [ "$(wx_place)" -gt 0 ] 2>/dev/null; }
A shell am force-stop $PK
# am broadcast returns when the receiver is done ("Broadcast completed"): that is the signal, then the check that nothing was stored
out=$(A shell "am broadcast -f 32 -n $PK/.BreezyReceiver -a nodomain.example.OTHER --es WeatherJson '{\"location\":\"Zz Prova\",\"currentTemp\":293}'")
[[ $out == *"Broadcast completed"* ]] && [ "$(wx_place)" = 0 ] && ok "another action with the same extras is ignored" || ko "a foreign action changed the weather"
A shell "am broadcast -f 32 -a $BW -p $PK --es WeatherJson '{\"location\":\"Zz Prova\",\"currentTemp\":293}'" >/dev/null
wait_until 10 stored && ok "the Breezy action stores the weather" || ko "the Breezy broadcast was not stored"
