# Animations: end states (the pop-up's dim goes with it; the drawer's own end states are 02-drawer and 11-gestures).
# w0: the home at rest, the reference of the steps below; each starts from its own seed
release_at() { A shell input swipe 540 1900 540 $((1900 - $1)) 1500; } # a slow 1.5 s pull up from the bottom, released
home_at_rest() { seed classic; wait_until 10 settled; w0=$(wall); [ -n "$w0" ] || ko "no wallpaper crop of the home at rest (screencap failed)"; }

step "Home role starts one MainActivity"
seed classic
A shell input keyevent KEYCODE_HOME; wait_until 5 focus
n=$(A shell dumpsys activity activities | grep -o "Hist *#[0-9]*: ActivityRecord{[0-9a-f]* u[0-9]* $PK/.MainActivity" | sort -u | wc -l) # live task entries only: the dump also lists past orientation sources
[ "$n" -eq 1 ] && ok "one home activity after Home" || ko "$n home activities after Home, expected one"

step "Drawer: released mid-way, still, it glides to the nearer end (a slow drag is never a long-press)"
home_at_rest
release_at 300
wait_until 3 settled; wait_until 3 wall_is "$w0" && ok "short release: back home, no dim" || ko "short release didn't fall back home"
hasnt "Cerca app" && ok "short release: drawer shut" || ko "short release left the drawer open"
hasnt "Scegli le app della Home" && ok "short release: no home menu" || ko "slow drag opened the home menu"
release_at 1200
wait_until 5 has "Cerca app" && ok "long release: the drawer opens" || ko "long release didn't open the drawer"
A shell input keyevent KEYCODE_BACK
wait_until 5 hasnt "Cerca app"; wait_until 3 wall_is "$w0" || ko "home differs after closing the drawer"

step "Pop-up: open shows its text, Back removes text and dim"
home_at_rest
A shell input swipe 540 1300 540 1300 1500   # long-press on an empty spot: the home menu
expect "Scegli le app della Home"
wait_until 3 wall_not "$w0" && ok "the pop-up dims the wallpaper" || ko "the wallpaper isn't dimmed behind the pop-up"
A shell input keyevent KEYCODE_BACK
wait_until 5 hasnt "Scegli le app della Home" && ok "Back: the pop-up text is gone" || ko "the pop-up text is still there after Back"
wait_until 3 wall_is "$w0" && ok "Back: the dim is removed (wallpaper pixels as before)" || ko "the wallpaper stays dimmed after Back"

step "Pop-up: open and immediately Back"
home_at_rest
A shell input swipe 540 1300 540 1300 1500
wait_until 5 has "Scegli le app della Home"   # long-press fired: the pop-up is opening
A shell input keyevent KEYCODE_BACK
wait_until 5 hasnt "Scegli le app della Home" && ok "open + immediate Back: closed" || ko "pop-up not closed after an immediate Back"
wait_until 3 wall_is "$w0" && ok "open + immediate Back: no dim left" || ko "dim left after open + immediate Back"

