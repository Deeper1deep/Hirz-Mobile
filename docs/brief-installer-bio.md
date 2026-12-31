Change brief: Reliable biometric authentication for protected system pages

Goal: Allow fingerprint authentication when Hirz protects the Android installer, without weakening or removing the installer protection.

1. Installer authentication

Treat the package installer like the normal lock screen: request BIOMETRIC_STRONG first, with PIN always available as fallback.

Do not use device-credential fallback inside the biometric prompt.

Successful authentication grants the same protected-page unlock as PIN.

Installing an app must remain impossible without Hirz authentication.

Check: A protected installation can proceed using fingerprint or PIN; dismissing or bypassing Hirz cannot proceed.

2. Reliable prompt lifecycle

The AccessibilityService owns detection of protected-page entry and initiates the lock flow. LockActivity / VerifyPin owns biometric presentation.

Handle the installer taking focus immediately after launch. Keep the authentication activity/prompt alive or re-present it when focus returns, without allowing installer content to become readable or actionable.

Prevent duplicate launches and concurrent biometric prompts. Use a single active authentication session, with guarded re-entry.

Apply all existing biometric eligibility rules:

biometricEnabled must be enabled.

Decoy.fingerprintAllowed() must allow it; the corner gesture must disable fingerprint for that unlock.

Duress mode must disable biometric authentication.

Face-down state must disable biometric authentication.

On biometric failure, cancellation, or unavailability, keep PIN immediately usable.

Do not automatically restart a failed or cancelled biometric prompt in a loop. Require an explicit retry or a new eligible authentication session.

Check: Test installer focus changes, repeated accessibility events, failed scans, cancellation, unavailable hardware, kill-switch disabled, corner gesture, duress mode, and face-down state. No duplicate prompts, loops, or unprotected installer exposure.

3. Consistent protected-page behaviour

Apply the same biometric-first authentication policy to all HirzState.PROTECTED pages, not just the installer:

com.android.settings

com.android.packageinstaller

com.google.android.packageinstaller

com.android.permissioncontroller

com.google.android.permissioncontroller

The app's own HirzNavHost.Gate must follow the same biometric eligibility and PIN fallback rules.

Keep the same authentication-session and prompt-lifecycle safeguards across these entry points. Do not create a separate installer-only authentication implementation.

Check: Fingerprint and PIN work consistently across every protected system page and the app's own settings gate.

4. Explicitly preserve PIN-only verifications

Keep these three operations PIN-only, with biometric = false:

Operation

	

Ruling

	

Reason




Change lock code (LockCodeScreen)

	

PIN only

	

Requires knowledge of the existing credential, not merely proof of presence.




Create recovery code (RecoveryScreen)

	

PIN only

	

Recovery credentials affect the ability to reset or regain access to the lock.




Prove real code before setting duress code

	

PIN only

	

Duress configuration changes a security-critical credential and must prove knowledge of the real code.

Do not globally change verification defaults or enable biometrics for every VerifyPin caller.

Check: Unit tests verify these three flows explicitly pass biometric = false, while ordinary lock and protected-page verification allow biometrics when eligible.

5. Arabic strings

If prompt copy changes, add/update Arabic translations:

Prompt subtitle: استخدم بصمة الإصبع لفتح التطبيق، أو أدخل رمز القفل.

Explanatory settings line: يمكن استخدام بصمة الإصبع لفتح صفحات النظام المحمية، مثل تثبيت التطبيقات.

Keep translations aligned with the actual biometric eligibility and fallback behaviour.

Check: Arabic resources exist, render correctly, and do not imply fingerprint is always available when the kill switch or other eligibility rules disable it.

Acceptance checklist
Installer requires successful Hirz authentication before installation.
BIOMETRIC_STRONG is requested first; PIN remains available.
No device-credential fallback.
Installer focus changes cannot dismiss protection or expose content.
Only one authentication session and biometric prompt can be active.
Kill switch, corner gesture, duress and face-down restrictions are respected.
Failure, cancellation and unavailable biometrics leave PIN usable without retry loops.
All protected system pages and the app settings gate behave consistently.
The three designated security-sensitive operations remain PIN-only.
Automated tests cover eligibility, lifecycle, duplicate prevention, fallback, and all three PIN-only callers.
Arabic strings are updated wherever prompt copy changes.

Implementation constraint: Fix the authentication lifecycle and entry-point coordination, not the protection classification. Do not remove installer packages from HirzState.PROTECTED or weaken isLocked().

