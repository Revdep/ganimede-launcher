#!/usr/bin/env bash
# Guard over the e2e sections (run.sh calls it before touching a device; CI runs it with the syntax check). Each helper below
# exists because the plain command lost a race, and each of those races made a run red for no reason:
#   typ        not `input text`: keys sent before the keyboard is up, or reordered by Gboard, type "cla" for "cal" / "por pro"
#   put_prefs  not `exec-in`: exec-in returns once stdin is sent, so a rename after it ran late or never
#   edit_prefs not `sed -i`: it escapes & and keeps the way the app stores a set
#   wait_until not `sleep N; hasnt ...`: a negative check after a fixed sleep passes when the screen is merely late
#   hasnt/nod  not `has X && ko || ok`: an empty dump has no X, so the negative passes on a screen never read
#   guard-lib.sh  runs edit_prefs, typ and differ under `set -u` on fake data: an unbound variable is caught before the suite
# A line that really needs the plain command says so with "guard-ok: why" on the same line.
HERE="$(cd "$(dirname "$0")" && pwd)"
bad=0
check() { # check regex message [more files]: over the sections and those files
  local hits; hits=$(grep -nE -- "$1" "$HERE"/sections/*.sh "${@:3}" | grep -v 'guard-ok:' | sed "s|$HERE/||")
  [ -z "$hits" ] || { echo "$hits" | sed "s|\$|  <- $2|"; bad=1; }
}
check 'input text' 'use typ (lib.sh)'
check 'typ "[^"]*%s' 'typ takes plain text and writes the spaces itself'
check 'exec-in' 'use put_prefs (lib.sh)'
check 'sed +(-[a-zA-Z]*i|--in-place)' 'use edit_prefs (lib.sh), or comment guard-ok'
check 'sleep[^;&|]*[;&] *(hasnt|noshows|! *has)' 'wait for a positive signal, then check the negative (wait_until)'
check "pref[^|]*\\| *grep +-q[^;]*&& *ko|bpref [a-z_]+ *&& *ko|shared_prefs.*grep.*&& *ko" 'use pref_lacks/set_lacks (lib.sh): an empty prefs file passes a negative check'
check '(has|hasd|shows|exact) +"[^"]*"[^;]*&& *ko' 'use hasnt/nod: a negative check on a dump that failed to load passes'
# Equivalent forms of the same trap. rule regex message bad good: the regex must catch `bad` and let `good` through, so a rule
# that stops matching (a typo, a changed helper) fails here and not silently.
rule() { # rule regex message bad good [more files]
  grep -qE -- "$1" <<<"$3" || { echo "e2e guard: the rule '$2' misses its own bad example: $3" >&2; bad=1; }
  ! grep -qE -- "$1" <<<"$4" || { echo "e2e guard: the rule '$2' flags its own good example: $4" >&2; bad=1; }
  check "$1" "$2" "${@:5}"
}
rule '(^|[^a-z_])! *(has|hasd|exact|shows|screen)([^a-z_]|$)' 'a bare negation passes on a dump that failed to load: use hasnt/nod (lib.sh)' \
  'valid && ! exact "Colore" && ok' 'hasnt "Colore" && ok'
rule '&& *\{ *ko' 'braces around ko do not make a negative check safe: use hasnt/nod' \
  'has "Zz" && { ko "x"; return; }' 'has "Zz" || { ko "x"; return; }'
rule '(\[ -z "\$\(b?pref [^)]*\)" \]|\[ "\$\((b?pref|grep -c)[^)]*\)" = 0 \]) *&& *\{? *ko|! *b?pref ' 'an empty or zero read of the prefs passes a negative check: use pref_lacks/set_lacks (lib.sh)' \
  '[ "$(pref folder:x)" = 0 ] && ko "x"' '[ "$(pref folder_bg)" = 0 ] && [ "$(pref a)" = 2 ] && ok'
rule '<<< *"\$\(rcx ' 'reading rcx through <<< hides its miss (a missing id): read succeeds, then "found", a tap or a swipe with no coordinates (issue 231). Tap with tapid (lib.sh); test a position with p=$(rcx id) first' \
  'read -r x y <<<"$(rcx "$1")" && { A shell input tap "$x" "$y"; return 0; }' 'p=$(rcx "$1") && { A shell input tap $p; return 0; }' "$HERE/lib.sh"
check '=\$\((bounds|cx|lx|find_desc|reach) [^;]*; *set -- \$[a-z_]+;.*\$[1-9]' 'no bounds is an empty list: under set -u the $1 after it stops the section (run 46150412800); test the value first'
check "wait_until +[0-9]+ +([^e ]|e[^v ])[^;&|']*\"\\$\\(" 'wrap the check in a function so each try re-reads it'
bash "$HERE/guard-lib.sh" >/dev/null || bad=1 # lib.sh's helpers under set -u, on made-up data; their own ok/ko/WARN lines would be false FAILs in run.log, its failures go to stderr
[ $bad = 0 ] || { echo "e2e guard: see e2e/guard.sh" >&2; exit 1; }
