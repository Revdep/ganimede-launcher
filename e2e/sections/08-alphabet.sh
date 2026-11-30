alphabet_at_start() { has "Cerca app" && has Calendar && ! kbd; }
# The G header's bounds mark the list's position: after a scroll back, uiautomator can miss the rows above it (Calendar).
# (Its top may differ by a few px: classic's drawer settles a little after the first dump.)
gy() { _tb G && TB=${TB#*,} && echo "${TB%%]*}"; }
at_g0() { local y; y=$(gy) && [ $((y - G0 < 0 ? G0 - y : y - G0)) -lt 60 ]; }
alphabet_moved() { has "Cerca app" && ! at_g0; }
open_browsing_at_start() {
  local mode="$1" mirrored="$2" x n=0 # mirrored: left-hand use mirrors the List home only (c49f5d8), Classic keeps the right-hand sides
  wait_until 10 settled || return 1
  if [ "$mode" = list ]; then
    # Touch the drawn alphabet: unlike swipe-to-search this is browsing, so it opens without the keyboard.
    [ "$mirrored" = true ] && x=$(dp 29) || x=$((W - $(dp 29)))
    A shell input tap "$x" $((H * 6 / 10))
  else
    # Classic's drawer follows a slow pull and opens in browsing mode too.
    A shell input swipe $((W / 2)) $((H * 6 / 10)) $((W / 2)) $((H / 5)) 1000
  fi
  wait_until 10 has "Cerca app" || return 1
  # has Calendar is true with the row half off the top: in list mode keep pulling until G stops moving, i.e. the list is at its top
  # (the 29 dp tap lands on a letter, which scrolls the list to it; G0 read mid-list was 123 px above the real top, 28 Nov z-home)
  local prev=x
  while [ $n -lt 8 ] && { ! has Calendar || { [ "$mode" = list ] && [ "$(gy)" != "$prev" ]; }; }; do # guard-ok: loop control, not a check
    prev=$(gy)
    # A drag that stops before the release: a swipe's fling at the list's top closes the list (HomeScreen.onFling), and the
    # confirming pull that sees G no longer move is made at the top (28 Nov, run 46112177069: list closed, shade open).
    A shell "input motionevent DOWN $((W / 2)) $((H * 2 / 10)); input motionevent MOVE $((W / 2)) $((H * 9 / 10)); sleep 0.3; input motionevent UP $((W / 2)) $((H * 9 / 10))"
    wait_until 10 settled
    n=$((n + 1))
  done
  wait_until 10 alphabet_at_start && wait_until 10 settled # G0 is read from here: a list still moving gives a wrong start
}


step "List mode: the alphabet wave and the Back gesture over it"
seed list
ax=$((W - $(dp 29))); ay=1500   # middle of the 58 dp letter column, halfway down the letters
A exec-out screencap -p > "$OUT/wave-rest.png"
A shell input motionevent DOWN $ax $ay; sleep 0.3; A shell input motionevent MOVE $ax $((ay + 40)); sleep 0.4   # finger held on the letters
A exec-out screencap -p > "$OUT/wave-held.png"
A shell input motionevent UP $ax $((ay + 40))
crop="$(dp 160)x900+$((W - $(dp 160)))+$((ay - 450))"
diff=$(FUZZ=10% fdiff "$OUT/wave-rest.png" "$OUT/wave-held.png" "$crop")
[ "${diff:-0}" -gt 2000 ] && ok "holding the letters bends them into the wave ($diff px changed)" || ko "the alphabet wave didn't move (${diff:-0} px changed)"
wait_until 3 settled
hasnt "Impostazioni Ganimede" && ok "a hold on the letters stays with the letters" \
  || { ko "a hold on the letters opened the home menu (or the screen was not read)"; A shell input keyevent KEYCODE_BACK; wait_until 5 hasnt "Impostazioni Ganimede"; }
A shell input keyevent KEYCODE_HOME   # touching the letters opened the app list: back to the home
wait_until 5 focus; wait_until 3 settled
A shell input swipe 540 1900 540 1900 1500
wait_until 5 has "Impostazioni Ganimede" && ok "a long-press under the favourites opens the home menu" || ko "no home menu to close"
A shell input swipe $((W - 2)) $ay 640 $ay 250   # the system Back swipe from the alphabet's edge
wait_until 5 hasnt "Impostazioni Ganimede" && ok "Back from the alphabet's edge closes the menu" || { ko "Back from the alphabet's edge didn't work"; A shell input keyevent KEYCODE_BACK; }


step "Old apps_offset 4: a swipe down inside the 32 dp strip scrolls the alphabet"
seed list int apps_offset 4
edge=$(dp 20)
A shell input swipe "$edge" $((H / 2)) "$edge" $((H * 8 / 10)) 500
wait_until 10 has "Cerca app" && hasnt Calendar \
  && ok "old apps_offset 4: a swipe down inside the 32 dp strip scrolls the alphabet" \
  || ko "old apps_offset 4: a swipe down inside the 32 dp strip didn't scroll the alphabet"

for mode in list classic; do
  for handed in false true; do
    step "Alphabet edges and drag over an icon: $mode, left-handed=$handed"
    seed "$mode" boolean left_handed "$handed"
    # left-hand use mirrors the List home only: in Classic the alphabet and the gestures stay where the right hand has them
    mirrored=false; [ "$mode" = list ] && [ "$handed" = true ] && mirrored=true
    if ! open_browsing_at_start "$mode" "$mirrored"; then
      ko "$mode, left-handed=$handed: browsing didn't settle at Calendar without the keyboard"
      continue
    fi
    # One dump can miss the header (run 46165908960: G drawn in fail-1.png, absent from the dump): read again, as every check does.
    wait_until 5 eval 'gy >/dev/null' && G0=$(gy) || { ko "$mode, left-handed=$handed: no G header at the start"; continue; }
    # Over the icons the drag belongs to the list: up can only be the list, never the alphabet (already at A).
    if [ "$mirrored" = true ]; then icon=$((W - $(dp 60))); else icon=$(dp 60); fi
    A shell input swipe "$icon" $((H * 8 / 10)) "$icon" $((H * 3 / 10)) 500
    wait_until 10 hasnt Calendar \
      && ok "$mode, left-handed=$handed: a vertical drag over an icon scrolls the list" \
      || ko "$mode, left-handed=$handed: a vertical drag over an icon didn't scroll the list"
    # A pull down from the top would close classic's drawer: judge each fling only once it has settled.
    # Swiping down on a list already at the top closes it: each retry covers only the gap left to G0 (all of it while G is off screen), and stops once the list is closed.
    for _ in 1 2 3; do
      at_g0 && break
      has "Cerca app" || break
      gap=$((H * 5 / 10)); y=$(gy) && [ $((G0 - y)) -gt 0 ] && gap=$((G0 - y))
      A shell input swipe "$icon" $((H * 3 / 10)) "$icon" $((H * 3 / 10 + gap)) 500; wait_until 10 settled
    done
    has "Cerca app" || ko "$mode, left-handed=$handed: the swipe back closed the app list"
    at_g0 || ko "$mode, left-handed=$handed: the list didn't come back to the start (G at $(gy), start $G0)" # a fling may stop short of the top
    # The opposite edge owns a fixed 32 dp strip, independent of where the rows begin.
    if [ "$mirrored" = true ]; then edge=$((W - $(dp 20))); side=right
    else edge=$(dp 20); side=left; fi
    A shell input swipe "$edge" $((H / 2)) "$edge" $((H * 8 / 10)) 500
    wait_until 10 alphabet_moved \
      && ok "$mode, left-handed=$handed: the opposite $side edge scrolls the alphabet" \
      || ko "$mode, left-handed=$handed: the opposite $side edge didn't scroll the alphabet"
  done
done
