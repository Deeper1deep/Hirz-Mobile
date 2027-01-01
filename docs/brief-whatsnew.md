Feature brief: What's New (ما الجديد)

Goal: Add an offline What's New screen that automatically appears once after each app update and remains accessible manually. No server, account, network request, or dependency on the existing Updates screen.

1. Entry point and automatic display

Automatically show What's New on the first eligible launch when BuildConfig.VERSION_NAME differs from the last seen version.

Add a row under About, named What's New / ما الجديد.

Show the automatic screen only after successful authentication and completion of onboarding.

Never display it over the lock screen, during authentication, or during onboarding.

It is informational only: users can dismiss it and continue using the app normally.

Do not modify the existing updates route or its network functionality.

Check: A new version triggers the screen after authentication. Opening About manually always allows access without triggering another automatic display.

2. Once-per-version tracking

Add to AppPrefs:

Key: whats_new_seen_version

Type: String

Default: empty string.

Store the installed BuildConfig.VERSION_NAME when the user dismisses the automatic screen.

Rules:

Mark seen on explicit dismissal, not on first display.

Back navigation counts as dismissal and marks the version seen.

Reopening manually does not change the seen version.

Never show the same version automatically twice.

Downgrade: if the installed version differs from the stored version, show its bundled entry. This allows a version previously seen before an upgrade to appear again after a downgrade.

Reinstall: SharedPreferences are normally removed, so the app behaves like a fresh install.

Check: Repeated launches after dismissal never trigger the same version again.

3. Offline changelog storage

Use a bundled Kotlin data list rather than an asset.

Suggested structure:

Kotlin
data class WhatsNewEntry(
    val version: String,
    val date: String,
    val lineResIds: List<Int>
)

Maintain a single list:

Kotlin
val whatsNewEntries = listOf(
    WhatsNewEntry(
        version = "0.1.8",
        date = "2026-12-31",
        lineResIds = listOf(
            R.string.whats_new_018_1
        )
    )
)

Rules:

Newest version first.

One entry per version.

All changelog lines reference Android string resources.

Never fetch changelog data from the internet.

Missing entries must not be fabricated.

Naming convention:

whats_new_{version_without_dots}_{line_number}

Example: whats_new_018_1

Check: Airplane mode does not affect the screen, and both languages resolve from local resources.

4. Fresh installation

Show no automatic What's New screen on a fresh install.

Reason: There is no previous version to update from, and inventing historical changes would be misleading.

The manual What's New screen remains accessible, showing the currently bundled entries.

Check: Empty whats_new_seen_version on a fresh install does not trigger an automatic welcome or historical changelog.

5. Screen design and behaviour

Route: whats_new.

Use the existing design system and docs/design-brief.md.

Layout:

HirzPage as the page container.

Title: What's New / ما الجديد.

Entries displayed newest first.

Each entry shows:

Version name.

Release date.

Changelog lines.

Newest entry expanded by default.

Older entries collapsed by default, expandable by tapping their header.

Use HirzCard for entries and existing spacing, colors and typography.

Each changelog line should be short, concrete and describe an actual change.

Dismissal:

A bottom button labelled Done / تم.

Pressing it marks the current version seen for automatic display and returns to the previous route.

System Back performs the same dismissal and marking.

Manual navigation Back returns normally without modifying the seen version.

Direction:

Arabic: RTL, including alignment and entry content.

English: LTR.

Respect the current app language immediately, without requiring a restart.

Check: The screen follows the existing design system, expands and collapses entries correctly, and works with both RTL and LTR layouts.

6. Copy and string resources

Add the following strings.

English — values/strings.xml

XML
<string name="whats_new_title">What's New</string>
<string name="whats_new_done">Done</string>
<string name="whats_new_row">What's New</string>
<string name="whats_new_empty">No updates to show yet</string>
<string name="whats_new_018_1">Added the What's New screen to show changes included in app updates.</string>

Arabic — values-ar/strings.xml

XML
<string name="whats_new_title">ما الجديد</string>
<string name="whats_new_done">تم</string>
<string name="whats_new_row">ما الجديد</string>
<string name="whats_new_empty">مفيش تحديثات لعرضها حاليا</string>
<string name="whats_new_018_1">إضافة شاشة ما الجديد لعرض التغييرات مع تحديثات التطبيق</string>

Current version entry:

Version: 0.1.8

Date: 2026-12-31

Arabic line: إضافة شاشة ما الجديد لعرض التغييرات مع تحديثات التطبيق

Do not invent older changelog entries for releases predating this feature.

Check: Every string appears in the correct language, and switching languages updates the screen without changing stored version state.

7. Acceptance checklist
Automatic display occurs only after authentication and onboarding.
No display over the lock screen or during onboarding.
Installed version differs from whats_new_seen_version → automatic display eligible.
Installed version equals whats_new_seen_version → no automatic display.
Dismissal stores the installed version.
Back navigation marks the automatic display as seen.
Manual access from About works regardless of seen version.
Manual access does not modify seen-version state.
Fresh install shows no automatic What's New screen.
Downgrade to a different version makes that version eligible again.
Reinstall behaves as a fresh install.
Changelog works completely offline.
Existing Updates screen remains unchanged.
Only bundled, real changelog entries are displayed.
Arabic RTL and English LTR render correctly.
Language switching updates all screen strings immediately.
Tests cover the automatic-display decision for matching, differing and empty version values.
Tests cover repeated launches, dismissal, manual access, downgrade and fresh installation.

Implementation constraint: Keep the feature independent of the existing network-based Updates screen. The changelog must always come from the installed APK.


---

## Appendix — what the first entry should say (added by the agent, not ChatGPT)

The entry ChatGPT drafted above only announces the screen itself. A What's New screen whose first entry is about the screen is not worth opening. The first real entry should carry the user-facing changes of the build that ships it, one short line each, in the app's own voice. From the change briefs written for this batch, the candidate lines are:

- «إشعارات التطبيقات المقفلة بقت تتخفي من غير إشعار من حِرز.»
- «خيار «فوري» في «القفل من جديد بعد»: يتقفل أول ما تسيب التطبيق.»
- «التطبيقات المقفلة محمية وهي مفتوحة في نافذة عائمة أو تقسيم الشاشة.»
- «بصمة الإصبع تفتح شاشة تثبيت التطبيقات، والرمز موجود لو البصمة مش متاحة.»
- «ما الجديد: شاشة تعرض تغييرات كل إصدار، من غير إنترنت.»

English equivalents:

- Locked apps' notifications are now hidden without Hirz posting a notification of its own.
- An "Immediately" option in the relock delay: the code is asked for as soon as you leave the app.
- Locked apps stay protected when they are open in a pop-up or split screen.
- The fingerprint now opens the app installer, with the code there when the fingerprint is not available.
- What's New: a screen that shows what changed in each release, with no internet.

Rules for these lines: only list what actually shipped in that build, checked against the commits before release; drop any line whose change did not land; never carry a line forward into a later version.
