# Folders, second half: the pop-up's order (screen reader; the drag is src/androidTest FolderReorderFlow), Choose apps.
# An entry's menu in the pop-up and another app's update are src/androidTest FolderPopupFlow. Starts from its own seeds.
order() { pref "folder:ord" | grep -o '\(calendar\|deskclock\|contacts\)[\\/]' | tr -d '\\/' | paste -sd, -; } # the stored order, short names
card_text() { screen | awk -v RS='class="android.widget.ScrollView"' 'END { printf "%s", $0 }'; } # what follows the card's ScrollView
shown() { # the pop-up's icons in view-tree order (the dump's, TalkBack's), same short names
  card_text | grep -o 'text="\(Calendar\|Clock\|Contacts\)"' \
    | cut -d'"' -f2 | sed 's/Clock/deskclock/' | tr 'A-Z' 'a-z' | paste -sd, -
}
step "Folders: a screen reader's Sposta su/giù reorders the icons in the pop-up (FolderDrag actions)"
fixture_install && ok "fixture installed" || ko "fixture not built or installed (./gradlew -Pe2e :fixture:assembleDebug)"
defer "A uninstall $FIX >/dev/null 2>&1"
a11y_on
seed string folder:ord '{"name":"Ordine","where":"fav","apps":["com.google.android.calendar/com.android.calendar.AllInOneActivity","com.google.android.deskclock/com.android.deskclock.DeskClock","com.google.android.contacts/com.android.contacts.activities.PeopleActivity"]}' string fav 'f:ord'
tap Ordine; expect "Contacts"; wait_until 5 settled
a11y list . Calendar
{ A logcat -d -s $A11Y_TAG:I | grep -q 'action label=Sposta giù' && ! A logcat -d -s $A11Y_TAG:I | grep -q 'action label=Sposta su'; } \
  && ok "the first icon offers Sposta giù and not Sposta su" || ko "first icon actions: $(A logcat -d -s $A11Y_TAG:I | tr '\n' ' ')"
a11y label "Sposta giù" Calendar
sr_moved() { [ "$(order)" = "deskclock,calendar,contacts" ]; }
a11y_performed && wait_until 5 sr_moved && ok "Sposta giù saves Calendar one place later" || ko "order after Sposta giù: $(order)"
wait_until 5 settled
[ "$(shown)" = "$(order)" ] && ok "the pop-up shows the new order" || ko "views in the order $(shown), saved $(order)"
wait_until 5 a11y_said "Posizione 2 di 3" && ok "the move is announced" || ko "no «Posizione 2 di 3» announcement"
a11y label "Sposta su" Calendar
sr_back() { [ "$(order)" = "calendar,deskclock,contacts" ]; }
a11y_performed && wait_until 5 sr_back && ok "Sposta su puts Calendar back" || ko "order after Sposta su: $(order)"
wait_until 5 settled
[ "$(shown)" = "$(order)" ] && ok "the pop-up shows the order back" || ko "views in the order $(shown), saved $(order)"
a11y_off; A shell input keyevent KEYCODE_BACK

# An icon's menu in the pop-up (Rimuovi dalla cartella for a shortcut and an app, a new icon, a new name, all shown by the
# open pop-up) is src/androidTest FolderPopupFlow.

# Another app's update with a pop-up open, and one of its apps removed mid-drag, are src/androidTest FolderPopupFlow.

step "Folders: Choose apps lists the folder's pinned shortcuts; unchecking one takes it out, the order stays (082)"
seed string folder:sc '{"name":"Scorciatoie","where":"fav","apps":["com.google.android.deskclock/com.android.deskclock.DeskClock","s:org.ganimede.e2e|zz1|Zz Posta","com.google.android.calendar/com.android.calendar.AllInOneActivity"]}' string fav 'f:sc'
tap Scorciatoie; expect "Zz Posta"
tap "✎ Modifica pop-up"; tap "Scegli app"; wait_until 5 has "Zz Posta"
tap "Zz Posta"; tap "Salva"
wait_until 5 has "Calendar" # the pop-up opens again with the result
hasnt "Zz Posta" && ok "the unchecked shortcut is gone from the pop-up" || ko "the shortcut is still in the pop-up"
pref_lacks folder:sc 'zz1' && ok "the shortcut is no longer stored" || ko "the shortcut is still stored, or prefs unreadable: $(pref folder:sc)"
# the kept order is FolderOrderTest.ChoosingAppsKeepsTheOrderAndCanDropAShortcut
A shell input keyevent KEYCODE_BACK; wait_until 5 hasnt "Calendar"


step "Folders: New folder made from an open pop-up replaces it, never stacks over it (c3 P2-1)"
seed string folder:ord '{"name":"Ordine","where":"fav","apps":["com.google.android.calendar/com.android.calendar.AllInOneActivity","com.google.android.deskclock/com.android.deskclock.DeskClock"]}' string fav 'f:ord'
tap Ordine; expect "Clock"; wait_until 5 settled
scrolls() { screen | grep -c 'class="android.widget.ScrollView"'; }
one=$(scrolls)
read -r ax ay <<<"$(cx Calendar)"; hold "$ax" "$ay"
wait_until 5 has "Aggiungi a una cartella pop-up" && tap "Aggiungi a una cartella pop-up…"
wait_until 5 has "Nuova cartella" && tap "Nuova cartella"
wait_until 5 has "Nome cartella" && typ Altra && tap "Crea"
wait_until 5 has "Più tardi" && tap "Più tardi"
wait_until 5 settled
[ "$(scrolls)" = "$one" ] && ok "one pop-up card on screen after the new folder opened (as before: $one ScrollView)" || ko "ScrollViews: $(scrolls), with one pop-up open there were $one"
A shell input keyevent KEYCODE_BACK; wait_until 5 hasnt "Clock"
hasnt "Clock" && ok "Back closes the only pop-up, none is left under it" || ko "an older pop-up was left open under the new one"

step "Folders: a tap on a shortcut closes the pop-up, as a tap on an app does (c3 M2)"
seed string folder:sc '{"name":"Scorciatoie","where":"fav","apps":["com.google.android.deskclock/com.android.deskclock.DeskClock","s:org.ganimede.e2e|zz1|Zz Posta"]}' string fav 'f:sc'
tap Scorciatoie; expect "Zz Posta"; wait_until 5 settled
tap "Zz Posta"
wait_until 8 hasnt "Zz Posta" && ok "the pop-up closed on the shortcut's tap" || ko "the pop-up stayed open after tapping the shortcut"

step "Folders: Home closes an open pop-up (c3 M1)"
seed string folder:ord '{"name":"Ordine","where":"fav","apps":["com.google.android.calendar/com.android.calendar.AllInOneActivity","com.google.android.deskclock/com.android.deskclock.DeskClock"]}' string fav 'f:ord'
tap Ordine; expect "Clock"; wait_until 5 settled
A shell input keyevent KEYCODE_HOME
wait_until 5 hasnt "Clock" && ok "Home closed the pop-up" || ko "the pop-up stayed open after Home"
read -r ax ay <<<"$(cx Ordine)"; hold "$ax" "$ay"
wait_until 5 has "Rinomina"
A shell input keyevent KEYCODE_HOME
wait_until 5 hasnt "Rinomina" && ok "Home closed the folder's menu" || ko "the menu stayed open after Home"
