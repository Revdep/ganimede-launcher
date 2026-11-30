# Settings, first half (the second is 06-settings-b: arrows, offsets). On a configured app: each brick of the home screen is picked by its name
# under the preview, its position arrows change the preview and the setting, and holding an arrow repeats; a brick is
# also dragged in the preview, and Undo takes that back.
# font_scale S: the system font scale, then the signal of the settings being rebuilt (Android relaunches the activity: the event log
# counts it) and the screen settling; a scale already set needs none. No pause, no check on the old screen.
font_scale() {
  local cur; cur=$(A shell settings get system font_scale | tr -d '\r'); [ "$cur" = null ] && cur=1.0
  [ "$cur" = "$1" ] && return 0
  # cleared first: a count of the lines in a full ring buffer stays the same when an old one drops out (CI, 2 runs)
  A logcat -b events -c
  setting system font_scale "$1" || return 1
  relaunched() { A logcat -d -b events | grep -q wm_relaunch; }
  wait_until 10 relaunched && wait_until 5 settled || { ko "font scale $1: the settings were not rebuilt"; return 1; }
}

step "Settings: List mode pills"
seed
A shell input swipe 540 1500 540 1500 1500; tap "Impostazioni Ganimede"; tap "Personalizza"
wait_until 5 has "Orologio" && has "Data e meteo" && ok "List: clock and line have their own bricks" || ko "List clock or line brick missing"
pill "Temi"
expect "Temi"   # the pill opens its page (which pills List offers: BricksTest.testPillsOfEachMode)
