# Issue 268, rule 26: photos only, no checks of the layout (NotificationPopupFlow checks the panel, the pop-up and the settings).
# ONLY=shots268: gh workflow run e2e.yml --ref <branch> --field only=shots268 --field legacy=<local main's commit>
# The user's configuration of the first test (rule 25: SEED194, no personal data), by day as the other photos of the Home. The
# fixture's chat of two (shape u: Anna's texts and one of the user's own) and its group of 40 texts (shape l: Alfa, Beta, Gamma),
# one shell notification beside them. Before = local main's build (e2e/legacy), after = this build installed over it: the panel
# of all notifications (the Home menu's Notifiche), the long press on the group and on the chat of two (the message opened on
# its own); after only, Settings › Notifiche scrolled to «Tendina delle notifiche».
listed268() { local d; d=$(A shell dumpsys notification); grep -q "|$FIX|1|" <<<"$d" && grep -q "|$FIX|2|" <<<"$d" && grep -q "|corriere268|" <<<"$d"; }
card268() { # card268 word: centre of the card whose title holds the word, in the open panel, read fresh: "x y"
  local b; b=$(dump | grep -o "text=\"[^\"]*$1[^\"]*\" resource-id=\"$PK:id/notification_card_title\"[^>]*bounds=\"[^\"]*\"" | head -1 \
    | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | tr -d '[' | tr ']' ' ' | tr ',' ' ')
  [ -n "$b" ] || return 1; set -- $b; echo $((($1 + $3) / 2)) $((($2 + $4) / 2))
}
open268() { # open268 before|after: the panel of all notifications open with the two chats' cards, at rest (already open: left as it is)
  rcx notification_panel >/dev/null && card268 Anna >/dev/null && return 0
  home_menu Notifiche && tapid menu_notifications "268-$1" && wait_until 10 eval 'rcx notification_panel >/dev/null' \
    || { ko "268-$1: the Home menu's Notifiche opened no panel"; return 1; }
  wait_until 10 eval 'card268 Anna >/dev/null && card268 Gruppo >/dev/null' || ko "268-$1: the panel lacks the chat of two or the group"
  wait_until 10 settled
}
popup268() { # popup268 before|after word name: the long press on that card, the message opened on its own photographed, closed
  local p
  open268 "$1" || return 1
  p=$(card268 "$2") || { ko "268-$1: no card titled $2 to press"; return 1; }
  hold $p; rm -f "$SCR"
  wait_until 10 eval 'rcx notification_detail >/dev/null' || ko "268-$1: the long press on $2 opened no message"
  wait_until 10 settled; shot "268-$1-$3"
  A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx notification_detail >/dev/null'
}
photos268() { # photos268 before|after
  seed "${SEED194[@]}"; notif_on
  A shell am broadcast -n $FIX/.Post --ez cancelAll true >/dev/null
  A shell am broadcast -n $FIX/.Post --ei id 2 --es shape l --ez quiet true >/dev/null
  A shell am broadcast -n $FIX/.Post --ei id 1 --es shape u --ez quiet true >/dev/null # posted last: the newest
  A shell cmd notification post -t Corriere corriere268 "'Pacco consegnato'" >/dev/null
  wait_until 20 listed268 || ko "268-$1: the fixture's two chats and the shell's notification are not all listed"
  open268 "$1" && shot "268-$1-sheet"
  popup268 "$1" Gruppo popup-group
  popup268 "$1" Anna popup-chat
  A shell input keyevent KEYCODE_HOME; rm -f "$SCR"; wait_until 10 settled
}

step "Issue 268 photos: the notification panel and the message opened on its own, before (local main) and after, by day; its settings after"
was268=$(A shell cmd uimode night | tr -d '\r' | awk '{print $NF}'); defer "A shell cmd uimode night ${was268:-auto}"
A shell cmd uimode night no; rm -f "$SCR"
icons_fixture; A shell pm grant $FIX android.permission.POST_NOTIFICATIONS # Android 13+: no permission, no notification
defer "A shell am broadcast -n $FIX/.Post --ez cancelAll true"; defer "A shell cmd notification cancel corriere268"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: local main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || { ko "local main's build did not install"; return 1; }
  photos268 before
else
  ko "no $LEGACY_APK for the before photos"
fi
A install -r -d "$APK" >/dev/null || { ko "this build did not install over local main's"; return 1; }
photos268 after
# Settings › Notifiche, scrolled until the new card's last row (its text size) is on screen
pg_settings
tapid settings_notifications
wait_until 10 eval 'rcx settings_badge_look >/dev/null' && wait_until 10 settled || ko "268-after: the Notifiche page did not open"
for n in 1 2 3 4; do rcx settings_notification_text >/dev/null && break; _scroll; wait_until 10 settled; done
rcx settings_notification_text >/dev/null || ko "268-after: «Tendina delle notifiche» not reached on the Notifiche page"
shot 268-after-settings
for f in 268-before-sheet 268-before-popup-group 268-before-popup-chat 268-after-sheet 268-after-popup-group 268-after-popup-chat \
  268-after-settings; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
