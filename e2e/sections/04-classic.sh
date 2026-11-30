# deep checks: every modifier has its effect
step "Classic grid: positions and columns"
seed classic
read -r c1x c1y <<<"$(cx Calendar)"; read -r c2x c2y <<<"$(cx Clock)"; read -r c3x c3y <<<"$(cx Contacts)"
[ -n "$c1x" ] && [ "$c1y" = "$c2y" ] && [ "$c2y" = "$c3y" ] && ok "three apps on the first grid row" || ko "first row wrong: $c1x,$c1y $c2x,$c2y $c3x,$c3y"
# the cell width is Grid.edge (GridTest): here the grid is on the screen, and a live change of columns widens the cells
w5=$((c2x - c1x))
setp int grid_cols 4
read -r n1x _ <<<"$(cx Calendar)"; read -r n2x _ <<<"$(cx Clock)"
[ -n "$n1x" ] && [ $((n2x - n1x)) -gt "$w5" ] && ok "4 columns: cells widen ($w5 → $((n2x - n1x)) px)" || ko "4 columns: cell width $((n2x - n1x)), was $w5"
shot 20-grid-4cols

step "Classic: a favourite added in List shows on the grid in Classic"
# The UI flow only: add a favourite from the List drawer, switch to Classic in Settings, see it on the grid.
# (The migration's skip rule is proved in core: FavouritesTest.testMigrationKey*.)
seed classic; wait_until 8 has "Calendar"
settings_mode() { # $1 Lista|Classica: Settings from the home screen (an empty spot of both modes), mode tile, back home
  A shell input keyevent KEYCODE_HOME; wait_until 5 focus
  A shell input swipe 540 1500 540 1500 1500; tap "Impostazioni Ganimede"; tap "Personalizza"
  stap "$1"; A shell input keyevent KEYCODE_HOME; wait_until 5 focus; }
settings_mode Lista
wait_until 8 eval '[ "$(pref mode)" = list ]' && ok "switched to List without a restart" || ko "mode = $(pref mode)"
open_drawer; typ sett; wait_until 5 has "Settings"
read -r sx sy <<<"$(cx Settings)"; hold "$sx" "$sy"
expect "Aggiungi ai preferiti" && tap "Aggiungi ai preferiti"
wait_until 5 eval '[ -n "$(pref fav | grep com.android.settings)" ]' && ok "Settings is a favourite" || ko "fav = $(pref fav)"
A shell input keyevent KEYCODE_BACK; wait_until 5 hasnt 'sett"'
settings_mode Classica
wait_until 8 has "Settings" && ok "the new favourite is on the classic grid" || ko "favourite added in List is missing from the Classic grid"
has "Calendar" && ok "existing placements kept" || ko "Calendar left the grid"

step "Classic: labels on/off"
setp boolean hide_labels true
wait_until 5 hasd "Calendar" || ko "the icons did not come up"
hasnt "Calendar" && ok "labels hidden" || ko "labels still shown"
hasd "Calendar" && ok "icons still there (named for accessibility)" || ko "icons gone with the labels"
setp boolean hide_labels false
