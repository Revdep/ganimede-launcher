# The Settings preview draws what the home draws: same favourites (folders included), same places, and a block that is on but
# empty (next event, media player) is a marked dashed outline that takes the room of the real part. Fictional data only.
# The clock's place is checked by PreviewParityFlow.mediaAndEventsInTheSameOrderAsHome, with real music and events.
# The favourites' top and bottom, below the placeholders' room: PreviewParityFlow.favouritesSitWhereTheHomeHasThemBelowThePlaceholders.
# nx: a point as thousandths of its own frame (the whole screen for the home, the miniature's phone for the preview).
FAV="com.google.android.calendar/com.android.calendar.AllInOneActivity&#10;com.google.android.deskclock/com.android.deskclock.DeskClock&#10;f:alpha"
FOLDER='{&quot;name&quot;:&quot;Folder Alpha&quot;,&quot;where&quot;:&quot;fav&quot;,&quot;apps&quot;:[&quot;com.google.android.contacts/com.android.contacts.activities.PeopleActivity&quot;]}'
nx() { echo $((($1 - FX) * 1000 / FW)); }
# parity "what" home-value preview-value: within 15 thousandths (1.5 %) of the frame
parity() { [ -n "$2" ] && [ -n "$3" ] && near "$2" "$3" 15 && ok "$1: home $2, preview $3" || ko "$1: home $2, preview $3 (thousandths of the frame)"; }
# frame home: the whole screen
home_frame() { FX=0; FY=0; FW=$W; FH=$H; }
# frame preview: the miniature's phone inside the box named by its description (4 dp above, 8 dp under, centred)
preview_frame() {
  local b; b=$(bounds "desc:Anteprima della tua schermata Home"); [ -n "$b" ] || return 1
  set -- $b
  FY=$(($2 + $(dp 4))); FH=$(($4 - $(dp 8) - FY)); FW=$((FH * W / H)); FX=$((($1 + $3 - FW) / 2))
}
# left of a node by description, as thousandths of the current frame
left_of() { local b; b=$(bounds "$1"); [ -n "$b" ] && { set -- $b; nx "$1"; }; }

step "Preview parity: the miniature matches the home"
seed string fav "$FAV" string "folder:alpha" "$FOLDER" boolean event_preview true boolean media_player true
wait_until 10 has "Folder Alpha" && ok "the home shows the folder" || ko "no Folder Alpha on the home"
hasnt "Prossimo evento" && hasnt "Lettore musicale" && ok "the empty blocks are not on the home" || ko "an empty block shows on the home"
home_frame
h_apps_left=$(left_of "desc:Calendar")
pg_settings; stap "Personalizza"
wait_until 10 settled
preview_frame || ko "no preview"
wait_until 5 has "Calendar" # the miniature reads the apps off the main thread
pill "Alfabeto"; tap "Alfabeto"; wait_until 5 settled; preview_frame
p_apps_left=$(left_of "desc:Anteprima: preferiti")
parity "favourites start" "$h_apps_left" "$p_apps_left"
hasd "Segnaposto: Prossimo evento" && hasd "Segnaposto: Lettore musicale" && ok "empty blocks are marked placeholders in the preview" || ko "placeholders not marked"
nod "Segnaposto: App musicali" && ok "no music placeholder without chosen apps" || ko "music apps placeholder with no apps chosen"
shot 22-preview
A shell input keyevent KEYCODE_HOME; wait_until 5 focus
setp del fav del "folder:alpha"
