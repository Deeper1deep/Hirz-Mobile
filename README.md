# Hirz · حِرز

An Arabic-first app lock for Android. Offline, no ads, no accounts.

**What it does that most app lockers don't:**

1. **Hidden launcher icon** — the launcher entry is an alias that can be switched off. With it off, the way back in is the dial code `*#*#4479#*#*` or Hirz's own status notification.
2. **Auto-unlock by Wi-Fi or place** — no code on a network you trust or at a place you save. A place only counts while the location fix is fresh (two minutes) and reasonably accurate, so leaving the place closes the door again.
3. **Notification privacy** — a notification from a locked app is cancelled and replaced by a notice carrying the app's name and nothing else, so content never shows and the alert is not silently lost.
4. **Time windows** — the lock steps aside only during the hours you add, per app, including windows that cross midnight.
5. **Bypass protection** — the code is stored as PBKDF2-SHA256 with a per-install salt, wrong codes are rate limited (five free tries, then a 30-second lockout that doubles up to five minutes), the back button and the app switcher cannot reveal a locked app, and the lock screen asks again when another locked app comes to the front.

Honest limits: device admin makes a quick uninstall harder, but it does not stop a force-stop or an uninstall on a normal Android phone, and Hirz does not claim to. Blocking those needs device-owner provisioning or root.

Everything else works with no network. The only network use in the app is checking this project's release repo for an update and downloading it.

- Package: `com.deeper.hirz`
- Android 8.0+ (minSdk 26), target Android 15
- Kotlin + Jetpack Compose, GPL-3.0

## How the lock works

- `HirzAccessibilityService` watches which package came to the front. It reads the screen only while the launcher or SystemUI is in front, to find the cards of locked apps on the Recents screen and cover them. Nothing from inside an app is read, and nothing is sent anywhere.
- If that package is locked, and no trusted network, fresh trusted place or time window applies, `LockActivity` is drawn over it.
- A correct code or a fingerprint unlocks that app for the auto-lock period (15 s to 5 min, configurable).
- `HirzNotificationService` replaces a locked app's notification with a content-free one.
- `HirzStore` keeps everything in one JSON document in private preferences. No database, no network.

## Interface

- Arabic by default with full right-to-left layout; English and "follow the phone" in Settings. Western digits in both.
- Light, dark, or follow the system. IBM Plex Sans Arabic (SIL OFL, see `LICENSES`).
- Four tabs: Home, Apps, Security, Settings. Onboarding asks for one permission per step and reads its real state.
- Opening Hirz itself needs the code (or a fingerprint, where one is enrolled), and it locks again whenever it leaves the screen.
- An optional recovery code resets a forgotten code. Only its hash is stored.

Updates download inside the app and are offered to Android's installer only after the SHA-256 and the signing certificate both match.

## Building

```bash
./gradlew assembleDebug
```

Release builds are signed on CI from repository secrets; see `.github/workflows/release.yml`.

## Tests

```bash
./gradlew testDebugUnitTest          # logic, persistence, rate limit, lock screen
./gradlew recordRoborazziDebug       # renders the Compose screens to PNG
```

## Where the work is described

- Spec: issue #1
- CI and signing: issue #2
