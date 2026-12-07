SETTINGS=com.android.settings/com.android.settings.Settings

step "List mode: favourites"
seed
expect "Calendar"
# Where the parts go is issue 184's (Magneti), instrumented: the start arrangement (MagnetStartFlow), the saved places on the
# Home (ClockArrowsFlow.homeClockMovesByTheArrows, clockAndLineMoveIndependentlyOnHome, CalendarHomeFlow, MediaBrickFlow,
# AlphabetZonesFlow). The old offsets and the bottom edge are gone (spec 0 and 11).
shot 27-list

# The drag of a favourite onto another's place is src/androidTest FavouriteDragFlow.

# SearchDefectFlow.moveRowsBelongOnlyToTheFavouritesMenu preserves both menu contexts and the actual move.
# SearchDefectFlow.aLaunchFromSearchResultsIsCountedOnceInTheLiveFile preserves the exact launch count;
# ranking by use is core SearchTest.testRankByScoreThenMostUsed.

# Fonts (rule 27, issue 238: the old shell step, pixel pictures of the home, is gone): the choice through Personalizza › Temi tab ›
# Opzioni dei temi is SettingsPagesFlow.customizeThemesFontsAndFolderPill (font = monospace saved); that Sottile, Maiuscoletto and
# Monospaziato draw the Home apart from Predefinito is core FontsTest.testSottileMaiuscolettoAndMonospaziatoDrawTheHomeApartFromPredefinito,
# the choice → face map FontsTest, Predefinito as a fresh start FontsTest.testPredefinitoIsTheFreshDefault.

step "Breezy weather broadcast: only its own action is read"
seed
BW='nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER'
wx_place() { live_read && grep -c 'Zz Prova' <<<"$LIVE_XML"; } # a file not read whole prints nothing: neither 0 nor a count
stored() { [ "$(wx_place)" -gt 0 ] 2>/dev/null; }
A shell am force-stop $PK
# am broadcast returns when the receiver is done ("Broadcast completed"): that is the signal, then the check that nothing was stored
out=$(A shell "am broadcast -f 32 -n $PK/.BreezyReceiver -a nodomain.example.OTHER --es WeatherJson '{\"location\":\"Zz Prova\",\"currentTemp\":293}'")
[[ $out == *"Broadcast completed"* ]] && [ "$(wx_place)" = 0 ] && ok "another action with the same extras is ignored" || ko "a foreign action changed the weather"
A shell "am broadcast -f 32 -a $BW -p $PK --es WeatherJson '{\"location\":\"Zz Prova\",\"currentTemp\":293}'" >/dev/null
wait_until 10 stored && ok "the Breezy action stores the weather" || ko "the Breezy broadcast was not stored"
