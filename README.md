<h1 align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/ganimede-dark.png">
    <img alt="Ganimede Launcher" src="docs/brand/ganimede-light.png" width="360">
  </picture>
</h1>

<p align="center"><b>Your own orbit.</b><br>Your device. Your space. Your rules.</p>

<p align="center"><a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22org.ganimede.launcher%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FRevdep%2Fganimede-launcher%22%2C%22author%22%3A%22Revdep%22%2C%22name%22%3A%22Ganimede%20Launcher%22%7D"><img alt="Get it on Obtainium" src="docs/brand/badge_obtainium.png" height="36"></a></p>

A free, fully offline Android launcher with no Google dependencies.

Ganimede's home screen is a clock, a vertical favourites column and an alphabet index along the screen edge.

The app is localised in English, Italian, French, Spanish and Portuguese. It is currently in **beta**; see
[Releases](../../releases) for the latest version.

## What makes Ganimede different

- **Listen to voice messages without sending a "listened" receipt.** Voice messages from WhatsApp, Telegram and other
  chat apps play straight from their notification. Ganimede plays them, not the chat app, so the sender never sees that
  you listened.
- **A button that does what you want.** The Ganimede button takes the icon you choose, even your own picture, and its
  own action for tap, double tap, triple tap and long press. Its pop-up holds apps and a widget.
- **Widgets at a usable size, one swipe away.** A sideways swipe on the home screen opens the widget panel: pages of
  full-width widgets whose height you set, so a calendar or a weather widget finally has room to be read.
- **Countless home screen combinations.** The clock, widgets, apps and the alphabet are blocks you move and resize
  freely, snapping to a 4 dp grid. Add 15 clock styles, icon shapes and icon packs, fonts, colours and folder looks, so
  your home screen can look like no one else's.
- **Themes you can share in a message.** Copy your theme and paste it in any chat: whoever pastes it into Ganimede gets
  the same look.

## Features

- **Home screen**: clock, date, weather, next calendar event and media controls; with two or more media apps, a
  sideways swipe on the player switches between them. Swipe a favourite sideways to read its notifications.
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

The recommended way to install and receive updates is [Obtainium](https://github.com/ImranR98/Obtainium):
[add Ganimede to Obtainium][obtainium-add] with one tap, or add this repository's URL by hand, then install the
APK from [Releases](../../releases). Then set Ganimede as the default home app.

[obtainium-add]: https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22org.ganimede.launcher%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FRevdep%2Fganimede-launcher%22%2C%22author%22%3A%22Revdep%22%2C%22name%22%3A%22Ganimede%20Launcher%22%7D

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

### Images

`docs/brand/badge_obtainium.png` is the "Get it on Obtainium" badge from
[ImranR98/Obtainium](https://github.com/ImranR98/Obtainium) (GPL-3.0), trimmed of its transparent border.

## Acknowledgements

None of this would have been possible without the great [@UZ4ever](https://github.com/UZ4ever) and
[@Ralf979](https://github.com/Ralf979), who put up with me and helped hunt down most of the bugs along the way, and
[@Federicokalik](https://github.com/Federicokalik), who designed the logo and the graphics. A special mention goes to
Claude, who lent us its firepower to write code quickly.

## License

Copyright © 2026 Revdep

Ganimede Launcher is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
version (GPL-3.0-or-later). It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY. See
[LICENSE](LICENSE) for the full text.

Ganimede is not affiliated with or endorsed by any other launcher or its authors.
