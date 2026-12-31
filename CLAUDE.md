# CLAUDE.md

Tessera is an Android home launcher in Kotlin and Jetpack Compose (minSdk 26, compileSdk and targetSdk 37). `README.md` covers features, install and the package map; this file covers what you need to change the code. Where they disagree with the code, trust the code.

This repository is public. Never commit signing keys, `keystore.properties`, `local.properties` or personal data.

## Commands

Needs JDK 17 or later and an Android SDK with platform 37.0, found through `ANDROID_HOME` or `sdk.dir` in `local.properties`. Gradle fetches build tools itself once the SDK licence is accepted. On Windows use `.\gradlew.bat`.

| Task | Command |
| --- | --- |
| Unit tests and lint (run before calling work done) | `./gradlew :app:testDebugUnitTest :app:lintDebug` |
| One test class | `./gradlew :app:testDebugUnitTest --tests "dev.tessera.launcher.LayoutOpsTest"` |
| Compile check only | `./gradlew :app:compileDebugKotlin` |
| Optimised build, debug key | `./gradlew :app:assemblePreview` |
| Install it | `adb install -r app/build/outputs/apk/preview/app-preview.apk` |
| On-device test (needs a device or emulator) | `./gradlew :app:connectedDebugAndroidTest` |

- Put tasks in one Gradle call. Separate calls in the same checkout wait for each other.
- A first build downloads a lot and can take over 10 minutes. Run it in the background.
- Lint reports go to `app/build/reports/lint-results-debug.html`. Lint has some existing warnings and no errors; don't add to them.
- "Unable to establish loopback connection" on Windows: see the `JAVA_TOOL_OPTIONS` fix in `README.md`.

### Trying it on an emulator

With `adb` and Python on `PATH`:

- `scripts/seed-emulator.sh <serial> [app id]` makes Tessera the home app and grants usage, contacts, calendar, location and notification access. It is a bash script and defaults to the preview app ID.
- `python scripts/drive.py <serial> <output folder> <step>...` drives the UI by visible text or content description, for example `tap:Settings shot:settings`. Steps: `tap`, `hold`, `drag:a>b`, `type`, `key`, `sh`, `wait`, `shot`, `emu`, `has`, `list`. `shot` needs Pillow.
- The `:fixture` module is a test app that posts a chat with a reply action and a media session.

## Build types

| Type | App ID suffix | Signed with | Use |
| --- | --- | --- | --- |
| `debug` | `.preview` | debug key | tests, lint |
| `preview` | `.preview` | debug key | local optimised build |
| `github` | `.github` | release key | GitHub releases |
| `release` | none | release key | Google Play |

`preview`, `github` and `release` are minified and shrunk, so check reflection or serialisation changes in `preview`, not only `debug`. The names shown on the device are overridden in `app/src/preview/res` and `app/src/github/res`; a new string in `main` that contains the app name may need both.

## Architecture

- **State:** one immutable `LauncherState` (`data/Models.kt`), saved as JSON by `StateStore`. The UI observes `store.state`.
- **Changes to state:** pure functions, mostly extensions on `LauncherState` in `data/` such as `LayoutOps.kt` and `FeedOps.kt`. UI code applies them with `LocalActions.current.edit { ... }`; elsewhere use `store.update` or `store.updateNow`.
- **Dependencies:** `Graph` in `TesseraApp.kt` builds every repository by hand and is reached through `context.graph`. There is no DI framework and no view models per screen.
- **Activity work:** launching apps, permissions, authentication and widgets go through the `Actions` interface (`ui/Actions.kt`), which `MainActivity` implements.
- **Layout:** `paneLayout()` in `ui/PaneLayout.kt` picks pager, two panes, stacked or three panes from the size and hinge. UI changes should work in all four.
- **Guard:** `GuardPolicy.decide` holds the rules for app lock, limits, pauses and focus. `GuardService` (accessibility) and `GuardActivity` apply them.

- **Focus modes:** `FocusState` holds plain focus plus named modes. `LauncherState.during(now)` gives the state as the running mode shows it. `Home` gets both: pass the shown state to panes and the saved one to screens that edit settings, cards or focus.
- **Reminders:** `Graph` schedules the next due task with an exact in-process alarm and an inexact backstop to `ReminderReceiver`, so no exact-alarm permission is needed.

App keys look like `package/class#userSerial`. Build and split them with `appKey`, `packageOf` and `profileKeyOf` so work-profile apps stay separate. App pairs sit in drawers and the dock as `pair:<id>/pair#0`; use `packagesOf` when a key may be a pair.

## Rules that are easy to break

**Saved state must stay readable.** Users' layouts, backups and shared looks are this JSON.
- Give every new field a default value.
- Don't rename or remove serialised fields, enum entries or a card's `@SerialName` without handling old data. Unknown enum values silently fall back to the default.
- A new card type needs a new `Card` subclass with its own `@SerialName`, plus its branches in `ui/cards/`.
- Add a test that decodes older JSON, as in `OptionsTest` and `LookAndSetupTest`.

**Privacy promises are published** in `README.md`, `play/privacy-policy.md` and the Play declarations in `play/README.md`. If a change sends new data anywhere, adds a permission or a network host, or alters what the accessibility service does, raise it with the user first and update those files. In particular, keep `canRetrieveWindowContent="false"` in `res/xml/guard_service.xml`, and keep weather coordinates rounded.

**Focus and app lock must not trap people.** Recents, permission prompts and sharing have to stay usable during focus.

**Compose stays at BOM 2026.09.00** because later versions need SDK platform 37.1. Versions live in `gradle/libs.versions.toml`.

## Conventions

- The Kotlin code has no comments. Use clear names instead.
- User-facing text is written inline in Kotlin, in plain British English ("colour", "centre", "favourites"). `strings.xml` only holds text the manifest and services need.
- Keep logic in pure functions that JVM tests can call. Tests are JUnit 4 in `app/src/test`, with names that describe the behaviour, such as `appMissingDuringUpdateKeepsItsPlace`.
- Prefer the platform and the existing dependencies. Networking is plain `HttpURLConnection`.

## Releases

Maintainers only, and only when asked. Bump `versionCode` and `versionName` in `app/build.gradle.kts` and update `play/listing/release-notes.txt`. `:app:assembleGithub` builds the GitHub APK and `:app:bundleRelease` the Play bundle. Without the signing file described in `README.md` they build unsigned.
