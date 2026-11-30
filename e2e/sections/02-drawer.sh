step "Drawer and search"
seed
open_drawer; shot 11-drawer
typ "cal"
wait_until 5 has "Calendar" && ok "search finds Calendar" || ko "search misses Calendar"
# a signal only a search shows (the Web row), and an app the filter takes out: not the unfiltered list
wait_until 5 has "Cerca “cal” con" && hasnt "Camera" && ok "the search filters: the Web row is there, Camera is gone" || ko "no filtering: no Web row, or Camera still listed"
shot 12-search

step "Back with the keyboard up: the first hides only the keyboard, the second goes home; key and edge swipe"
# The user's Back is the key or, with gesture navigation, a swipe in from the screen's left edge: the keyboard takes the
# first one in both cases, the drawer stays (097: an empty search used to close with it).
for how in key edge; do
  seed; open_drawer
  kbd || tap "Cerca app, contatti, scorciatoie…"
  wait_until 5 kbd || ko "$how: no keyboard on the empty search"
  user_back $how
  wait_until 5 eval '! kbd' && ! wait_until 3 hasnt "Cerca app" && has "Calendar" \
    && ok "$how, empty: first back hides only the keyboard, the apps stay" || ko "$how, empty: first back closed the drawer"
  user_back $how
  wait_until 5 hasnt "Cerca app" && ok "$how, empty: second back goes home" || ko "$how, empty: drawer still open after the second back"
  open_drawer; kbd || tap "Cerca app, contatti, scorciatoie…"; typ "cal"; wait_until 5 kbd || ko "$how: no keyboard while typing"
  user_back $how
  wait_until 5 eval '! kbd' && ! wait_until 3 hasnt 'cal"' && has "Calendar" \
    && ok "$how, text: first back hides the keyboard, results stay" || ko "$how, text: first back left the results"
  user_back $how
  wait_until 5 hasnt 'cal"' && ok "$how, text: second back goes home" || ko "$how, text: search still open after the second back"
done

step "An app's menu over an empty search: the menu takes the keyboard down, the search stays open behind it"
seed; open_drawer; wait_until 5 kbd || ko "no keyboard on the search"
read -r mx my <<<"$(cx Calendar)"; A shell input draganddrop "$mx" "$my" "$mx" "$my" 1500 # long-press: the app's menu
expect "Rimuovi dai preferiti"
A shell input keyevent KEYCODE_BACK; wait_until 5 hasnt "Rimuovi dai preferiti"
wait_until 3 has "Cerca app" && ok "the search is still open after the menu" || ko "the menu closed the search behind it"

CONTACTS=content://com.android.contacts
emu_only "drawer: test contacts" || return 0
# One flow, one step: the next checks read the contacts the first one inserted (and the count it left, Show all (8) then (9)).
step "Search: contacts: every match in order, an email, a phone number, a chat contact that did not merge"
# the test contacts and the permission go away at the end (also when the run stops here), and before inserting in case an earlier run stopped halfway
prova_clean() {
  A shell "content delete --uri '$CONTACTS/raw_contacts?caller_is_syncadapter=true' --where \"account_type LIKE 'org.ganimede.e2e%'\""
  A shell pm revoke $PK android.permission.READ_CONTACTS
}
prova_clean
defer prova_clean
names=("Zz Prova H" "Zz Prova G" "ZZ PROVA F" "Zz Prova E" "Zz Prova D" "Zz Prova C" "Zz Prova B" "Zz Prova A")
for n in "${names[@]}"; do # a raw contact of the e2e account with a name and a number, C an email instead
  A shell "content insert --uri $CONTACTS/raw_contacts --bind account_type:s:org.ganimede.e2e --bind account_name:s:e2e"
  id=$(A shell content query --uri $CONTACTS/raw_contacts --projection _id --sort "'_id DESC'" | head -1 | grep -o '_id=[0-9]*' | cut -d= -f2)
  A shell "content insert --uri $CONTACTS/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:'$n'"
  if [ "$n" = "Zz Prova C" ]; then # email only: listed, without a call button
    A shell "content insert --uri $CONTACTS/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/email_v2 --bind data1:s:zz.prova@example.org --bind data2:i:2"
  else A shell "content insert --uri $CONTACTS/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:555010$id --bind data2:i:2"; fi
done
A shell pm grant $PK android.permission.READ_CONTACTS
seed boolean contacts_search true
open_drawer
typ "Zz Prova"
expect "Zz Prova A"
calls() { [ "$(screen | grep -o 'text="✆"' | wc -l)" -eq "$1" ]; } # call buttons: one per contact shown with a number
wait_until 5 calls 4 && ok "first five: the four with a number have their call button" || ko "first five: call buttons wrong"
# issue 064: TalkBack names each contact button's action and contact; each is a 48 dp target
hasd "Chiama Zz Prova A" && hasd "Messaggio a Zz Prova A" && hasd "Email a Zz Prova C" \
  && ok "contact buttons are described (Chiama / Messaggio a / Email a + name)" || ko "contact buttons lack their description"
target48 "desc:Chiama Zz Prova A" && target48 "desc:Email a Zz Prova C" && ok "contact buttons are 48 dp targets" || ko "contact buttons are under 48 dp"
tap "Mostra tutti (8)"
wait_until 5 kbd; A shell input keyevent KEYCODE_BACK; wait_until 5 eval '! kbd' # the keyboard covers the last rows; Back hides it and keeps the search
wait_until 5 calls 7 && ok "Show all: the seven with a number have their call button" || ko "Show all: call buttons wrong"
# The order comes from the provider's SQL sort (no core rule): the user sees the contacts by name.
top() { local b; b=$(bounds "$1"); echo "${b#* }" | cut -d' ' -f1; }
ya=$(top "Zz Prova A"); yu=$(top "Zz Prova H")
[ -n "$ya" ] && [ -n "$yu" ] && [ "$ya" -lt "$yu" ] && ok "contacts by name: A above H" || ko "contacts not by name (A y=$ya, H y=$yu)"
shot 13-contacts
for n in "${names[@]}"; do see "$n"; done
typ "o"; A shell input keyevent KEYCODE_DEL # Show all holds only for the text it was tapped for
wait_until 5 has "Mostra tutti (8)" && ok "another text and back: five again, with Show all" || ko "another text and back: still all, no Show all"
# Closing the search is the wiring that resets Show all (Search.showAllHolds only compares texts).
tap "Mostra tutti (8)"; wait_until 5 hasnt "Mostra tutti (8)"
close_search; wait_until 5 hasnt 'Zz Prova"' # keyboard, then search
open_drawer; typ "Zz Prova"
wait_until 5 has "Mostra tutti (8)" && ok "search reopened: five again, with Show all" || ko "search reopened: still all, no Show all"

# Search: a contact's email is read from the provider and its words count
# The word rules (word start, domain left out, one word per term) are SearchTest's; this proves the email reaches them.
close_search; wait_until 5 hasnt 'Zz Prova"'
open_drawer; typ "pro pro"
wait_until 5 has 'pro pro"' || ko "pro pro not typed"
# Zz Prova C has "prova" in its name and in its email: two different words, so it stays; Zz Prova A has one
expect "Zz Prova C"
wait_until 5 hasnt 'Zz Prova A"' && ok "pro pro leaves out Zz Prova A (one word cannot serve two)" || ko "pro pro finds Zz Prova A (one word for two)"

# Search: a contact is found by its phone number, digits only
close_search; wait_until 5 hasnt 'pro pro"'
A shell "content insert --uri $CONTACTS/raw_contacts --bind account_type:s:org.ganimede.e2e --bind account_name:s:e2e"
id=$(A shell content query --uri $CONTACTS/raw_contacts --projection _id --sort "'_id DESC'" | head -1 | grep -o '_id=[0-9]*' | cut -d= -f2)
A shell "content insert --uri $CONTACTS/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:'Zz Prova Num'"
A shell "content insert --uri $CONTACTS/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:'347 1234567' --bind data2:i:2"
open_drawer; typ "347 12"
wait_until 5 has "Zz Prova Num" && ok "347 12 finds the contact by number, spaces ignored" || ko "number search misses the contact"
close_search; wait_until 5 hasnt '347 12"'
# a contact added after a search is seen at the next one: the last queries' hits are dropped when the search closes
open_drawer; typ "Zz Prova"
wait_until 5 has "Mostra tutti (9)" && ok "Zz Prova Num, added after the first search, is counted: Show all (9)" || ko "a contact added since the last search is not counted"

# Search: a chat contact (WhatsApp, Telegram) that did not merge with the phone contact is not a second row
# the same person twice: the phone contact, and a raw contact of a messenger account with a name and no number or email
# (aggregation disabled, as when the names differ slightly and the provider keeps them apart)
for acct in org.ganimede.e2e org.ganimede.e2e.chat; do
  mode=0; [ "$acct" = org.ganimede.e2e.chat ] && mode=3
  A shell "content insert --uri $CONTACTS/raw_contacts --bind account_type:s:$acct --bind account_name:s:e2e --bind aggregation_mode:i:$mode"
  id=$(A shell content query --uri $CONTACTS/raw_contacts --projection _id --sort "'_id DESC'" | head -1 | grep -o '_id=[0-9]*' | cut -d= -f2)
  A shell "content insert --uri $CONTACTS/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:'Zz Prova Chat'"
  [ "$mode" = 3 ] || A shell "content insert --uri $CONTACTS/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:555010$id --bind data2:i:2"
done
close_search; wait_until 5 hasnt 'Zz Prova"'
open_drawer; typ "Chat"
expect "Zz Prova Chat"
rows() { [ "$(screen | grep -o 'text="Zz Prova Chat"' | wc -l)" -eq "$1" ]; }
wait_until 5 rows 1 && ok "the person is listed once" || ko "the person is listed $(screen | grep -o 'text="Zz Prova Chat"' | wc -l) times"
shot 14-chat
