#!/usr/bin/env bash
# Check, no emulator (issue 226): e2e/instrumented-total.sh <dir> <class> sums the tests run by every instrumented shard
# (the am.log each shard leaves, the output of tools/instrument.sh) and is red when a class filter ran no test at all.
# A single shard at OK (0 tests) is fine with a filter (6 shards, a small class); only the total counts.
# Run 47640229746: tests=BadgeLookFlow (no package), OK (0 tests) in all 6 shards, the run green with nothing checked.
# Usage: e2e/instrumented-total-check.sh
HERE="$(cd "$(dirname "$0")" && pwd)"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
bad=0
empty=$'run 1/1:\n\nTime: 0.002\n\nOK (0 tests)\n\n'
two=$'run 1/1:\norg.ganimede.launcher.BadgeLookFlow:..\n\nTime: 14.31\n\nOK (2 tests)\n\n'
# Orchestrator's own lines for a failing shard, as run 47641346230 shard 4 printed them (stack traces cut to their first line)
failed=$'run 1/1:\n\norg.ganimede.launcher.BadgeLookFlow:....\nError in previewShowsTheFourMostUsedAppsMostUsedFirst(org.ganimede.launcher.BadgeLookFlow):\njava.lang.RuntimeException: java.util.concurrent.ExecutionException: androidx.test.espresso.IdlingResourceTimeoutException\n\tat androidx.test.espresso.Espresso.onIdle(Espresso.java:357)\n\n\nTime: 58.033\nThere was 1 failure:\n1) previewShowsTheFourMostUsedAppsMostUsedFirst(org.ganimede.launcher.BadgeLookFlow)\njava.lang.RuntimeException: java.util.concurrent.ExecutionException: androidx.test.espresso.IdlingResourceTimeoutException\n\tat androidx.test.espresso.Espresso.onIdle(Espresso.java:357)\n\nFAILURES!!!\nTests found: 5, Tests run: 5,  Failures: 1\n\n\n'
shards() { # shards case log0 log1 ... : one directory per shard artifact, as download-artifact gives with a pattern
  local d="$T/$1" i=0; shift
  for log in "$@"; do mkdir -p "$d/instrumented-$i"; printf %s "$log" > "$d/instrumented-$i/am.log"; i=$((i + 1)); done
}
run() { out=$(bash "$HERE/instrumented-total.sh" "$T/$1" "$2" 2>&1); rc=$?; }
fail() { echo "FAIL: $1 (exit $rc)"; sed 's/^/    /' <<<"$out"; bad=1; }

shards none "$empty" "$empty" "$empty" "$empty" "$empty" "$empty"
run none BadgeLookFlow
if [ $rc -ne 0 ] && grep -q 'no test found for BadgeLookFlow' <<<"$out"; then
  echo "ok: a class filter that ran 0 tests in all 6 shards is red and names the class"
else fail "a class filter that ran 0 tests in all 6 shards must exit non-zero saying 'no test found for BadgeLookFlow'"; fi

shards one "$empty" "$empty" "$two" "$empty" "$empty" "$empty"
run one org.ganimede.launcher.BadgeLookFlow
if [ $rc -eq 0 ] && ! grep -q 'no test found' <<<"$out"; then
  echo "ok: a class whose 2 tests all ran in one shard is green: the 5 empty shards alone are fine"
else fail "a class whose 2 tests ran in one shard, 5 shards at OK (0 tests), must exit 0"; fi

shards red "$empty" "$failed" "$empty" "$empty" "$empty" "$empty"
run red org.ganimede.launcher.BadgeLookFlow
if [ $rc -eq 0 ] && grep -q 'Instrumented: 5 test(s) run' <<<"$out" && ! grep -q 'no test found' <<<"$out"; then
  echo "ok: a failing shard's 'Tests found: 5, Tests run: 5,' counts 5 once: a class that ran and failed is not reported as not found (the shard is red by itself)"
else fail "a shard at 'FAILURES!!! Tests found: 5, Tests run: 5,  Failures: 1' must count 5 tests run (not 10) and exit 0"; fi

exit $bad
