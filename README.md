# Tessera

An Android home screen built around focus: apps in drawers, useful cards and one inbox for chats.
Kotlin and Compose, Android 8.0 (API 26) and up.

Inspired by [Ratio launcher](https://play.google.com/store/apps/details?id=com.bllocosn). Tessera is an independent project and isn't affiliated with it.

## Install

| Copy | Get it from | Installs as |
| --- | --- | --- |
| Official | Google Play, once it is listed there | Tessera, `dev.tessera.launcher` |
| Test | [GitHub releases](https://github.com/beere-softwares/tessera/releases), the `.apk` file | Tessera Test, `dev.tessera.launcher.github` |
| Your own | Build it, see [Build](#build) | Tessera Preview, `dev.tessera.launcher.preview` |

The three install side by side and keep separate settings. To move yours, save a backup in Settings and restore it in the other copy.
Releases up to 0.10.0 use the official app ID, so uninstall them before installing from Google Play.

## Layout

| Screen | What you see |
| --- | --- |
| Phone, folded | Cards, Apps and Conversations as pages |
| Unfolded, small tablet, landscape | Two panes, split at the hinge |
| Half open, tabletop | Cards above the fold, apps below |
| Large tablet | All three side by side |

The dock and search sit at the bottom of the apps. Cards and conversations are a swipe away.
Swipe up for every app from A to Z, as a list or a grid. Swipe down to close the open drawers; when they are closed, swipe down on the left for notifications or on the right to search (you can change both).
Touch and hold the search button for the menu, and tap the plus in an open drawer to add apps to it.
Touch and hold an app, a drawer or a card, then drag it to move it. Touch and hold a dock app to edit the dock in place.

## Features

- A letter strip that follows your place in All apps, with search at the bottom
- Drawers that sort themselves, each with an animated icon and colour you can change, placed at the top, centre or bottom and to the left, centre or right
- App suggestions, search with sums, unit conversion, timers, alarms and quick tasks and notes, such as `task call Ada tomorrow at 5`
- Cards: eight clock styles, weather, calendar, media, tasks with reminders and repeats, a weekly review, notes with to-dos, habits, breathing, battery, work timer, quick controls, pinned shortcuts, screen time, year in dots, dice, widgets
- News from the RSS and Atom feeds you choose, to read and save inside the launcher
- Chats with replies and mark as read and other notifications
- Dot-style games: ping pong, snake, bricks, blocks and invaders
- Focus now, on a schedule or from a Quick Settings tile, with modes such as Work and Sleep that each have their own apps, drawers, cards, look and auto-reply
- A pause before opening apps you choose, daily limits, a screen time goal, app lock and hidden apps
- A notification digest that holds back the apps you choose and delivers them together at set times
- App pairs: one tile that opens two apps side by side, where the device supports split screen
- Automatic daily or weekly backups to a folder you choose
- A hands-on tour the first time you open it, and again from Settings
- Six themes, your own primary and background colour, icon styles, shapes and packs, highlighted important apps, your own icon for any app, fonts, text and icon size
- Widget access asked for once, in setup; widget previews when you add one, and handles on the edges to resize it
- App tiles in larger sizes with live information, six calendar designs and more weather designs
- Ready-made looks, plus your own to save and share, with corners, spacing and photo backgrounds
- A swipe-up action you choose, and usage details for each app
- Animations: lively, gentle or off
- Haptic feedback for taps, holds, swipes, drags and sliders, with adjustable strength or off

Weather uses the approximate location of the phone, rounded to about 1 km, and sends it to Open-Meteo.
Android's geocoder turns it into a town name.

The bundled fonts are under the SIL Open Font License; see `app/src/main/assets/licenses`.

## Build

    ./gradlew :app:testDebugUnitTest :app:lintDebug
    ./gradlew :app:assemblePreview

`preview` is the optimised build signed with your own debug key, so you need no other key. Install it with
`adb install -r app/build/outputs/apk/preview/app-preview.apk`.

Maintainers build `:app:assembleGithub` for GitHub releases and `:app:bundleRelease` for Google Play. Both are signed with the key
described in `~/.tessera-signing/keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), which is never committed.
Without it they build unsigned.

Play Store text and images are in `play/`; `scripts/play_assets.py <screenshots>` rebuilds the images.

If Gradle fails on Windows with "Unable to establish loopback connection", set
`JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=<a folder that exists>` first.

Compose is held at BOM 2026.09.00 because later versions need SDK platform 37.1.

## Code

- `data/`: saved state and the pure functions that change it
- `apps/`, `usage/`, `notify/`, `media/`, `weather/`, `calendar/`, `feeds/`, `widgets/`: Android sources
- `guard/`: app lock, daily limits, pauses and focus
- `ui/`: Compose screens; `PaneLayout.kt` picks the layout
- `fixture/`: test app that posts a chat with reply and a media session
- `scripts/`: emulator setup and a UI driver

## Licence

[GPL-3.0](LICENSE). The bundled fonts keep their own licence.
