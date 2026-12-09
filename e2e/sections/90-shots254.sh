# Issue 254, rule 26: photos only, no checks of the layout (NotificationPopupFlow checks the folder's pop-up and Clear all).
# ONLY=shots254: gh workflow run e2e.yml --ref <branch> --field only=shots254 --field legacy=<local main's commit>
# The user's configuration of the first test (rule 25: SEED194, no personal data) with a folder in the favourites holding the fixture
# app and Clock, as NotificationPopupFlow.folder(); the fixture's chat and a Clock timer inside it, one shell notification outside.
# Before = local main's build (e2e/legacy), after = this build installed over it. By day: the Home before the slide; after the slide
# right on the folder's icon (before: nothing happens; after: the pop-up with the folder's apps only, one header per app); after
# «Cancella tutte» in that pop-up, the system's shade open, the shell's notification still there (before: no pop-up to clear
# from, the shade as it is).
FAV254="com.google.android.calendar/com.android.calendar.AllInOneActivity&#10;f:avv&#10;com.google.android.contacts/com.android.contacts.activities.PeopleActivity"
SEED254=("${SEED194[@]}" string fav "$FAV254"
  string folder:avv "{\"name\":\"Avvisi\",\"where\":\"fav\",\"apps\":[\"$FIX/$FIX.Open\",\"com.google.android.deskclock/com.android.deskclock.DeskClock\"]}")
shade254() { A shell dumpsys window | grep -q "mCurrentFocus.*NotificationShade" && A shell dumpsys notification | grep -q "|fuori254|"; }
photos254() { # photos254 before|after
  local b x y
  seed "${SEED254[@]}"; notif_on
  A shell am broadcast -n $FIX/.Post --ez quiet true >/dev/null # the fixture's chat (seed's noclock took any earlier timer)
  timer || ko "254-$1: Clock's timer notification is not listed"
  A shell cmd notification post -t Fuori fuori254 shell >/dev/null
  wait_until 20 eval 'rcx entry_badge >/dev/null' && wait_until 10 settled || ko "254-$1: no badge on the Home"
  shot "254-$1-home"
  b=$(bounds id:folder_row); [ -n "$b" ] || { ko "254-$1: no folder_row on the Home"; return 1; }
  set -- "$1" $b; x=$(($2 + ($5 - $3) / 2)); y=$((($3 + $5) / 2)) # the icon: a square at the row's start
  A shell input swipe "$x" "$y" $((x + $(dp 80))) "$y" 150; rm -f "$SCR" # 80 dp, past the 56 dp that opens it (as the instrumented test)
  if [ "$1" = after ]; then wait_until 10 eval 'rcx notification_panel >/dev/null' || ko "254-after: the slide did not open the folder's pop-up"; fi
  wait_until 10 settled; shot "254-$1-swipe"
  if [ "$1" = after ]; then
    tapid notification_clear_all "254-after" && wait_until 10 eval '! rcx notification_panel >/dev/null' \
      || ko "254-after: Clear all did not close the folder's pop-up"
  fi
  # Read from dumpsys, not the screen: before, Clock's timer ticks in the shade and uiautomator never gets an idle screen.
  A shell cmd statusbar expand-notifications; rm -f "$SCR"; wait_until 10 shade254 \
    || ko "254-$1: the shade is not open with the shell's notification in it"
  shot "254-$1-shade"
  A shell cmd statusbar collapse; rm -f "$SCR"; wait_until 10 settled
}

step "Issue 254 photos: a slide on a favourite folder and Clear all in its pop-up, before (local main) and after, by day"
was254=$(A shell cmd uimode night | tr -d '\r' | awk '{print $NF}'); defer "A shell cmd uimode night ${was254:-auto}"
A shell cmd uimode night no; rm -f "$SCR"
icons_fixture; A shell pm grant $FIX android.permission.POST_NOTIFICATIONS # Android 13+: no permission, no notification
defer "A shell am broadcast -n $FIX/.Post --ez cancelAll true"; defer noclock
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: local main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || { ko "local main's build did not install"; return 1; }
  photos254 before
else
  ko "no $LEGACY_APK for the before photos"
fi
A install -r -d "$APK" >/dev/null || { ko "this build did not install over local main's"; return 1; }
photos254 after
for f in 254-before-home 254-before-swipe 254-before-shade 254-after-home 254-after-swipe 254-after-shade; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
