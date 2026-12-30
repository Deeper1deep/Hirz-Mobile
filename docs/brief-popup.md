# Change brief: Secure locked apps in pop-up and multi-window modes

Problem: A locked app can currently display its contents without authentication when opened in Samsung One UI Pop-up View or another Android multi-window mode. The existing full-screen accessibility cover is insufficient because it does not track individual windows.

Goal: Every visible window belonging to a locked app must be protected, regardless of its size, position, window mode, or foreground status. Fail closed whenever protection cannot be guaranteed.

1. Detect all visible windows

Replace foreground-package-only detection as the security decision source.

Listen to TYPE_WINDOWS_CHANGED in HirzAccessibilityService, in addition to TYPE_WINDOW_STATE_CHANGED.

Query AccessibilityService.getWindows() and inspect each window's:

type

root.packageName

boundsInScreen

visibility and availability.

Handle TYPE_WINDOW_STATE_CHANGED as an additional fast path, not the sole trigger.

Re-evaluate windows when they are created, removed, resized, repositioned, or reordered.

Do not inspect screenshots, view text, or screen contents. Window metadata only.

Check: An already-open locked window must trigger protection when another app is foreground and the locked window is only resized or moved.

2. Use per-window covers

Use a cover positioned over each locked window using AccessibilityWindowInfo.getBoundsInScreen().

Update its position and dimensions whenever window bounds change.

Keep the cover synchronized during dragging and resizing.

Do not use a full-screen cover merely because one locked app occupies half the display.

In split-screen, cover only the locked half. The unlocked half remains usable.

Use a full-screen cover only when the locked app is the only visible application and a correctly positioned window cover cannot be maintained.

Check: A locked app in the left split-screen pane is covered without obscuring the unlocked right pane.

3. Protect background pop-up windows

A locked pop-up must not escape protection because another application is foreground.

Evaluate all visible windows, not just the package reported by the latest event.

Never remove a locked window's cover merely because an unlocked package comes to the foreground.

Do not start multiple authentication activities for repeated events.

Track authentication per locked package/window.

If a locked window becomes visible without a successfully placed cover, fail closed.

Check: Open a locked app in Pop-up View, switch focus to an unlocked app, and verify that the locked pop-up remains covered and its authentication screen cannot be bypassed.

4. Define behavior for each window mode

Use the following policy:

Mode

	

Required behavior




Freeform

	

Cover the individual window. If reliable placement fails, send the device HOME.




Split-screen

	

Cover only the locked pane. If placement fails, send HOME.




PiP

	

Do not allow an unprotected PiP window. Cover it if supported; otherwise send HOME.




One UI Pop-up View

	

Cover the individual pop-up. If placement fails, send HOME.

Additional rules:

Never allow a locked app to remain visible while waiting for a cover.

If two locked apps are visible, cover both windows and require authentication for each independently.

Do not let authentication for one app implicitly unlock another.

If multiple covers cannot be maintained simultaneously, fail closed by sending HOME.

Decision: Prefer per-window protection where it can be verified. Do not unconditionally disable all multi-window functionality, but never sacrifice security to preserve it.

5. Authentication and user experience

When a locked pop-up is opened:

Immediately place an opaque cover over the entire pop-up.

Display the existing Hirz lock UI on that cover, including the PIN/code entry.

Keep the unlocked application behind the pop-up usable.

Tapping or dragging the covered region must not expose the underlying application.

The cover must remain synchronized with the pop-up's bounds.

After correct authentication:

Remove the cover for that authenticated app only.

Preserve the original window mode and position if Android still maintains the original task/window.

If Android has destroyed or reparented the original window, allow the app to reopen normally, without promising restoration of its exact previous position.

Check: Unlocking a pop-up reveals the app in its existing pop-up window rather than unnecessarily forcing it full screen.

6. Android and One UI limitations

Be explicit about the limits of accessibility overlays.

TYPE_ACCESSIBILITY_OVERLAY does not provide a universal guarantee that an overlay can be positioned above every system-managed window.

Window metadata can be unavailable, stale, or incomplete depending on the application, Android version, and OEM implementation.

PiP and system-managed surfaces may have different layering and interaction behavior.

Accessibility window bounds are not a guarantee of perfect synchronization during every animation or transition.

Some system windows may not expose their underlying application package.

Required fallback: If a locked window cannot be identified reliably, its bounds cannot be trusted, or its cover cannot be confirmed, invoke GLOBAL_ACTION_HOME rather than leave potentially sensitive content exposed.

Do not claim that all Samsung or Android window modes are secured until verified on actual devices.

7. Arabic UI strings

Reuse the existing lock UI. No new screen is necessary.

If a fallback explanation is needed, add:

Purpose

	

Arabic




Window protection unavailable

	

تعذّر تأمين نافذة التطبيق




Security fallback

	

تم إغلاق الشاشة لحماية التطبيق




Retry instruction

	

افتح التطبيق مرة أخرى وأدخل رمز القفل

Acceptance checklist
TYPE_WINDOWS_CHANGED triggers window re-evaluation.
getWindows() is used to identify all relevant visible windows.
Window decisions use type, package and screen bounds.
No screen-content inspection is introduced.
Existing locked windows are detected after resize, repositioning and reordering.
Freeform windows receive correctly positioned covers.
Split-screen covers only locked panes.
One UI Pop-up View is protected even when another app has foreground focus.
PiP is protected or fails closed.
Unlocked foreground applications are never accidentally covered.
Multiple locked windows receive independent protection.
Repeated accessibility events do not launch duplicate lock activities.
Cover position follows window movement and resizing.
Failed or uncertain cover placement invokes HOME.
Successful authentication preserves the original window mode when Android permits it.
Existing full-screen locking, grace periods, trusted-device bypass, guest checks and crash protection remain intact.
Required unit tests: window decision function

Implement a pure decision function that accepts a list of window metadata records (type, packageName, bounds, visibility) and the configured locked-package set.

Test at minimum:

Scenario

	

Expected decision




Unlocked full-screen app

	

No cover




Locked full-screen app

	

Full-screen protection




Locked freeform window

	

Per-window cover




Locked split-screen pane + unlocked pane

	

Cover locked pane only




Locked pop-up + unlocked foreground app

	

Cover pop-up




Locked PiP window

	

Cover or fail closed




Locked window resized

	

Update cover bounds




Locked window repositioned

	

Update cover bounds




Two locked visible windows

	

Two independent covers




Invisible locked window

	

No cover




Missing package or invalid bounds

	

Fail closed when protection cannot be established




Unknown window type

	

Fail closed if it could expose a locked app




No visible locked windows

	

Remove obsolete covers

Important: Unit tests must verify both the decision and the resulting cover targets/bounds. Add instrumentation tests on the Samsung SM-A356E running One UI, particularly for Pop-up View and split-screen.

Definition of done: No locked application's content can become readable through freeform, split-screen, PiP, or Pop-up View without successful authentication, including when its window already exists in the background.

