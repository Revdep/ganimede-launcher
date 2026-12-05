# Ganimede Launcher

A free, fully offline Android launcher with no Google dependencies.

Ganimede's home screen is a clock, a vertical favourites column and an alphabet index along the screen edge.

The app is localised in English and Italian. It is currently in **beta**; see [Releases](../../releases) for the
latest version.

## Features

- **Home screen**: clock, date, weather, next calendar event and media controls.
- **Search**: apps, contacts, shortcuts and settings. Web search providers are opened in the browser.
- **Notifications**: badges, previews, a full notification panel, a digest delivered every 6–7 hours, and break
  reminders.
- **Appearance**: icon shapes and icon packs, fonts, colours, preset themes and a freely arranged home screen.
- **Weather**: provided by [Breezy Weather](https://github.com/breezy-weather/breezy-weather); Ganimede itself never
  connects to the network.
- **Backup and restore**: all settings are exported to a JSON file in a location you choose.

A user guide (in Italian) is available in [docs/GUIDA.md](docs/GUIDA.md).

## Privacy and permissions

Ganimede does not request the `INTERNET` permission, uses no Google services and contains no analytics or tracking.
Each permission is requested only when the feature that needs it is enabled, and the launcher remains fully usable
without any of them.

| Permission | Used for |
|---|---|
| Calendar, Contacts | Next event on the home screen; contacts in search |
| Notification access | Badges, previews, digest, media controls |
| Accessibility service | System actions: lock screen, screenshot, recent apps, power menu, notification shade, quick settings |
| Post notifications | Break reminders |
| Expand status bar | Swipe down to open notifications |
| Request uninstall | "Uninstall" from an app's menu |
| Set alarm (`SET_ALARM`) | "New alarm" and "New timer" actions |
| Start tasks from recents, control app transitions (`START_TASKS_FROM_RECENTS`, `CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS`) | Apps opening out of their icon as folders do. Only with the system install via the Magisk/KernelSU module; never granted to a normal install |

## Installation

The recommended way to install and receive updates is [Obtainium](https://github.com/ImranR98/Obtainium): add this
repository's URL and install the APK from [Releases](../../releases). Then set Ganimede as the default home app.

When an APK is sideloaded, Android 13 and later may block notification access and the accessibility service. To allow
them, open *App info → ⋮ → Allow restricted settings*.

### System install (optional, root)

Each release also ships `Ganimede-Launcher-magisk.zip`, a Magisk/KernelSU module that installs Ganimede as a privileged
system app, so apps open growing out of their icon as folders do (a green dot in *Settings → Privacy & permissions*
shows it is active). It needs a rooted phone. The module carries the release APK: an installed copy signed with another
key (for example a debug build) makes the installation abort, so the copy and its data are left as they are. Removing the
module when no user-installed copy is left removes Ganimede and its data: export a backup first.

## Building from source

Requirements: Android SDK (compileSdk 35) and JDK 17.

```sh
./gradlew assembleDebug assembleRelease
```

The core unit tests (`coreTest`) run before every build. APKs are written to the project root. Without a
`keystore.properties` file, the release build is signed with the debug key.

### Testing

- **Core tests**: `./gradlew coreTest` runs the fast, deterministic unit tests for all non-UI logic.
- **End-to-end tests**: `e2e/run.sh <device-serial>` runs the UI flow suite against an emulator; set `ONLY=<section>`
  to run a single section. The full suite runs in CI, sharded across parallel emulators.

## Bundled assets

### Fonts

`src/main/assets/fonts` contains Roboto (variable weight and width), Roboto Mono and Carrois Gothic SC, copied
unmodified from [google/fonts](https://github.com/google/fonts) under the SIL Open Font License 1.1 (see
[LICENSE-FONTS](LICENSE-FONTS)). The Light, Thin, Medium, Condensed, Monospace and Small Caps styles are rendered with
these files, so they stay consistent on devices where the system font has been replaced by the manufacturer or a
theme.

### Icons

`src/main/assets/icons.bin` contains icons from [Arcticons](https://github.com/Arcticons-Team/Arcticons) (Donnnno and
contributors, licensed under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/); see
[LICENSE-ARCTICONS](LICENSE-ARCTICONS)), converted by `tools/icons/pack.py` from commit
`da2fa5694ccfea800a9b88f556131a20908e95c1`. To regenerate the file from an Arcticons checkout at that commit:

```sh
python3 -I tools/icons/pack.py <arcticons-dir> src/main/assets/icons.bin <android-app-categories-dir>
python3 -I tools/icons/test_pack.py
```

The same file holds app categories, used to draw a glyph for apps without an Arcticons icon. They are built from the
curated table `tools/icons/categories/curated.tsv` and from
[heysupratim/android-app-categories](https://github.com/heysupratim/android-app-categories) at commit
`05ba4fb166ae3e5dd66ee50645ac8a6186259216` (public domain, [Unlicense](https://unlicense.org/); data from 2017).

## License

Copyright © 2026 Revdep

Ganimede Launcher is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
version (GPL-3.0-or-later). It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY. See
[LICENSE](LICENSE) for the full text.

Ganimede is not affiliated with or endorsed by any other launcher or its authors.
