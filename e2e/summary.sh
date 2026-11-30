#!/usr/bin/env bash
# The CI result job's summary: the run.log of every shard found under <dir>, whatever the layout download-artifact gives
# (one directory per artifact, or, with a single artifact, its files right in <dir>). Markdown on stdout.
# Exit 1 when no log is there, a shard stopped before its Result line, or a FAIL line is not in any Result (a ko outside the count).
# Usage: e2e/summary.sh <dir>
set -u
dir=${1:?usage: summary.sh <dir>}
mapfile -t logs < <(find "$dir" -name run.log | sort)
[ ${#logs[@]} -gt 0 ] || { echo "No run.log under $dir: the shards' artifacts were not downloaded."; exit 1; }
echo '```'
for log in "${logs[@]}"; do
  echo "== ${log#"$dir"/}"
  grep -hE '^  FAIL|^  SKIP|^  WARN|^  \[.* s\]$|^ABORTED|^Result:' "$log" || echo "no run.log lines"
done
echo
cat "${logs[@]}" | awk -v logs=${#logs[@]} '
  /^Result: [0-9]+ passed, [0-9]+ failed/ { p += $2; f += $4; n++ }
  /^  FAIL: / { lines++ }
  /^  WARN: / { w[$2]++; wn++ }
  END {
    print "Result: " p+0 " passed, " f+0 " failed. " n+0 " of " logs " shard(s) reached their Result line"
    printf "Retries (WARN): %d", wn; for (h in w) printf "  %s %d", h, w[h]; print ""
    bad = 0
    if (n < logs) { print "A shard stopped before its Result line."; bad = 1 }
    if (lines > f) { print lines - f " FAIL line(s) are in no Result: a ko outside the count."; bad = 1 }
    exit bad
  }'
rc=$?
echo '```'
exit $rc
