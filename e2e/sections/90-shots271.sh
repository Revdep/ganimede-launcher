# Issue 271, rule 26: photos only, no checks of the layout (NotificationPopupFlow checks the pop-up's 70% and its opening).
# ONLY=shots271: gh workflow run e2e.yml --ref <branch> --field only=shots271 --field legacy=<local main's commit>
# The user's configuration (rule 25: SEED194, no personal data) as on the user's phone: system dark, the panel's background
# «Nero AMOLED» (notif_bg). The fixture's mail (shape mail: BigTextStyle, subject repeated on bigText's first line, a body
# longer than the pop-up) and a one-line shell notification. Before = local main's build (e2e/legacy), after = this build
# installed over it: the long press on the mail (opened), the mail scrolled to its end, the long press on the one-line one.
listed271() { local d; d=$(A shell dumpsys notification); grep -q "|$FIX|1|" <<<"$d" && grep -q "|corriere271|" <<<"$d"; }
card271() { # card271 word: centre of the card whose title holds the word, in the open panel, read fresh: "x y"
  local b; b=$(dump | grep -o "text=\"[^\"]*$1[^\"]*\" resource-id=\"$PK:id/notification_card_title\"[^>]*bounds=\"[^\"]*\"" | head -1 \
    | grep -o '\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]' | tr -d '[' | tr ']' ' ' | tr ',' ' ')
  [ -n "$b" ] || return 1; set -- $b; echo $((($1 + $3) / 2)) $((($2 + $4) / 2))
}
open271() { # open271 before|after: the panel of all notifications open with the mail's and the shell's cards, at rest
  rcx notification_panel >/dev/null && card271 Marta >/dev/null && return 0
  home_menu Notifiche && tapid menu_notifications "271-$1" && wait_until 10 eval 'rcx notification_panel >/dev/null' \
    || { ko "271-$1: the Home menu's Notifiche opened no panel"; return 1; }
  wait_until 10 eval 'card271 Marta >/dev/null && card271 Corriere >/dev/null' || ko "271-$1: the panel lacks the mail or the one-line notification"
  wait_until 10 settled
}
px271() { # px271 l t r b: hash of that screen region's pixels (a dump shows a scrolled text's clipped box, not where it is)
  A exec-out screencap -p | magick png:- -crop "$(($3 - $1))x$(($4 - $2))+$1+$2" +repage -depth 8 rgb:- 2>/dev/null | md5sum | cut -d' ' -f1
}
still271() { [ "$(px271 "$@")" = "$(px271 "$@")" ]; } # the region at rest: the fling, the scrollbar's fade and the stretch are over
toend271() { # the opened message's list swiped up until a swipe moves nothing (at most 8)
  local b n was; b=$(bounds id:notification_messages) || { ko "271: no message list to scroll"; return 1; }
  set -- $b
  wait_until 10 still271 "$@"
  for n in 1 2 3 4 5 6 7 8; do
    was=$(px271 "$@")
    A shell input swipe $((($1 + $3) / 2)) $(($4 - $(dp 24))) $((($1 + $3) / 2)) $(($2 + $(dp 24))) 300
    wait_until 10 still271 "$@"; [ "$(px271 "$@")" = "$was" ] && break
  done
  rm -f "$SCR"
}
popup271() { # popup271 before|after word name [end]: the long press on that card, photographed (and scrolled to its end), closed
  local p
  open271 "$1" || return 1
  p=$(card271 "$2") || { ko "271-$1: no card titled $2 to press"; return 1; }
  hold $p; rm -f "$SCR"
  wait_until 10 eval 'rcx notification_detail >/dev/null' || ko "271-$1: the long press on $2 opened no message"
  wait_until 10 settled; shot "271-$1-$3"
  [ -z "${4:-}" ] || { toend271 && shot "271-$1-$3-end"; }
  A shell input keyevent KEYCODE_BACK; wait_until 10 eval '! rcx notification_detail >/dev/null'
}
photos271() { # photos271 before|after
  seed "${SEED194[@]}" int notif_bg -16777216; notif_on # «Nero AMOLED»: 0xFF000000
  A shell am broadcast -n $FIX/.Post --ez cancelAll true >/dev/null
  A shell cmd notification post -t Corriere corriere271 "'Pacco consegnato'" >/dev/null
  A shell am broadcast -n $FIX/.Post --ei id 1 --es shape mail --ez quiet true >/dev/null # posted last: the newest
  wait_until 20 listed271 || ko "271-$1: the fixture's mail and the shell's notification are not both listed"
  popup271 "$1" Marta popup-mail end
  popup271 "$1" Corriere popup-line
  A shell input keyevent KEYCODE_HOME; rm -f "$SCR"; wait_until 10 settled
}

step "Issue 271 photos: a mail and a one-line notification opened on their own, before (local main) and after, dark, AMOLED black"
was271=$(A shell cmd uimode night | tr -d '\r' | awk '{print $NF}'); defer "A shell cmd uimode night ${was271:-auto}"
A shell cmd uimode night yes; rm -f "$SCR"
icons_fixture; A shell pm grant $FIX android.permission.POST_NOTIFICATIONS # Android 13+: no permission, no notification
defer "A shell am broadcast -n $FIX/.Post --ez cancelAll true"; defer "A shell cmd notification cancel corriere271"
LEGACY_APK="$HERE/legacy/ganimede-main.apk"
if [ -f "$LEGACY_APK" ]; then
  A install -r -d "$LEGACY_APK" >/dev/null && ok "before: local main's build at $(head -c 8 "$HERE/legacy/ganimede-main.commit" 2>/dev/null)" \
    || { ko "local main's build did not install"; return 1; }
  photos271 before
else
  ko "no $LEGACY_APK for the before photos"
fi
A install -r -d "$APK" >/dev/null || { ko "this build did not install over local main's"; return 1; }
photos271 after
A shell cmd uimode night "${was271:-auto}"
for f in 271-before-popup-mail 271-before-popup-mail-end 271-before-popup-line 271-after-popup-mail 271-after-popup-mail-end \
  271-after-popup-line; do
  [ -s "$OUT/$f.png" ] && ok "photo $f.png taken" || ko "no photo $f.png"
done
