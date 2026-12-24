# Hirz · حِرز

An Arabic-first app lock for Android. Offline, no ads, no accounts.

**The five things it does that most app lockers don't:**

1. **Hidden launcher icon** — no icon in the launcher; open it with `*#*#4479#*#*` or from its notification.
2. **Auto-unlock by Wi-Fi or place** — no PIN on your home network or at a place you save.
3. **Notification privacy** — notifications from locked apps show a redacted summary until you unlock.
4. **Time windows** — an app opens only during the hours you choose.
5. **Bypass protection** — device admin plus a settings guard that resists uninstall and force-stop.

Everything else works with no network. The only network call in the app is the update check against this project's release repo.

- Package: `com.deeper.hirz`
- Android 8.0+ (minSdk 26), target Android 15
- Kotlin + Jetpack Compose, GPL-3.0

## Building

```bash
./gradlew assembleDebug
```

Release builds are signed on CI from repository secrets; see `.github/workflows/release.yml`.

## Where the work is described

- Spec: issue #1
- CI and signing: issue #2

## Status

Skeleton: design system, navigation, four screens, Arabic and English strings. The lock engine, permission onboarding and the five features land milestone by milestone.
