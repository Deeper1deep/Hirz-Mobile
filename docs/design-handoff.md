# Hirz — handoff for Claude

This document describes **what the app must do**. It deliberately says nothing
about how it should look: colours, layout, typography, motion, iconography and
the launcher icon are entirely Claude's decision.

Repository: https://github.com/Deeper1deep/Hirz-Mobile
Package: `com.deeper.hirz` · minSdk 26 · target 35 · Kotlin + Jetpack Compose · GPL-3.0

## 1. The product

Hirz (حِرز) is an Arabic-first Android app lock. It protects chosen apps behind a
code, and steps aside on a trusted network, at a trusted place, or during hours
the user allows. Offline, no ads, no accounts, no tracking.

Arabic is the primary language: the app ships `values-ar` as the default
experience and `values/` for English. Layouts must be true RTL, not mirrored
English, and the app must read correctly in both directions.

## 2. What the app does — the behaviour that must survive any redesign

1. **Choose apps to lock.** Every launchable app on the device, with its real
   label and icon, searchable, one switch each. A separate add flow selects
   several at once and protects them in one action.
2. **Lock an app when it opens.** An accessibility service sees which window
   came to the front (window-state events only, never screen content). If that
   app is locked, a lock screen is drawn over it.
3. **Unlock with a code or a fingerprint.** Four-digit code, stored as
   PBKDF2-SHA256 with a per-install salt. Five free attempts, then a lockout of
   30 seconds doubling to five minutes. A correct unlock opens that app for a
   configurable grace period (15 s to 5 min).
4. **Never leak the locked app.** Back leaves the lock to the home screen, never
   to the protected app. The app switcher must not reveal it. If another locked
   app comes to the front, the lock follows it.
5. **Auto unlock.** On a trusted Wi-Fi network (SSID), at a saved place (only
   while the location fix is under two minutes old and accurate to 200 m), or
   inside a time window (per app, with days of the week, including windows that
   cross midnight).
6. **Notification privacy.** A notification from a locked app is replaced by a
   content-free one that carries the app's name and nothing else, so nothing is
   lost and nothing leaks.
7. **Hidden access.** The launcher entry can be switched off; the ways back in
   are the dial code `*#*#4479#*#*` and Hirz's own status notification.
8. **Permissions, honestly.** Accessibility, notification access, location,
   battery exemption, device admin. Each shows its real state, read again when
   the user returns from system settings, and never shows "granted" before the
   system confirms it.
9. **Activity log.** Unlocks, refused attempts, auto-locks and hidden
   notifications, with time and app, stored on the device only.
10. **Update check.** The only network call: ask the release repository for the
    newest version and offer the download link. Nothing about the user is sent.
11. **Onboarding.** First run sets the code, then walks the permissions.

## 3. What is already built and must keep working

The engine is done and tested. A redesign replaces the UI layer, not this:

| File | Responsibility |
| --- | --- |
| `data/HirzStore.kt` | All state in one JSON document in private preferences: locked apps, salted code hash, grace period, privacy switches, trusted networks, places, windows, activity log. Rate limiting lives here. |
| `data/AppRepository.kt` | Lists launchable apps with real labels and icons. |
| `lock/LockGuard.kt` | Which apps are unlocked and until when. |
| `lock/Trust.kt` | Trusted network, fresh trusted place, time windows. |
| `lock/LockActivity.kt` | The lock screen host: code pad, fingerprint, dead mode, back behaviour, retargeting. |
| `service/HirzAccessibilityService.kt` | Watches the foreground package and raises the lock. |
| `service/HirzNotificationService.kt` | Replaces a locked app's notification. |
| `system/SystemAccess.kt` | Real permission state and the intents that open each system page. |
| `system/HirzNotifier.kt` | The status notification and the content-free notice. |
| `system/IconHider.kt` | Switches the launcher alias on and off. |
| `system/UpdateChecker.kt` | The release check and version comparison. |

Constraints that are functional, not visual:

- No network except the update check.
- No analytics, no crash reporting, no accounts, no ads.
- The code is never stored in clear and never leaves the device.
- Device admin is a deterrent only; the app must not claim it blocks uninstall
  or force-stop, because Android does not allow that without device owner or root.

## 4. What is Claude's

Everything a person sees and touches:

- The visual design for every screen the app needs, including any screen this
  document does not name, and the transitions between them.
- The design system: colour, type, spacing, shape, elevation, motion, iconography.
- The launcher icon and the adaptive icon set (foreground, background,
  monochrome), plus any in-app mark.
- Arabic typography and RTL behaviour, and the English experience.
- Empty states, loading states, error states, confirmation dialogs, and the
  wording of everything on screen (Arabic first, then English).

Existing screens are a starting point for behaviour only. Replace them freely.
`ui/theme/`, `ui/components/` and `ui/screens/` are yours.

## 5. How to verify

```bash
./gradlew assembleDebug                 # builds the APK
./gradlew lintDebug testDebugUnitTest    # lint and the unit tests
./gradlew recordRoborazziDebug           # renders the Compose screens to PNG
```

Renders land in `app/build/screenshots/`. CI runs all of it on every push:
`.github/workflows/ci.yml`. Releases are built by `.github/workflows/release.yml`
and are only published when triggered by hand.

Tests that must keep passing, because they guard security behaviour rather than
appearance: `HirzLogicTest`, `LockActivityTest`, `UpdateCheckerTest`.
