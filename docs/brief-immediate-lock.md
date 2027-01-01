# Change Brief — Immediate Auto-Lock Option

Written by ChatGPT in the Hirz تطبيقات project, against work/combined.

Scope: Add immediate locking as an option in Settings → Security. Preserve all existing grace-period options and the 60-second default.

## 1. Add the immediate option

Add 0 to the front of graceOptions:

listOf(0, 15, 30, 60, 120, 300)

Display zero as «فوري» in Arabic and "Immediately" in English, never as "0 seconds".

When selected, the settings row subtitle reads «فوري» / "Immediately".

Keep the other five choices and the existing 60-second default.

Continue persisting the value as autoLockSeconds. Existing saved values remain valid and readable without migration.

Rule: Zero is a supported choice, not a new default.

## 2. Define what immediate locking means

When autoLockSeconds == 0, lock as soon as the user leaves the protected app for another app or the launcher.

Leaving includes:

- Another app becoming the foreground app.
- Returning to the Home screen.
- Opening Recents; the protected app is no longer the active foreground app.

Do not count these as leaving:

- Windows, activities, or overlays belonging to the protected app itself.
- Recognised system detours defined in section 3.
- Hirz's own lock and cover activities.

When the user returns to the protected app after a real departure, require authentication immediately. Do not start another grace countdown or allow a short delay before showing the lock.

Rule: Immediate means lock on the next return after a genuine departure, not lock because an unrelated system UI temporarily appeared.

## 3. Suspend grace during system detours

System UI opened as part of the protected app's current task must not count as leaving. This applies to:

- Android photo picker.
- Runtime permission dialogs.
- Android share sheet.
- System Settings screens explicitly launched by Hirz as part of the protected app's flow.

Detection rule: Recognise a detour only when its system package/window is on an explicit, narrowly scoped allowlist and it is associated with a currently active protected-app flow. Do not treat every system-owned window or every Settings screen as a detour.

While a recognised detour is foregrounded, suspend the grace timer; do not let it expire.

On return to the same protected app, resume the remaining grace. For zero grace, return without a lock.

If the user moves from the picker or other detour into a different app, that is a genuine departure: end the detour and lock the original protected app on return.

Bound every detour suspension to a maximum of 2 minutes. If it exceeds that limit, expire the grace and require authentication on return. A new detour must not reset the overall suspension budget for the same unlock session.

Rule: A detour pauses grace; it does not grant indefinite access or turn a real app switch into a detour.

## 4. Screen-off always ends grace

Preserve the existing ACTION_SCREEN_OFF behaviour: Session.lock(), Guest.end(), and LockGuard.lockAll().

No grace period survives screen-off, including zero grace.

A system detour being foregrounded when the screen turns off does not preserve or restore grace.

After screen-on, returning to a protected app requires authentication unless an independent trusted-place or other existing bypass condition applies.

Rule: Screen-off clears all unlock grace and detour suspension state.

## 5. Trusted places take precedence independently

Keep trust evaluation separate from grace. Trust.shouldBypass remains an independent condition checked before requesting the lock; zero grace must neither disable nor override a valid trusted-place bypass.

Leave trusted-place verification exactly as it is today, and do not tighten it as part of this change: a fix that is precise, not mocked, no older than 2 minutes, and accurate to within 200 metres. Indoors a fresh fix often does not arrive quickly, and a stricter rule would start asking for the code at home, which the owner would read as the trusted place having stopped working.

While the trusted-place check is resolving at zero grace, keep the protected app covered by Hirz's existing cover/loading state. Do not briefly show the lock and then dismiss it.

If the check confirms the user is inside a trusted place assigned to that app, allow access without showing the lock.

If the fix is missing, stale, inaccurate or mocked, fail closed and show the lock.

A late location result must not dismiss a lock screen that is already displayed.

Rule: A trusted-place bypass remains valid at zero grace and is judged by exactly the same fix rules as today. Nothing about trusted places gets stricter in this change.

## 6. Strings and acceptance checklist

Arabic resources (values-ar/strings.xml)

- Add grace_immediate = «فوري».
- Use grace_immediate for the selected row subtitle when the saved value is zero.
- Keep existing grace title and other duration labels.

English resources (values/strings.xml)

- Add grace_immediate = Immediately.
- Use it for the selected row subtitle when the saved value is zero.

Acceptance checklist

- Zero appears first and is labelled «فوري» / "Immediately".
- Existing options 15, 30, 60, 120, and 300 seconds remain unchanged.
- The default remains 60 seconds; existing persisted values load correctly.
- With zero grace, switching to another app, Home, or Recents causes authentication on return without a delay.
- Protected-app windows, Hirz lock/cover activities, and recognised system detours do not count as leaving.
- Photo picker, permission dialogs, share sheet, and Hirz-launched Settings flows are recognised only through the scoped allowlist and active-flow association.
- Returning from a valid detour resumes grace; zero grace does not cause a false lock on return.
- Moving from a detour into a different app ends the detour and requires authentication on return.
- Detour suspension is capped at two minutes per unlock session and cannot be extended by opening another detour.
- Screen-off clears grace and detour state, including when a detour is foregrounded.
- A confirmed trusted-place fix bypasses the lock even with zero grace.
- While the trusted-place check resolves, the app remains covered and no lock screen flashes.
- Missing, stale, inaccurate or mocked fixes show the lock; a late result cannot dismiss a displayed lock.
- Unit tests cover grace decisions for zero and each existing duration, genuine departures, returns, and screen-off.
- Unit tests cover detour recognition, active-flow association, suspension/resumption, maximum suspension, switching to another app, and screen-off during a detour.
- Unit tests verify trusted-place bypass remains independent of zero grace, uses today's fix rules unchanged, and that a failed fix fails closed.
