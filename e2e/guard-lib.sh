#!/usr/bin/env bash
# guard.sh runs this before any device is touched: lib.sh's pure helpers (edit_prefs, typ, differ) run under `set -u`, as run.sh
# runs them, against made-up data and a fake adb. A `$3: unbound variable` (edit_prefs del, run 46108965810) is caught here,
# not by a shard that stopped mid-suite. Needs ImageMagick like lib.sh does; without it there is nothing to run, and it says so.
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
command -v magick >/dev/null && command -v compare >/dev/null || { echo "guard-lib: no ImageMagick, helpers not exercised" >&2; exit 0; }
T=$(mktemp -d); trap 'rm -rf "$T" "/tmp/ganimede-e2e-emulator-guard-$$.lock"' EXIT
mkdir "$T/bin"
cat > "$T/bin/adb" <<'FAKE' # only what lib.sh's start and the helpers below ask of a device
#!/usr/bin/env bash
[ "$1" = -s ] && shift 2
# offline: get-state says so (and the device is back after it was asked), every other command fails as adb does
[ -e "$FAKE_OFFLINE" ] && [ "$*" != get-state ] && exit 1 # quiet: run.sh prints the guard into run.log
case "$*" in
  "shell false") exit 3 ;;
  "shell getprop sys.boot_completed") echo 1 ;;
  "shell wm density") echo "Physical density: 420" ;;
  "shell wm size") echo "Physical size: 1080x2424" ;;
  "shell settings get "*) echo null ;;
  "exec-out run-as org.ganimede.launcher cat shared_prefs/ganimede.xml") if [ -e "$FAKE_PREFS.cut" ]; then rm -f "$FAKE_PREFS.cut"; head -2 "$FAKE_PREFS"; else cat "$FAKE_PREFS"; fi ;; # .cut: the next read stops before </map>
  "shell dumpsys input_method") echo "mInputShown=true" ;;
  "exec-out screencap -p") [ -z "${FAKE_PNG:-}" ] || cat "$FAKE_PNG" ;; # no FAKE_PNG: a screenshot that failed
  "shell pidof system_server") echo "${FAKE_SS:-}" ;;
  "shell service check "*) echo "Service $4: found" ;;
  "shell ps -o STIME -p "*) printf 'STIME\n04:30:08\n' ;;
  "get-state") if [ -e "$FAKE_OFFLINE" ]; then rm -f "$FAKE_OFFLINE"; echo offline; else echo device; fi ;;
  "shell input text "*) if [ -e "$FAKE_FIELD.drop" ]; then rm -f "$FAKE_FIELD.drop"; else printf %s "${4//%s/ }" >> "$FAKE_FIELD"; fi ;; # .drop: the next text is lost
  "shell run-as org.ganimede.launcher sh -c 'mkdir -p shared_prefs && cat > "*) cat > "$FAKE_PREFS" ;; # put_prefs
  "shell cmd notification allow_listener "*) : > "$FAKE_NOTIF.allowed"; [ -e "$FAKE_NOTIF.denied" ] && [ ! -e "$FAKE_NOBIND" ] && : > "$FAKE_NOTIF.bound" ;; # binds only on a fresh grant
  "shell cmd notification disallow_listener "*) rm -f "$FAKE_NOTIF.bound" "$FAKE_NOTIF.allowed"; : > "$FAKE_NOTIF.denied" ;;
  "shell dumpsys notification") printf 'Live notification listeners:\n'; [ -e "$FAKE_NOTIF.bound" ] && echo "  NotifService"; echo 'Snoozed notification listeners:' ;;
  "shell input tap"*) echo "tap ${*:4}" >> "$FAKE_INPUT"; [ $# -eq 5 ] || exit 255 ;; # as Android: no coordinates is "Argument expected"
  "shell input swipe "*) echo "swipe ${*:4}" >> "$FAKE_INPUT" ;;
  "exec-out uiautomator dump /dev/tty")
    if [ -s "$FAKE_VIEW" ]; then # "id swipes bounds": a page whose view with that id shows once that many swipes were sent
      read -r id need b < "$FAKE_VIEW"; s=$(grep -c '^swipe' "$FAKE_INPUT" 2>/dev/null)
      printf '<hierarchy><node resource-id="org.ganimede.launcher:id/other_row" text="" bounds="[0,0][1080,100]" />'
      [ "${s:-0}" -ge "$need" ] && printf '<node resource-id="org.ganimede.launcher:id/%s" text="" bounds="%s" />' "$id" "$b"
      printf '</hierarchy>\n'
    else printf '<hierarchy><node class="android.widget.EditText" text="%s" focused="true" bounds="[0,0][1,1]" /></hierarchy>\n' "$(cat "$FAKE_FIELD")"; fi ;;
esac
FAKE
chmod +x "$T/bin/adb"
export PATH="$T/bin:$PATH" FAKE_FIELD="$T/field" FAKE_OFFLINE="$T/offline" FAKE_NOTIF="$T/notif" FAKE_NOBIND="$T/nobind" FAKE_VIEW="$T/view" FAKE_INPUT="$T/input"; : > "$FAKE_FIELD"
fails=0
n() { ! "$@"; } # n command…: it must fail (t's command is a function of lib.sh, which a bash -c would not see)
t() { # t description command…: the command must succeed
  local d=$1; shift; "$@" || { echo "guard-lib: $d" >&2; fails=$((fails + 1)); }
}
SERIAL="emulator-guard-$$"; LIB="$HERE/lib.sh"; HERE_E2E=$HERE; HERE="$T"; . "$LIB" # a made-up emulator and a scratch HERE: nothing of the checkout's e2e/out is touched
exec 9>&-; trap - EXIT; trap 'rm -rf "$T" "/tmp/ganimede-e2e-emulator-guard-$$.lock"' EXIT # lib.sh's own trap and lock are not needed from here
CLEANUP=(); FAIL=0

# edit_prefs: every kind, a value with &, and del as the last word with no value (the case that stopped run 46108965810)
P="$T/prefs.xml"
printf "<map>\n    <int name=\"a\" value=\"1\" />\n    <string name=\"gone\">x</string>\n    <set name=\"s\">\n        <string>old</string>\n    </set>\n</map>\n" > "$P"
edit_prefs "$P" int a 2 float fab_y 0.9 boolean b true string c 'x&y' set s item del gone
t "edit_prefs: int replaced"     grep -q '<int name="a" value="2" />' "$P"
t "edit_prefs: float written" grep -q '<float name="fab_y" value="0.9" />' "$P"
t "edit_prefs: boolean written"  grep -q '<boolean name="b" value="true" />' "$P"
t "edit_prefs: a & stays a &"    grep -q '<string name="c">x&y</string>' "$P"
t "edit_prefs: set replaced whole" grep -q '<set name="s"><string>item</string></set>' "$P"
t "edit_prefs: old set item gone" n grep -q "<string>old</string>" "$P"
t "edit_prefs: del removed the key" n grep -q gone "$P"
t "edit_prefs: del alone, no value" edit_prefs "$P" del a
t "edit_prefs: del alone removed the key" n grep -q 'name="a"' "$P"

for kind in int float boolean string set; do # a kind with no value is a ko (counted in FAIL), never an unbound $3
  FAIL=0; edit_prefs "$P" $kind k >/dev/null; r=$?
  t "edit_prefs $kind without a value: ko and return 1" test "$r" = 1 -a "$FAIL" = 1
done
FAIL=0

# pref_lacks / set_lacks: false on an empty or half file, whatever they are asked; true only on a whole file lacking the value
# (the fake device's run-as cat answers with $FAKE_PREFS)
FAKE_PREFS="$T/device-prefs"; export FAKE_PREFS
: > "$FAKE_PREFS"
n pref_lacks fav calendar;  t "pref_lacks: an empty file is not a pass" test $? = 0
n set_lacks hidden settings; t "set_lacks: an empty file is not a pass" test $? = 0
printf "<map>\n    <string name=\"fav\">a/b</string>\n    <set name=\"hidden\">\n        <string>x</string>\n    </set>\n</map>\n" > "$FAKE_PREFS"
t "pref_lacks: whole file, value absent" pref_lacks fav calendar
n pref_lacks fav a/b;       t "pref_lacks: whole file, value present is false" test $? = 0
t "set_lacks: whole file, item absent" set_lacks hidden settings
n set_lacks hidden x;       t "set_lacks: whole file, item present is false" test $? = 0
printf "<map>\n    <set name=\"hidden\" />\n    <set name=\"other\">\n        <string>settings</string>\n    </set>\n</map>\n" > "$FAKE_PREFS"
t "set_lacks: a self-closed (empty) set holds nothing, whatever the next set holds" set_lacks hidden settings
head -2 "$FAKE_PREFS" > "$T/half"; cp "$T/half" "$FAKE_PREFS"
n pref_lacks fav calendar;  t "pref_lacks: a file cut before </map> is not a pass" test $? = 0

# typ: the text arrives once, spaces included, into an empty field and into one that holds something
typ "cal bar"
t "typ: empty field holds the text" test "$(field)" = "cal bar"
typ "zz"
t "typ: a field with text takes more" test "$(field)" = "cal barzz"

# typ: a text lost once is typed again, and the second try says so (a WARN the CI result counts: a lost key is never silent)
: > "$FAKE_FIELD"; : > "$FAKE_FIELD.drop"; said=$(typ "lost once")
t "typ: a lost text is typed again" test "$(field)" = "lost once"
t "typ: ... and the retry is a WARN" grep -q '^  WARN: typ' <<<"$said"
: > "$FAKE_FIELD"; said=$(typ "first time")
t "typ: no WARN when the first try lands" n grep -q WARN <<<"$said"

# typ: a device offline when the text is sent (run 46121849360) is waited for, and the text is not lost
: > "$FAKE_FIELD"; : > "$FAKE_OFFLINE"; typ "back on"
t "typ: an offline device is waited for, then the text arrives" test "$(field)" = "back on"

# A: a command sent while adb has the device offline (run 46142791599, perms: 22 calls in 0.14 s, a step lost) waits for it and is sent again
: > "$FAKE_OFFLINE"
t "A: an offline device is waited for, then the command answers" test "$(A shell wm density 2>/dev/null)" = "Physical density: 420"
rm -f "$FAKE_OFFLINE"; A shell false; r=$? # the device back, whatever A did
t "A: a command that fails on a live device keeps its own exit code" test "$r" = 3

# put_prefs: through A, a device offline when the prefs are sent (run 46142770825, icons-c: a work profile's first boot) is waited for,
# and the prefs are written, not a ko
FAIL=0; : > "$FAKE_PREFS"; echo '<map />' > "$T/new"; : > "$FAKE_OFFLINE"; put_prefs "$T/new" 2>/dev/null
t "put_prefs: an offline device is waited for, then the prefs are written" test "$(cat "$FAKE_PREFS")" = '<map />' -a "$FAIL" = 0
FAIL=0

# setp: a read of the prefs cut before </map> is read again; one that never comes whole is a ko, and nothing is written
eval "_start_home_real() $(declare -f start_home | tail -n +2)"; start_home() { :; } # no home to restart here
printf "<map>\n    <int name=\"a\" value=\"1\" />\n    <boolean name=\"onboarded\" value=\"true\" />\n</map>\n" > "$FAKE_PREFS"; : > "$FAKE_PREFS.cut"; FAIL=0
setp int a 2
t "setp: a cut read is read again, the edit is written" grep -q '<int name="a" value="2" />' "$FAKE_PREFS"
t "setp: ... with the rest of the prefs" grep -q 'name="onboarded"' "$FAKE_PREFS"
t "setp: ... and no ko" test "$FAIL" = 0
head -2 "$FAKE_PREFS" > "$T/half"; cp "$T/half" "$FAKE_PREFS"; FAIL=0
eval "_wait_until_real() $(declare -f wait_until | tail -n +2)"; wait_until() { "${@:2}"; } # one try: no 5 s of waiting here
setp int a 3 >/dev/null
t "setp: a read never whole is a ko" test "$FAIL" = 1
t "setp: ... and the prefs are not written" cmp -s "$T/half" "$FAKE_PREFS"
eval "wait_until() $(declare -f _wait_until_real | tail -n +2)"; eval "start_home() $(declare -f _start_home_real | tail -n +2)"; FAIL=0

# notif_on: a grant Android does not act on (the listener stays unbound, run 46130905709) is followed by a fresh one, which binds
FAIL=0
eval "_wait_until_real() $(declare -f wait_until | tail -n +2)"; wait_until() { "${@:2}"; } # the fake binds at once: one try, not 10 s
said=$(notif_on)
t "notif_on: the fresh grant is a WARN (a bind Android skipped is never silent)" grep -q '^  WARN: notif_on' <<<"$said"
A shell cmd notification disallow_listener x; rm -f "$FAKE_NOTIF.denied" # back to never granted
t "notif_on: unbound after the first grant, bound after the fresh one" notif_on >/dev/null
t "notif_on: the listener is bound" notif_bound
t "notif_on: no ko" test "$FAIL" = 0
eval "wait_until() $(declare -f _wait_until_real | tail -n +2)"
# a listener that never binds: notif_on says so (one ko) and leaves the access granted, so the steps after it do not run revoked
: > "$FAKE_NOBIND"; rm -f "$FAKE_NOTIF.bound" "$FAKE_NOTIF.denied" "$FAKE_NOTIF.allowed"; FAIL=0
eval "_wait_until_real() $(declare -f wait_until | tail -n +2)"; wait_until() { return 1; } # no 2 x 10 s of waiting here
notif_on
t "notif_on: a listener that never binds is one ko" test "$FAIL" = 1
t "notif_on: ... and the access stays granted" test -e "$FAKE_NOTIF.allowed"
eval "wait_until() $(declare -f _wait_until_real | tail -n +2)"; rm -f "$FAKE_NOBIND"; FAIL=0

# ko in a subshell ($(...), a pipe) raises FAIL there only: the verdict (fails) still counts it, once per failure, a multi-line message included
rm -f "$OUT/ko.log"; FAIL=0; said=$(ko "one
two" 2>/dev/null); ko "in the shell" >/dev/null 2>&1
t "fails: a ko in a subshell does not move FAIL" test "$FAIL" = 1
t "fails: ... but the verdict counts both kos" test "$(fails)" = 2
rm -f "$OUT/ko.log"; FAIL=0
t "fails: no ko, no failure" test "$(fails)" = 0

# near/moved: an empty operand (a node not found) is false and a ko, never an arithmetic error that skips both ok and ko
r=bad; near "" 5 10 2>/dev/null; r=$? # $(( - 5)) is -5: within 10
t "near: an empty operand is false" test "$r" = 1
r=bad; near 5 "" 3 2>/dev/null; r=$?
t "near: an empty second operand is false" test "$r" = 1
t "near: within the tolerance" near 10 12 3
n near 10 14 3; t "near: beyond the tolerance is false" test $? = 0
FAIL=0; moved "clock" y "" "" 0 >/dev/null 2>&1
t "moved: an empty position is a ko" test "$FAIL" = 1
FAIL=0; moved "clock" y 100 108 8 >/dev/null
t "moved: the expected move is no ko" test "$FAIL" = 0
FAIL=0

# wall / wall_is / wall_not: a screenshot that failed is no hash (md5 of nothing is d41d8cd9...) and no pass of either check
r=bad; h=$(wall); r=$?
t "wall: a failed screenshot is an error" test "$r" != 0
t "wall: ... with no hash" test -z "$h"
n wall_not "0123abcd"; t "wall_not: a failed screenshot is not a pass" test $? = 0
n wall_is "";          t "wall_is: a failed screenshot is not a pass, even against a failed one" test $? = 0
magick -size 1080x2424 xc:red "$T/screen.png"; export FAKE_PNG="$T/screen.png"
h=$(wall)
t "wall: a screenshot gives a hash" test -n "$h" -a "$h" != d41d8cd98f00b204e9800998ecf8427e
t "wall_is: the same screen" wall_is "$h"
n wall_not "$h";       t "wall_not: the same screen is false" test $? = 0
unset FAKE_PNG

# differ: two pictures that differ, two that don't, a missing file ("no", not "differ")
magick -size 4x4 xc:red "$T/r.png"; magick -size 4x4 xc:blue "$T/b.png"; cp "$T/r.png" "$T/r2.png"
t "differ: red and blue differ" differ "$T/r.png" "$T/b.png"
t "differ: red and red don't" n differ "$T/r.png" "$T/r2.png"
t "differ: a missing file is no difference" n differ "$T/r.png" "$T/none.png"

# system_check: no ko while the system server is the one the run started with; one ko, with its evidence file, when it changed
SS_PID=562; export FAKE_SS=562; FAIL=0
t "system_check: the same system server is no ko" system_check
t "system_check: nothing counted while it runs" test "$FAIL" = 0
FAKE_SS=11563; said=$(system_check); r=$?; FAIL=0; system_check >/dev/null # once for its words, once for its count
t "system_check: a new system server is a ko" test "$r" = 1 -a "$FAIL" = 1
t "system_check: the ko says when and which pids" grep -q 'system_server restarted at 04:30:08 (pid 562 -> 11563)' <<<"$said"
t "system_check: the evidence is kept" test -s "$OUT/system-restart-1.txt"
FAIL=0
t "system_check: the restart counts once" system_check
t "system_check: no second ko" test "$FAIL" = 0

# tapid id (issue 231): taps the view with that resource id at its centre, scrolling up to 3 times to find it; never found, a ko naming
# the id and no tap. The six copies in the photo sections did `read <<<"$(rcx)"`, which succeeds on rcx's miss: `input tap` with no
# coordinates, "done", never a scroll (run 47668129540). The fake page above shows the id after FAKE_VIEW's number of swipes.
eval "_wait_until_real() $(declare -f wait_until | tail -n +2)"; wait_until() { "${@:2}"; } # the fake page is still at once: one try
: > "$FAKE_INPUT"; echo 'settings_notifications 0 [100,200][300,400]' > "$FAKE_VIEW"; FAIL=0
tapid settings_notifications >/dev/null 2>&1; r=$?
t "tapid: a view on screen is tapped (exit 0)" test "$r" = 0
t "tapid: ... once, at its centre (200 300), with no scroll" test "$(cat "$FAKE_INPUT")" = "tap 200 300"
t "tapid: ... and no ko" test "$FAIL" = 0
: > "$FAKE_INPUT"; echo 'settings_badge_look 1 [0,1200][1080,1400]' > "$FAKE_VIEW"; FAIL=0
tapid settings_badge_look >/dev/null 2>&1; r=$?
t "tapid: a view below the fold is tapped after a scroll (exit 0)" test "$r" = 0
t "tapid: ... one scroll, then one tap" test "$(cut -d' ' -f1 "$FAKE_INPUT" | paste -sd' ')" = "swipe tap"
t "tapid: ... at the centre it has after the scroll (540 1300)" test "$(tail -1 "$FAKE_INPUT")" = "tap 540 1300"
t "tapid: ... and no ko" test "$FAIL" = 0
: > "$FAKE_INPUT"; echo 'settings_badge_look 3 [0,1200][1080,1400]' > "$FAKE_VIEW"; FAIL=0 # the boundary: it looks once more after its 3rd scroll
tapid settings_badge_look >/dev/null 2>&1; r=$?
t "tapid: a view that shows after exactly 3 scrolls is tapped (exit 0)" test "$r" = 0
t "tapid: ... three scrolls, then one tap" test "$(cut -d' ' -f1 "$FAKE_INPUT" | paste -sd' ')" = "swipe swipe swipe tap"
t "tapid: ... and no ko" test "$FAIL" = 0
: > "$FAKE_INPUT"; echo 'settings_badge_look 99 [0,1200][1080,1400]' > "$FAKE_VIEW"; FAIL=0; rm -f "$OUT/ko.log"
tapid settings_badge_look > "$T/said" 2>&1; r=$?
t "tapid: a view never found fails (exit non-zero)" test "$r" != 0
t "tapid: ... after scrolling 3 times" test "$(grep -c '^swipe' "$FAKE_INPUT")" = 3
t "tapid: ... with no tap at all (none without coordinates)" n grep -q '^tap' "$FAKE_INPUT"
t "tapid: ... and one ko" test "$FAIL" = 1
t "tapid: ... whose message names the id" grep -q 'FAIL: .*settings_badge_look' "$T/said"
: > "$FAKE_INPUT"; FAIL=0; rm -f "$OUT/ko.log"
tapid settings_badge_look 202-dark > "$T/said" 2>&1
t "tapid: a label names the case the miss belongs to" grep -q 'FAIL: no view with id settings_badge_look to tap (for 202-dark)' "$T/said"
t "tapid: ... in its one ko" test "$FAIL" = 1
eval "wait_until() $(declare -f _wait_until_real | tail -n +2)"; rm -f "$FAKE_VIEW" "$OUT/ko.log"; FAIL=0

# steps.awk (STEP=…): the preamble and the matching blocks only, a loop of steps as one block, the file's line numbers kept
printf '%s\n' 'pre=1' 'helper() { :; }' 'step "Alpha one"' 'a1' 'step "Beta two" # why' 'b1' 'for m in x y; do' '  step "Gamma: $m"' '  g1' 'done' 'after' > "$T/sec.sh"
cut_to() { STEP=$1 awk -f "$HERE_E2E/steps.awk" "$T/sec.sh"; }
t "steps: the preamble and its helpers stay" grep -qx 'helper() { :; }' <(cut_to Beta)
t "steps: the matching step runs, on its own line" test "$(cut_to Beta | sed -n 6p)" = b1
t "steps: a step that does not match is left out" n grep -qx a1 <(cut_to Beta)
t "steps: a loop of steps is left out when no title matches" n grep -q g1 <(cut_to '^Beta two$')
t "steps: a loop matches on a title inside it, what follows it included" test "$(cut_to 'Gamma: \$m' | grep -c 'g1\|after\|^done')" = 3
t "steps: the loop's match leaves the other steps out" n grep -qx b1 <(cut_to Gamma)
t "steps: as many lines as the file" test "$(cut_to Alpha | wc -l)" = 11
n cut_to Delta >/dev/null;   t "steps: no title matches, exit 1 (the section is skipped)" test $? = 0

[ $fails = 0 ] || { echo "guard-lib: $fails helper check(s) failed under set -u (lib.sh)" >&2; exit 1; }
