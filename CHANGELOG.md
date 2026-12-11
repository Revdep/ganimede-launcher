# Changelog

All notable user-facing changes to Ganimede Launcher. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/); versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.0.19] - 2026-12-11

### Added
- Notification panel: background colour, opacity and text size in Settings → Notifications.

### Changed
- Notification panel: joined tiles under each app's real icon, the sender named once, and a long press opens a chat as bubbles and a mail or any other notification as one bubble whose whole text scrolls, with "Open in <app>"; times read "12 min".
- Transitions without flicker: coming back from Settings, returning to the Home, jumping to a letter, opening an app from the A–Z list and a cold start no longer show a stray frame.

### Security
- Backup: a crafted backup file can no longer slow down or crash the Home, and picked icons come only from installed icon packs.

## [0.0.18] - 2026-12-09

### Added
- Music player: background colour, opacity, text colour and outline colour in Customize → Music player.
- Folder notifications: slide a favourite folder for a pop-up of its apps' notifications, grouped by app.
- Home: swipe down on the right half opens quick settings, for phones with a split shade (Customize → Notifications).

### Changed
- Music player: compact and centred. The round cover plays and pauses inside its progress ring, the title sits over four keys, and nothing is mirrored with the left hand. A long press on the cover opens the playing app.
- Weather: the tap tiles say what they open; "Get Breezy Weather" offers the standard build (IzzyOnDroid) or the FOSS build (F-Droid).
- Ganimede button page: the same options button as Customize, and a new menu icon.

## [0.0.17] - 2026-12-09

### Added
- French, Spanish and Portuguese, chosen in Settings → Language or followed from the phone.
- Ganimede's new identity on the app icon, the themed icon, the notification icon and the Ganimede button.

### Changed
- Italian and English texts rewritten: shorter and plainer.
- Alphabet: the picked letter is drawn larger and brings its first app to 20% of the screen.
- Weather: "Get Breezy Weather" opens Breezy in the installed store, or on IzzyOnDroid when there is none.

### Fixed
- Voice notes: a note whose audio arrives after its notification, as Telegram does while it is open, now gets its player, also in a pop-up already open.

## [0.0.16] - 2026-12-08

### Added
- Folders: a widget in a folder can be resized with a handle, moved to another folder or to the widget panel, and reordered by dragging, as in the widget panel; the widget panel can move a widget into a folder.
- When the widget panel is off, moving a widget there asks to turn it on and opens Settings on its switch, which flashes; the widget follows once the panel is on.
- Search: apps installed in the last 7 days appear under the folders in the empty search.
- Music player: with two or more media apps, a sideways swipe on the player switches between them.

### Changed
- A folder with a widget never grows past the rows that fit under the status bar: apps and widgets together. When there is no more room a short message says so.
- Music player: the 10 s keys use the app's own rewind and fast forward when it has them.
- Customize: the options button in the accent colour, and Folders and Themes as tabs again.

### Removed
- The "Hide status bar" option, which did not work.

## [0.0.15.1] - 2026-12-07

### Added
- Music player: buttons to go back and forward 10 seconds, beside previous and next; they hide when the playing app cannot seek.

### Changed
- Music player controls take only the room their icon needs, so the title has more space.

### Fixed
- "Add to Home screen" from Firefox or Chrome shows where to put the shortcut again, above the page.
- The Home no longer stops on Android 8 to 13 when the music player is shown.

## [0.0.15] - 2026-12-06

### Added
- Widget panel: a left swipe opens pages of widgets, with automatic backgrounds, full-width widgets, reordering and a pencil to reconfigure a widget.
- Wallpaper blur and blur behind pop-ups; on phones that cannot blur windows the controls are greyed with the reason.
- Apps open growing out of their icon when Ganimede is installed as a system app with the Magisk/KernelSU module attached to the release.
- Clock styles from free fonts, and new styles that keep the Home arrangement.
- Notifications page in Settings and the badge look: shape, bubble and text colour, colour bands by count (off by default).
- Weather pop-up in cards, with feels-like, UV, sun times and the rain chance of each hour.
- Screen off returns to the clean Home; a double tap on the favourites' empty part locks the screen.
- The calendar is a Customize part with its own place, size and background.

### Changed
- Customize: the preview equals the Home, every part sits on its own box with magnets, and the editor has the preview on the left and size and position on the right.
- The Ganimede button can be placed anywhere on the Home, by drag or arrows, never over another part; a saved place stays where it was seen.
- Folders: they live outside the favourites at the bottom of the A-Z list, open growing out of their icon, and have their own Customize sheet; folder names share one size.
- Music player redrawn: its size scales the whole row and the controls sit at the right.
- The Home appears whole on its first frame and comes back lighter after an app.
- Search opens on the field only; an empty search lists the folders.
- Settings sliders, dialogs that follow a rotation, and a picked value that keeps the page and the focus.

### Fixed
- Opaque two-tone icons stay readable in the light theme.
- The badge is drawn whole on the icon corner at every size and font scale.
- When Android refuses the notification access, Ganimede shows it instead of silently dropping badges.

## [0.0.14.2] - 2026-11-30

### Changed
- Everything Ganimede draws as interface now follows the system theme, light by day and dark by night, with no switch: Settings, menus, dialogs, the notification sheet, the notification bubbles on the home, the drag bar and the folder pop-up's Automatic background. Open menus change with the theme; the home text colour stays your choice.
- The folder background "Automatic" now follows the system theme, so the "Follow system theme" tile is gone; a folder that had it uses Automatic.

## [0.0.14.1] - 2026-11-30

### Added
- A black background for folders, in Settings and in each folder's own look.
- A folder background that follows the system theme: light by day, dark by night. An open folder changes with it.

### Changed
- A favourite's row on the home follows its icon like the preview in Settings (icon, plus the chosen spacing), also with small
  icons; the 48 dp touch target is kept without making the row taller (a touch near a row goes to the nearest one).
- The alphabet's swipe zone is 58 dp from the edge on both sides, always (the opposite side was 32 dp). The apps column
  never enters either zone: a saved apps offset below 58 dp is read as 58, so those rows may move up to 26 dp. The
  alphabet's own offset now only moves the letters inside their zone (-20..20 dp; a larger saved one is held there).
- The unread counter shows the exact number up to 99, then "99+" (it was "9+" from 10).

### Fixed
- App names in a folder with two or more columns are as big as in one column; a long name wraps to two lines, then ends in "...".

## [0.0.14] - 2026-11-30

### Removed
- The Classic home (paged grid, dock and app drawer) and its settings. Ganimede has the List home only. A saved or
  restored Classic setting is ignored and dropped; a backup made on the Classic home restores without error.

## [0.0.13] - 2026-11-29

### Fixed
- Back with the keyboard open now only hides the keyboard, also with an empty search; the next Back closes the drawer.
- A slow swipe up right after the home starts drags the drawer instead of opening the home menu.
- Dragging the bottom edge of a block upwards resizes the block instead of opening the drawer.
- A List folder stays in the drawer even when its letter has no other apps.
- Small icons keep a 48 dp touch target.
- An updated icon pack redraws the home without a restart.
- The home is rebuilt when the system 12/24-hour format changes.

## [0.0.12] - 2026-11-28

### Added
- Icon size in three levels: the general size applies to favourites, the app list, search results and folders; folders
  have their own default, and each folder can override it. Every level has a reset that asks before restoring the default.
- Changing the icon pack while some icons are customised asks first: keep them, replace them, or make a backup.
- Folder badges show the sum of their apps' unread counts.
- Bundled fonts (Roboto, Roboto Mono, Carrois Gothic SC), so the Light, Thin, Medium, Condensed, Monospace and Small
  Caps styles look the same on every device.

### Changed
- The minimum icon size is now 20 dp, and all icon sizes move in 4 dp steps (the List default is 56 dp).
- Unread badges stay readable on small icons.
- "Move up / Move down" appears only on favourites, never in the alphabetical list.
- Settings, search and the preview read installed apps off the main thread; the home is rebuilt only for the settings it
  draws.

### Fixed
- Widgets inside folder pop-ups and stacks are drawn at their real size.
- The no-favourites hint no longer flashes while the apps are loading.
- Notification access that is granted but not connected now explains how to fix it.
- Work-profile icons keep their original frame.
- A folder pop-up rebuilt under a lifting finger no longer crashes.
- Restoring the quick button position redraws the home.
