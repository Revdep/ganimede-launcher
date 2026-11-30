# gestures: the home gestures (swipe down shows the shade, a pulled sheet, the flashlight button).
step "Gestures: swipe down shows the shade"
seed
A shell input swipe $((W / 2)) $((H * 4 / 10)) $((W / 2)) $((H * 8 / 10)) 200
shade() { A shell dumpsys window | grep -q "mCurrentFocus.*NotificationShade"; }
wait_until 5 shade && ok "swipe down: the notification shade has the focus" || ko "swipe down: no shade"
shot 44-shade
A shell input keyevent KEYCODE_BACK
wait_until 5 focus && ok "Back closes the shade: home again" || ko "shade still up after Back"

step "Gestures: a sheet pulled a quarter closes, a short pull springs back"
seed
read -r cx0 cy0 <<<"$(cx Calendar)"
A shell input swipe "$cx0" "$cy0" "$cx0" "$cy0" 1300
# no sheet: expect's ko, and the pulls are not tried (run 46150412800: `set -- $b` on no bounds stopped the section under set -u)
if expect "Rinomina" && xy=$(cx "Rinomina"); then
  read -r _ ry <<<"$xy"
  sheet_h=$((H - ry + $(dp 160))) # about the sheet: from its title to the screen bottom
  A shell input swipe $((W / 2)) "$ry" $((W / 2)) $((ry + sheet_h / 10)) 1500 # a tenth: short, slow
  wait_until 5 settled
  has "Rinomina" && ok "short slow pull: the sheet springs back" || ko "short pull closed the sheet"
  A shell input swipe $((W / 2)) "$ry" $((W / 2)) $((ry + sheet_h * 4 / 10)) 1500 # beyond a quarter, slow
  wait_until 5 hasnt "Rinomina" && ok "pulled past a quarter: the sheet closes" || ko "the sheet stayed after a long pull"
fi

step "Gestures: the flashlight button's first tap reaches the torch and the app says what came of it (issue 065)"
# The first-tap decision is TorchTest's. Here: the tap reaches the torch and the app logs the result ("torch on=true|false" on a
# phone, "torch unavailable: …" where there is no usable flash: the AVD's tile reads "Flashlight, Camera in use"). On a phone
# the torch is switched off again.
seed string fab_tap torch
A logcat -b main -c
torch_log() { A logcat -d -s Ganimede:I | grep -oE 'torch (on=(true|false)|unavailable[^ ]*.*)' | tail -1; }
read -r fx fy <<<"$(cx "desc:Pulsante Ganimede")"; A shell input tap "$fx" "$fy"
wait_until 5 eval '[ -n "$(torch_log)" ]' && ok "the first tap reached the torch: $(torch_log)" || ko "the first tap left no torch line in the log"
if [ "$(torch_log)" = "torch on=true" ]; then
  A shell input tap "$fx" "$fy"
  wait_until 5 eval '[ "$(torch_log)" = "torch on=false" ]' && ok "the second tap switched it off" || ko "the torch was left on: $(torch_log)"
fi
