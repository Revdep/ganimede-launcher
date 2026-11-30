# STEP=<regex> awk -f steps.awk sections/NN-name.sh: the section cut to its preamble and the steps whose title matches (run.sh).
# A step's block runs from its `step "…"` line to the next block; a top-level for/while/until/if/case whose body holds steps is
# one block from its first line, and matches when any of its titles does (a loop's iterations run together). The preamble,
# everything before the first block, always runs. Lines left out are printed empty, so errors and $LINENO keep the file's numbers.
# Exit 1 when no title matches: the caller skips the section. Titles are matched as written, before expansion ($mode stays $mode).
{ line[NR] = $0 }
END {
  for (i = 1; i <= NR; i++) {
    if (line[i] ~ /^step /) start[i] = 1
    else if (line[i] ~ /^(for|while|until|if|case)[ \t]/) {
      for (j = i + 1; j <= NR && line[j] !~ /^(done|fi|esac)([ \t;#]|$)/; j++) if (line[j] ~ /^[ \t]+step /) start[i] = 1
    }
  }
  keep = 1; any = 0
  for (i = 1; i <= NR; i++) {
    if (i in start) { # a new block: kept when one of its step titles matches
      keep = 0
      for (j = i; j <= NR && (j == i || !(j in start)); j++) {
        t = line[j]; if (!sub(/^[ \t]*step[ \t]+/, "", t)) continue
        gsub(/^"|"[ \t]*(#.*)?$/, "", t); if (t ~ ENVIRON["STEP"]) keep = 1
      }
      any += keep
    }
    print keep ? line[i] : ""
  }
  exit any ? 0 : 1
}
