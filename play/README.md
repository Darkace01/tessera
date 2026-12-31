# Play Store listing

| File | Use |
| --- | --- |
| `listing/` | Title, short and full description, release notes |
| `images/icon-512.png` | App icon |
| `images/feature-1024x500.png` | Feature graphic |
| `images/phone`, `tablet-7`, `tablet-10` | Screenshots, in order |
| `privacy-policy.md` | Host at a public address and link it in Play Console |

Upload the bundle from `./gradlew :app:bundleRelease`. GitHub releases after 0.10.0 only carry the Tessera Test APK. Category: Personalisation.

## Before submitting

1. Settle the name. "Tessera" is a working title and hasn't been checked for trademarks.
2. Add a contact email to the privacy policy and host it publicly.
3. Get a commercial Open-Meteo plan, or another weather source, if the app will earn money. The free service is for non-commercial use.
4. Record a short video of the guard service for the accessibility declaration.
5. New personal developer accounts must run a closed test before going public. Play Console shows the current rules.

## Accessibility declaration

> Tessera is not an accessibility tool. It uses AccessibilityService, only if the user turns it on, to (1) detect which app comes to the foreground so that app locks, daily limits, pauses before opening and focus set by the user also apply to apps opened outside the launcher, (2) lock the screen on a double tap and (3) open the notification shade on a swipe. It handles window change events only, has `canRetrieveWindowContent` set to false, and stores and sends nothing from the service.

## Data safety draft

Check these against the current form.

| Question | Answer |
| --- | --- |
| Collects or shares data | Yes, approximate location only |
| Approximate location | Sent to Open-Meteo for the weather. App functionality, optional, encrypted in transit |
| Messages, contacts, calendar, app activity | Processed on the device only, so not collected |
| Account or data deletion | No accounts. Uninstalling deletes the data |
