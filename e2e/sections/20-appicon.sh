# Issues 043/050: the Ganimede button image is chosen from Settings → Pulsante Ganimede; there is no app icon choice.
# The button icon's flows are the instrumented test FabIconFlow (src/androidTest); the upgrade from main stays here (S1).
# The only launcher entry is .IconDefault (an upgrade from main's build must keep it so); MainActivity is HOME only.

button_page() {
  A shell input keyevent KEYCODE_HOME; wait_until 5 focus || return 1
  home_menu || return 1; tap "Impostazioni Ganimede" || return 1 # not pg_settings: Settings may come back on the button page
  stap "Pulsante Ganimede" || return 1
  wait_until 5 has "Mostra il pulsante Ganimede"
}

choose_icon() { # chooser label, choice: tap the tile by its group-qualified name, scrolling it into view if needed
  button_page || return 1
  local i b x1 y1 x2 y2
  for i in 0 1 2 3; do
    b=$(bounds "desc:$1: $2")
    if [ -n "$b" ]; then read -r x1 y1 x2 y2 <<<"$b"; A shell input tap $(((x1 + x2) / 2)) $(((y1 + y2) / 2)); return 0; fi
    _scroll
  done
  ko "“$1” does not offer “$2”"; return 1
}

launcher_component() {
  A shell cmd package resolve-activity --brief -a android.intent.action.MAIN \
    -c android.intent.category.LAUNCHER "$PK" 2>/dev/null | tr -d '\r' | tail -n 1
}
launcher_is() {
  local c; c=$(launcher_component)
  [ "$c" = "$PK/.$1" ] || [ "$c" = "$PK/$PK.$1" ]
}
launcher_entries() {
  A shell cmd package query-activities --brief -a android.intent.action.MAIN \
    -c android.intent.category.LAUNCHER "$PK" 2>/dev/null | tr -d '\r' | sed 's/^ *//' \
    | grep -Ec "^$PK/(\.|$PK\.)Icon(Default|Gray|Colour)$"
}
one_launcher_entry() { [ "$(launcher_entries)" -eq 1 ]; }
home_component() {
  A shell cmd package resolve-activity --brief -a android.intent.action.MAIN \
    -c android.intent.category.HOME 2>/dev/null | tr -d '\r' | tail -n 1
}
home_is_ganimede() {
  local c; c=$(home_component)
  [ "$c" = "$PK/.MainActivity" ] || [ "$c" = "$PK/$PK.MainActivity" ]
}

fab_icon() {
  A exec-out run-as $PK cat shared_prefs/ganimede.xml | tr -d '\r' | grep ' name="fab_icon"' \
    | sed -E 's/.*value="([^"]*)".*/\1/; s/.*">([^<]*)<.*/\1/'
}

component_state() { # exact PackageManager override: default, enabled or disabled
  local alias=$1
  A shell dumpsys package "$PK" | tr -d '\r' | awk -v full="$PK.$alias" -v short=".$alias" -v bare="$alias" '
    $1 == "User" && $2 == "0:" { user = 1; group = ""; next }
    user && $1 == "User" && $2 != "0:" { user = 0 }
    !user { next }
    $1 == "enabledComponents:" { group = "enabled"; next }
    $1 == "disabledComponents:" { group = "disabled"; next }
    group != "" && ($1 == full || $1 == short || $1 == bare) { print group; found = 1; exit }
    group != "" && /:$/ { group = "" }
    END { if (!found) print "default" }
  '
}

effective_state() { # alias, saved state: "default" means the manifest's own value (shell may not reset it to default)
  case "$2" in default) [ "$1" = IconDefault ] && echo enabled || echo disabled ;; *) echo "$2" ;; esac
}
restore_component() {
  local command
  case "$(effective_state "$1" "$2")" in
    enabled) command=enable ;;
    disabled) command=disable ;;
    *) ko "unknown saved state '$2' for $1"; return 1 ;;
  esac
  A shell pm "$command" --user 0 "$PK/.$1" >/dev/null
}

# This section deliberately mutates aliases and prefs, so preserve their exact incoming states before seed resets them.
PREFS_BEFORE="$OUT/appicon-prefs-before.xml"
PREFS_AFTER="$OUT/appicon-prefs-after.xml"
if A exec-out run-as "$PK" cat shared_prefs/ganimede.xml > "$PREFS_BEFORE" 2>/dev/null; then
  PREFS_EXISTED=1
else
  PREFS_EXISTED=0; rm -f "$PREFS_BEFORE"
fi
ICON_DEFAULT_BEFORE=$(component_state IconDefault)
seed
A shell run-as "$PK" rm -f files/fab-icon.png

# No public build ever offered the app icon chooser (the public history starts after issue 050 removed it), so the
# upgrade users can make is from main's build: e2e/build-legacy.sh makes it (the CI build job does), missing is a fail.
# What an update must keep: the prefs the user chose in main's build, the files in its private dir, the HOME role, the one
# launcher entry. Each is set in main's build, then read after the install, before anything of this build starts. The old
# column's layout (list_apps_y) is kept by the install and dropped by this build's first start (issue 184, spec 0).
step "Upgrade from main's build: chosen prefs, private files, HOME role and the launcher entry survive the install"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
# the APK is main as of the merge-base: an older one tests an update from a main that no longer exists (the shards have no history: no check there)
legacy_stale() {
  local want; want=$(git -C "$HERE/.." merge-base origin/main HEAD 2>/dev/null) && want=$(git -C "$HERE/.." rev-parse "$want") || return 1
  [ "$(cat "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" != "$want" ]
}
main_gray() { [ "$(fab_icon)" = gray ]; }
main_marked() { [ "$(pref line_positions_migrated)" = true ]; }
kept_prefs() { [ "$(fab_icon)" = gray ] && [ "$(pref font)" = sans-serif-condensed ]; }
layout_dropped() { pref_lacks list_apps_y . && kept_prefs; } # the file read whole, the old place gone, the chosen prefs there
if [ ! -f "$LEGACY_APK" ]; then
  ko "no $LEGACY_APK: run e2e/build-legacy.sh"
elif legacy_stale; then
  ko "$LEGACY_APK is not main at the merge-base with origin/main: run e2e/build-legacy.sh"
elif ! A install -r -d "$LEGACY_APK" >/dev/null; then
  ko "setup: main's build did not install"
else
  up=0
  # Main's build, restarted by Android as the HOME holder, writes its own migration marks once (apply) on the file it read:
  # until that write is on disk a seed can be overwritten by it (CI 47174644869: font and list_apps_y both lost). After it,
  # main's start finds its marks and writes nothing, so the seed stays.
  start_home; wait_until 15 main_marked || echo "  WARN: main's build wrote no migration mark"
  setp string font sans-serif-condensed int list_apps_y -8 # in main's build: it restarts the home, which takes the HOME role
  # files/ exists only once the app wrote a file there (ButtonIcon's custom image): make it, as the app would
  A shell "run-as $PK sh -c 'mkdir -p files && echo kept > files/upgrade-marker'"
  missing=""
  { choose_icon "Icona del pulsante" "Grigia" && wait_until 5 main_gray; } || missing="$missing gray button (fab_icon '$(fab_icon)');"
  [ "$(pref font)" = sans-serif-condensed ] || missing="$missing font sans-serif-condensed (it is '$(pref font)');"
  [ "$(pref list_apps_y)" = -8 ] || missing="$missing list_apps_y -8 (it is '$(pref list_apps_y)');"
  [ "$(A shell run-as "$PK" cat files/upgrade-marker | tr -d '\r')" = kept ] || missing="$missing the private file files/upgrade-marker;"
  A shell cmd role get-role-holders android.app.role.HOME | grep -q "$PK" || missing="$missing the HOME role;"
  if [ -z "$missing" ]; then
    # The user is not on Ganimede's home during an upgrade: no HOME press, no start. The package itself must put the entry right.
    A install -r -d "$APK" >/dev/null && up=1 || ko "this build did not install over main's"
    kept_prefs && [ "$(pref list_apps_y)" = -8 ] \
      && ok "the prefs chosen in main's build are intact after the upgrade (fab_icon gray, font condensed, list_apps_y -8)" \
      || ko "after the upgrade fab_icon is '$(fab_icon)', font '$(pref font)' and list_apps_y '$(pref list_apps_y)', expected gray, sans-serif-condensed and -8"
    [ "$(A shell run-as "$PK" cat files/upgrade-marker | tr -d '\r')" = kept ] \
      && ok "a file in the app's private dir survives the upgrade" \
      || ko "files/upgrade-marker did not survive the upgrade"
    A shell cmd role get-role-holders android.app.role.HOME | grep -q "$PK" \
      && ok "Ganimede still holds the HOME role right after the upgrade" \
      || ko "the HOME role holder is '$(A shell cmd role get-role-holders android.app.role.HOME | tr -d '\r')' after the upgrade"
    wait_until 10 launcher_is IconDefault \
      && ok "LAUNCHER resolves to .IconDefault right after the upgrade" \
      || ko "LAUNCHER resolves to '$(launcher_component)' right after the upgrade, expected .IconDefault"
    one_launcher_entry \
      && ok "exactly one Ganimede LAUNCHER entry exists right after the upgrade" \
      || ko "$(launcher_entries) Ganimede LAUNCHER entries exist right after the upgrade, expected one"
    home_is_ganimede \
      && ok "HOME still resolves to Ganimede MainActivity" \
      || ko "HOME resolves to '$(home_component)', expected Ganimede MainActivity"
    start_home && wait_until 5 layout_dropped \
      && ok "this build starts on main's prefs, keeps the chosen ones and drops the old layout" \
      || ko "after the first start of this build fab_icon is '$(fab_icon)', font '$(pref font)' and list_apps_y '$(pref list_apps_y)', expected gray, sans-serif-condensed and none"
  else
    ko "setup: main's build did not keep what the test chose in it, missing:$missing"
  fi
  A shell run-as "$PK" rm -f files/upgrade-marker
  # Whatever happened above, the rest of the section tests this build, not main's.
  [ "$up" = 1 ] || A install -r -d "$APK" >/dev/null || { ko "this build did not install again after the upgrade step: the rest of the section would test main's build"; return 1; }
fi

# Restore exact incoming prefs and component overrides, and remove every imported private image.
# The alias first: changing a component's state kills the app and Android starts the home again, which may write its prefs.
restore_component IconDefault "$ICON_DEFAULT_BEFORE"
A shell am force-stop "$PK"
if [ "$PREFS_EXISTED" -eq 1 ]; then
  put_prefs "$PREFS_BEFORE"
else
  A shell run-as "$PK" rm -f shared_prefs/ganimede.xml
fi
A shell run-as "$PK" rm -f files/fab-icon.png

same_alias() { [ "$(effective_state "$1" "$(component_state "$1")")" = "$(effective_state "$1" "$2")" ]; }
same_alias IconDefault "$ICON_DEFAULT_BEFORE" \
  && ok "cleanup restores the default launcher alias state" \
  || ko "cleanup did not restore the default launcher alias to $ICON_DEFAULT_BEFORE"
if [ "$PREFS_EXISTED" -eq 1 ]; then
  A exec-out run-as "$PK" cat shared_prefs/ganimede.xml > "$PREFS_AFTER"
  cmp -s "$PREFS_BEFORE" "$PREFS_AFTER" \
    && ok "cleanup restores the exact incoming preferences" \
    || { ko "cleanup changed the incoming preferences"; diff "$PREFS_BEFORE" "$PREFS_AFTER" | head -20; }
else
  A shell run-as "$PK" test ! -e shared_prefs/ganimede.xml \
    && ok "cleanup restores the initially absent preferences file" \
    || ko "cleanup left a preferences file that did not initially exist"
fi
A shell run-as "$PK" test ! -e files/fab-icon.png \
  && ok "cleanup deletes the private imported image" \
  || ko "cleanup left files/fab-icon.png behind"

rm -f "$PREFS_BEFORE" "$PREFS_AFTER"
