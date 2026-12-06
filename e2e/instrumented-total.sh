#!/usr/bin/env bash
# The CI result job's count of instrumented tests: the am.log of every instrumented shard under <dir>, whatever the layout
# download-artifact gives (see summary.sh), summed by their "OK (N tests)" and "FAILURES!!! Tests run: N," lines.
# A class filter that ran no test in any shard (a misspelt name, run 47640229746) exits 1: each shard alone is green at 0.
# The same "OK (N tests)" format is matched by tools/instrument.sh (its shard verdict): change both together.
# Usage: e2e/instrumented-total.sh <dir> [class]   (check: e2e/instrumented-total-check.sh)
set -u
dir=${1:?usage: instrumented-total.sh <dir> [class]}; class=${2:-}
n=$(find "$dir" -name am.log -exec cat {} + | grep -oE 'OK \([0-9]+ tests?\)|Tests run: [0-9]+,' | grep -oE '[0-9]+' | awk '{ s += $1 } END { print s + 0 }')
echo "Instrumented: $n test(s) run"
[ -z "$class" ] || [ "$n" -gt 0 ] || { echo "no test found for $class"; exit 1; }
