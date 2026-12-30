# Tessera

An Android home screen built around focus: apps in drawers, useful cards and one inbox for chats.
Kotlin and Compose, Android 8.0 (API 26) and up.

## Layout

| Screen | What you see |
| --- | --- |
| Phone, folded | Cards, Apps and Conversations as pages |
| Unfolded, small tablet, landscape | Two panes, split at the hinge |
| Half open, tabletop | Cards above the fold, apps below |
| Large tablet | All three side by side |

Search, the dock and the menu sit at the bottom of the apps. Cards and conversations are a swipe away.
Swipe up for every app from A to Z, as a list or a grid. Swipe down to close the open drawers.
Touch and hold a dock app to edit the dock in place.

## Features

- Drawers that sort themselves, each with an animated icon and colour you can change, placed at the top, centre or bottom and to the left, centre or right
- App suggestions, search with sums and unit conversion
- Cards: seven clock styles, weather, calendar, media, tasks, notes, habits, breathing, battery, work timer, quick controls, pinned shortcuts, screen time, widgets
- Chats with replies and other notifications in one list
- Focus now or on a schedule, with an optional auto-reply; daily limits, a screen time goal, app lock and hidden apps
- Six themes, icon styles and packs, your own icon for any app, fonts, text and icon size
- Animations: lively, gentle or off

Weather uses the approximate location of the phone, rounded to about 1 km, and sends it to Open-Meteo.
Android's geocoder turns it into a town name.

The bundled fonts are under the SIL Open Font License; see `app/src/main/assets/licenses`.

## Build

    ./gradlew :app:testDebugUnitTest :app:lintDebug
    ./gradlew :app:assemblePreview

`preview` is the optimised release build signed with the debug key. `release` is signed with the key described in
`~/.tessera-signing/keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Keep a copy of that folder.

Play Store text and images are in `play/`; `scripts/play_assets.py <screenshots>` rebuilds the images.

If Gradle fails on Windows with "Unable to establish loopback connection", set
`JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=<a folder that exists>` first.

Compose is held at BOM 2026.09.00 because later versions need SDK platform 37.1.

## Code

- `data/`: saved state and the pure functions that change it
- `apps/`, `usage/`, `notify/`, `media/`, `weather/`, `calendar/`, `widgets/`: Android sources
- `guard/`: app lock, daily limits and focus
- `ui/`: Compose screens; `PaneLayout.kt` picks the layout
- `fixture/`: test app that posts a chat with reply and a media session
- `scripts/`: emulator setup and a UI driver
