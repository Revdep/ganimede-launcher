#!/usr/bin/env bash
# tools/class-filter.sh VALUE (issue 228): the instrumented class filter (workflow input `tests`, `-e class` of
# tools/instrument.sh) reaches `adb shell`, which parses it again on the device. Accepted: empty (no filter), or a class,
# a list A,B, Class#method (letters, digits, _ . , #; no $, which the device shell would expand: no nested test class
# exists); anything else exits 1 naming the value.
# Check: e2e/class-filter-check.sh
re='^[A-Za-z0-9_.,#]+$'
[ -z "$1" ] || [[ $1 =~ $re ]] || { printf 'invalid class filter: %s\n' "$1" >&2; exit 1; }
