# Changelog

All notable user-facing changes to Ganimede Launcher. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/); versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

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
