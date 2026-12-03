# Animations: end states (the pop-up's dim goes with it).
# w0: the home at rest, the reference of the steps below; each starts from its own seed
home_at_rest() { seed; wait_until 10 settled; w0=$(wall); [ -n "$w0" ] || ko "no wallpaper crop of the home at rest (screencap failed)"; }

step "Home role starts one MainActivity"
seed
A shell input keyevent KEYCODE_HOME; wait_until 5 focus
n=$(A shell dumpsys activity activities | grep -o "Hist *#[0-9]*: ActivityRecord{[0-9a-f]* u[0-9]* $PK/.MainActivity" | sort -u | wc -l) # live task entries only: the dump also lists past orientation sources
[ "$n" -eq 1 ] && ok "one home activity after Home" || ko "$n home activities after Home, expected one"

step "Pop-up: open shows its text, Back removes text and dim"
home_at_rest
A shell input swipe 540 "$FREE_Y" 540 "$FREE_Y" 1500   # long-press on an empty spot: the home menu
expect "Impostazioni Ganimede"
wait_until 3 wall_not "$w0" && ok "the pop-up dims the wallpaper" || ko "the wallpaper isn't dimmed behind the pop-up"
A shell input keyevent KEYCODE_BACK
wait_until 5 hasnt "Impostazioni Ganimede" && ok "Back: the pop-up text is gone" || ko "the pop-up text is still there after Back"
wait_until 3 wall_is "$w0" && ok "Back: the dim is removed (wallpaper pixels as before)" || ko "the wallpaper stays dimmed after Back"

step "Pop-up: open and immediately Back"
home_at_rest
A shell input swipe 540 "$FREE_Y" 540 "$FREE_Y" 1500
wait_until 5 has "Impostazioni Ganimede"   # long-press fired: the pop-up is opening
A shell input keyevent KEYCODE_BACK
wait_until 5 hasnt "Impostazioni Ganimede" && ok "open + immediate Back: closed" || ko "pop-up not closed after an immediate Back"
wait_until 3 wall_is "$w0" && ok "open + immediate Back: no dim left" || ko "dim left after open + immediate Back"

