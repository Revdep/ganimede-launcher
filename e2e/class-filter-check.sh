#!/usr/bin/env bash
# Check, no emulator (issue 228): the instrumented class filter (workflow input `tests`, env CLASS, `-e class` of
# tools/instrument.sh) reaches `adb shell`, which parses it again in the device's shell: `X;id` would run `id` there.
# tools/class-filter.sh <value> decides: a Java class, a list A,B, or Class#method (letters, digits, _ . , #) exits 0
# silently ($ is refused: no nested test class exists); empty is "no filter" and exits 0; anything else exits non-zero
# naming the value. instrument.sh refuses a bad -e class, or an explicit -e class with an empty value, before it touches
# any device.
# Usage: e2e/class-filter-check.sh
HERE="$(cd "$(dirname "$0")/.." && pwd)"
bad=0
fail() { echo "FAIL: $1 (exit $rc)"; sed 's/^/    /' <<<"$out"; bad=1; }
filter() { out=$(bash "$HERE/tools/class-filter.sh" "$1" 2>&1); rc=$?; }

for v in org.ganimede.launcher.BadgeLookFlow \
         org.ganimede.launcher.BadgeLookFlow,org.ganimede.launcher.FabIconFlow \
         'org.ganimede.launcher.BadgeLookFlow#previewShowsTheFourMostUsedAppsMostUsedFirst'; do
  filter "$v"
  if [ $rc -eq 0 ] && [ -z "$out" ]; then echo "ok: '$v' is a valid class filter, accepted silently"
  else fail "'$v' must be accepted: exit 0, no output"; fi
done

filter ''
if [ $rc -eq 0 ] && [ -z "$out" ]; then echo "ok: an empty filter is 'no filter', accepted"
else fail "an empty filter must exit 0 with no output (it means: run all)"; fi

for v in 'X;id' 'X y' '$(id)' '`id`' 'X|id' 'X&&id' "X'" 'X"' $'X\nid' 'X>f' '-e' 'X/Y' \
         'org.ganimede.launcher.Outer$Inner_2'; do
  filter "$v"
  if [ $rc -ne 0 ] && grep -qF "invalid class filter: $v" <<<"$out"; then echo "ok: $(printf %q "$v") is refused, the message names it"
  else fail "$(printf %q "$v") must exit non-zero saying 'invalid class filter: <value>'"; fi
done

# instrument.sh refuses before its first adb call: no device here, so a validated value can only fail on adb, never earlier
out=$(bash "$HERE/tools/instrument.sh" no-such-device -e numShards 6 -e class 'X;id' 2>&1); rc=$?
if [ $rc -ne 0 ] && grep -qF "invalid class filter: X;id" <<<"$out" && ! grep -q 'no-such-device' <<<"$out"; then
  echo "ok: instrument.sh refuses -e class 'X;id' before touching any device"
else fail "instrument.sh -e class 'X;id' must stop with 'invalid class filter: X;id' before any adb call"; fi
# empty is "no filter" only when -e class is absent: an explicit -e class '' is a mistake, said before any adb call
out=$(bash "$HERE/tools/instrument.sh" no-such-device -e class '' 2>&1); rc=$?
if [ $rc -ne 0 ] && grep -qi 'empty' <<<"$out" && grep -qF -- '-e class' <<<"$out" && ! grep -q 'no-such-device' <<<"$out"; then
  echo "ok: instrument.sh refuses an explicit -e class '' before touching any device"
else fail "instrument.sh -e class '' must stop with a message naming the empty -e class before any adb call"; fi
out=$(bash "$HERE/tools/instrument.sh" no-such-device -e class org.ganimede.launcher.BadgeLookFlow 2>&1); rc=$?
if ! grep -q 'invalid class filter' <<<"$out"; then echo "ok: instrument.sh lets a valid -e class through (to adb)"
else fail "instrument.sh must not refuse -e class org.ganimede.launcher.BadgeLookFlow"; fi

exit $bad
