Hirz — Unified Engineering Brief

One build · Five sections · Implement in order

Use the current working branch as the implementation source. docs/design-brief.md on design/brief is the design authority. Do not split this work into separate releases.

1. Security

Scope: Trusted Wi-Fi identity, mock-location rejection, fresh trusted-place verification, and per-app trust rules.

Security rule: Every trust condition must fail closed. If Hirz cannot verify a condition, it must not bypass the lock.

1.1 Trusted Wi-Fi: verify BSSID and security type

Replace SSID-only trust with a saved network identity containing:

SSID.

One or more trusted BSSIDs.

The security type associated with each BSSID.

The apps allowed to bypass on that network.

An SSID alone must never authorise bypass.

Data model

Replace Set<String> with:

data class TrustedWifi(
    val ssid: String,
    val accessPoints: List<TrustedAccessPoint>,
    val packageNames: Set<String>
)

data class TrustedAccessPoint(
    val bssid: String,
    val securityType: Int
)

Use Android's WifiInfo security-type constants where available. Persist the numeric platform value, not a translated display label.

Normalise SSIDs consistently by removing surrounding quotes. Normalise BSSIDs to lowercase before comparison.

Identity verification rules

A connected network is trusted only when all three conditions match:

The normalised connected SSID matches the saved SSID.

The connected BSSID exactly matches one of that SSID's saved access points.

The connected security type exactly matches the saved security type for that BSSID.

Unknown values never match. Do not substitute SSID-only matching when BSSID or security type is unavailable.

Android API handling
Platform	BSSID	Security type
API 26–30	Read WifiInfo.bssid when permitted	Match a scan result by BSSID and read its capabilities
API 31–32	Read WifiInfo.bssid	Use WifiInfo.getCurrentSecurityType()
API 33+	Read WifiInfo.bssid when permitted	Use WifiInfo.getCurrentSecurityType(); do not depend on scan results

Additional rules:

Require location permission for the relevant Wi-Fi identity information.

On API 33+, do not attempt a scan-result fallback: the current app does not hold NEARBY_WIFI_DEVICES.

On API 26–30, if no scan result matching the connected BSSID is available, security type is unknown and bypass is denied.

If the security type is unknown for any reason, bypass is denied.

Do not infer security type from SSID, router name, or previous connections.

BSSID changes and mesh networks

Android 10+ privacy behaviour and network configurations can make a previously observed identity unavailable or different. Mesh systems and repeaters can also expose multiple BSSIDs under one SSID.

Rules:

A new BSSID is not trusted, even if its SSID and security type match an existing saved network.

Never automatically add a newly observed BSSID.

The user must explicitly re-trust the current access point.

Re-trusting adds the current BSSID/security pair to the existing SSID entry; it does not replace other saved access points.

If the security type changes, require re-trust.

If BSSID is unavailable, show the network as unverifiable.

One-step re-trust: In WifiScreen, show an action on the current-network card:

«توثيق نقطة الوصول الحالية»

Tapping it adds the current BSSID/security pair to the selected SSID's saved entry and retains its existing app selection. If the SSID does not exist, create the entry and continue to app selection.

Existing SSID-only migration

Do not silently preserve the weak SSID-only bypass.

For every existing SSID:

Create a TrustedWifi entry.

Set accessPoints = emptyList().

Set packageNames = emptySet().

Mark it as requiring verification, either through a derived state or an explicit migration flag.

Keep its SSID visible in the UI.

Do not bypass any app until the user re-trusts an access point and selects apps.

Display a clear “Needs verification” state.

1.2 Mock locations: reject explicitly

Keep the existing fixIsUsable mock check, but make mock rejection a mandatory condition in every trusted-place verification path.

Centralise the check in the location validation layer. Do not implement a second, weaker check in TrustScreens.

Required checks

A location fix is rejected if any of these conditions apply:

Location.isMock == true on API 31+.

Location.isFromMockProvider == true below API 31.

Fine location permission is missing.

Timestamp is in the future.

Fix age exceeds the configured maximum.

Accuracy exceeds the configured maximum.

Location coordinates are invalid.

Mock rejection must occur before distance calculation or trusted-place matching.

Do not fall back to NETWORK/GPS last-known locations after a mock fix is rejected.

User feedback

When the user tries to add a trusted place or refreshes location and the returned fix is identified as mocked, show:

«تعذّر التحقق من الموقع»

«اكتشف حِرز أن الموقع المقدم تجريبي أو غير حقيقي. لن يتم استخدامه لفتح التطبيقات تلقائيًا.»

Do not expose this message on every ordinary lock attempt. The lock screen simply remains locked.

Security limitation

This check rejects Android locations that identify themselves as mock. A rooted or instrumented device can potentially present a location that does not announce itself as mocked. Hirz must not claim that mock-location detection defeats a compromised device.

1.3 Trusted places: require a fresh precise fix

Remove last-known-location acceptance from trusted-place bypass decisions.

Use a new location request through the existing freshFix approach based on LocationManagerCompat.getCurrentLocation.

Exact verification constants
Requirement	Value
Required permission	ACCESS_FINE_LOCATION
Location request timeout	2,000ms
Maximum accepted fix age	10 seconds
Maximum horizontal accuracy	50 metres
Mock fix	Always rejected
Last-known fallback	Never
Cross-request location cache	None — 0 seconds

A fix must pass every condition:

A fresh location request returned a location.

The request completed within 2 seconds.

The fix timestamp is not in the future.

Its age is between 0 and 10 seconds inclusive.

Horizontal accuracy is 50m or better.

Fine location permission is still granted.

The fix is not marked as mock.

Coordinates are valid.

Only then calculate the distance to saved places and compare it with each place's radiusMeters.

Do not reuse a previous successful fix for another unlock decision. The current-location request result may be retained only for the lifetime of that individual evaluation.

Lock-screen behaviour

A location check must never hold the lock screen open waiting for GPS.

Start the fresh fix request asynchronously when evaluating trusted-place bypass.

Give the bypass evaluation a maximum 2-second budget.

If a valid fix arrives in time and matches an applicable place, bypass is allowed.

If no acceptable fix arrives within 2 seconds, show the lock screen normally.

Cancel the pending request when its evaluation times out or is no longer relevant.

A late location result must never dismiss an already displayed lock screen.

Do not block PIN entry, fingerprint authentication, or keypad interaction while a location request is pending.

The lock screen must behave as a normal secure fallback whenever location verification is pending, unavailable, or rejected.

Failure states
Condition	Result
Fine permission missing	No place bypass
Location services disabled	No place bypass
Request timeout	No place bypass
No fix returned	No place bypass
Fix older than 10 seconds	No place bypass
Accuracy worse than 50m	No place bypass
Mock fix	No place bypass
Valid fix outside all trusted radii	No place bypass
Valid fix inside an applicable trusted place	Place bypass allowed

For management screens, show the appropriate permission or location-status message. Do not show a generic success state when a fix was rejected.

1.4 Trust applies per app

Trusted Wi-Fi networks and trusted places must no longer bypass every locked app.

Each trusted entry has its own selected package-name set. The schedule rule remains per-app as it is today.

Data model
data class TrustedWifi(
    val ssid: String,
    val accessPoints: List<TrustedAccessPoint>,
    val packageNames: Set<String>
)

data class TrustedAccessPoint(
    val bssid: String,
    val securityType: Int
)

data class TrustedPlace(
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Float = 150f,
    val packageNames: Set<String> = emptySet()
)

TimeWindow remains unchanged:

data class TimeWindow(
    val packageName: String,
    val startMinute: Int,
    val endMinute: Int,
    val days: Set<DayOfWeek>
)

Do not add a global trusted-network or trusted-place bypass flag.

Migration

For existing TrustedPlace entries:

Preserve label, coordinates, and radius.

Set packageNames = emptySet().

Require the user to select apps before the place can bypass anything.

For existing SSID-only entries:

Preserve SSID for display.

Create an entry with no access points and no selected apps.

Require access-point re-verification and app selection.

Existing schedules remain unchanged.

Migration must be idempotent. Running it more than once must not duplicate entries or overwrite subsequent user changes.

Increment the state schema version and migrate the existing JSON blob safely. If migration fails, do not interpret old entries as trusted. Preserve recoverable data and fail closed.

App selection UI

Add an app-selection step to both WifiScreen and PlacesScreen.

Use one shared component:

TrustedAppsPicker

Open it after the user adds or edits a network/place.

The picker must:

Show installed launchable apps using the existing app repository.

Show the real app icon and app name.

Show a checkbox for each app.

Allow multiple selections.

Show a selected count.

Save package names, not display names.

Offer Select All Locked Apps as an explicit action.

Offer Save and Cancel actions.

Apps that are not currently locked:

Remain visible in the picker.

Show a muted status label: «غير محمي».

Their checkbox is disabled.

They cannot be selected until they are protected.

If an app is subsequently unprotected, it must stop receiving trust bypass immediately.

Do not silently select every currently locked app.

List-row behaviour

Wi-Fi list

Each saved network row shows:

SSID.

Number of trusted access points.

Number of selected apps.

Verification status.

Example Arabic status:

«نقطتا وصول · تطبيقان»

If verification is needed:

«تحتاج إعادة التوثيق»

Places list

Each place row shows:

Place label.

Radius.

Number of selected apps.

Example:

«نطاق ١٥٠ مترًا · تطبيقان»

If no apps are selected:

«لم يتم اختيار تطبيقات»

The row must not display an active/verified state when its app selection is empty.

Trust evaluation order

Update Trust.shouldBypass to use this order:

Confirm the package is currently protected. If not, this trust system is not applicable.

Check trusted Wi-Fi identity and security type. Bypass only if the connected network matches a verified saved access point and its packageNames contains the package.

If Wi-Fi did not authorise bypass, request a fresh precise location. Bypass only if a valid fix is inside a saved place whose packageNames contains the package.

If neither network nor place authorises bypass, evaluate the existing per-app schedule.

Otherwise require the lock.

Wi-Fi and place checks are independent OR conditions. A failure in one must not prevent a valid other condition or an applicable schedule from working.

The schedule remains per-app. Do not change its existing start/end/day matching semantics in this change.

Honest Wi-Fi rule copy

Replace the old SSID-only explanation with:

يتحقق حِرز من اسم الشبكة ونقطة الوصول ونوع الحماية. لا يكفي تشابه اسم الشبكة وحده، وقد تحتاج إلى توثيق نقاط وصول إضافية في الشبكات المتداخلة أو أجهزة التقوية.

Update the place description to:

يتحقق حِرز من موقع حديث ودقيق قبل الفتح التلقائي. إذا تعذّر التحقق، يظل التطبيق مقفلاً.

Arabic strings

Add or update the following in values-ar/strings.xml. Reuse existing resources where the name and meaning already match; do not create duplicate keys.

Wi-Fi — wifi_*

<string name="wifi_rule">يتحقق حِرز من اسم الشبكة ونقطة الوصول ونوع الحماية. لا يكفي تشابه اسم الشبكة وحده، وقد تحتاج إلى توثيق نقاط وصول إضافية في الشبكات المتداخلة أو أجهزة التقوية.</string>
<string name="wifi_reverify">تحتاج إعادة التوثيق</string>
<string name="wifi_verify_current">توثيق نقطة الوصول الحالية</string>
<string name="wifi_unknown_bssid">تعذّر التحقق من نقطة الوصول</string>
<string name="wifi_unknown_security">تعذّر قراءة نوع حماية الشبكة. لن يتم تجاوز القفل.</string>
<string name="wifi_new_access_point">نقطة وصول جديدة لهذا الاسم. وثّقها لإضافتها.</string>
<string name="wifi_access_points_count">%1$d نقاط وصول</string>
<string name="wifi_selected_apps_count">%1$d تطبيقات</string>
<string name="wifi_select_apps">اختيار التطبيقات</string>
<string name="wifi_no_apps">لم يتم اختيار تطبيقات</string>
<string name="wifi_legacy_notice">تحتاج هذه الشبكة إلى إعادة التوثيق قبل استخدامها للفتح التلقائي.</string>
<string name="wifi_verify_success">تم توثيق نقطة الوصول</string>

Places — places_* and place_*

<string name="places_rule">يتحقق حِرز من موقع حديث ودقيق قبل الفتح التلقائي. إذا تعذّر التحقق، يظل التطبيق مقفلاً.</string>
<string name="places_select_apps">اختيار التطبيقات</string>
<string name="places_no_apps">لم يتم اختيار تطبيقات</string>
<string name="places_location_pending">جارٍ التحقق من الموقع…</string>
<string name="places_location_unavailable">تعذّر الحصول على موقع دقيق وحديث. سيظل التطبيق مقفلاً.</string>
<string name="places_location_mock">تعذّر التحقق من الموقع</string>
<string name="places_location_mock_message">اكتشف حِرز أن الموقع المقدم تجريبي أو غير حقيقي. لن يتم استخدامه لفتح التطبيقات تلقائيًا.</string>
<string name="places_location_stale">بيانات الموقع قديمة. حاول مرة أخرى.</string>
<string name="places_location_inaccurate">دقة الموقع غير كافية. حاول في مكان تتوفر فيه إشارة أفضل.</string>
<string name="place_apps_count">%1$d تطبيقات</string>
<string name="place_no_apps">لم يتم اختيار تطبيقات</string>
<string name="place_radius">نطاق %1$d متر</string>
<string name="place_legacy_notice">اختر التطبيقات التي يمكن فتحها تلقائيًا في هذا المكان.</string>

Shared app picker

<string name="trust_apps_title">التطبيقات المسموح بها</string>
<string name="trust_apps_selected">%1$d محدد</string>
<string name="trust_apps_select_all_locked">اختيار كل التطبيقات المحمية</string>
<string name="trust_apps_not_protected">غير محمي</string>
<string name="trust_apps_save">حفظ</string>
<string name="trust_apps_cancel">إلغاء</string>

Add English equivalents in values/strings.xml for every new key. Do not hard-code Arabic strings in composables.

1.5 Security acceptance checklist
Data model and migration

trustedWifi is migrated from Set<String> to structured TrustedWifi entries.

Each Wi-Fi entry supports multiple BSSID/security-type pairs.

Each Wi-Fi entry has a packageNames set.

TrustedPlace has a packageNames set.

Existing place coordinates, labels, and radii survive migration.

Legacy Wi-Fi entries require re-verification.

Legacy places require explicit app selection.

No legacy entry retains global bypass behaviour.

Migration is idempotent.

Failed migration never enables weak fallback behaviour.

Existing TimeWindow data is preserved unchanged.

Trusted Wi-Fi

SSID alone never authorises bypass.

BSSID must match a saved access point.

Security type must match exactly.

Unknown BSSID or security type fails closed.

API 26–30 security type uses a scan result matched by BSSID.

API 31+ uses WifiInfo.getCurrentSecurityType().

API 33+ does not rely on scan results.

New BSSIDs are never trusted automatically.

Re-trusting adds the current access point without deleting other saved access points.

A security-type change requires re-trust.

Existing SSID-only entries cannot bypass.

Location security

Mock checks are centralised and run before distance matching.

API 31+ checks Location.isMock.

Older APIs check isFromMockProvider.

Missing fine permission fails closed.

Future timestamps fail closed.

Fix age greater than 10 seconds fails closed.

Accuracy worse than 50m fails closed.

Last-known locations are never used for bypass.

Fresh location request timeout is 2 seconds.

No usable fix is cached across unlock evaluations.

A pending or late result never dismisses an already displayed lock screen.

Mock-location rejection produces the specified management-screen message.

Per-app trust

Wi-Fi bypass requires the package to be in that network's packageNames.

Place bypass requires the package to be in that place's packageNames.

Unprotected apps cannot receive a trust bypass.

Unprotecting an app immediately removes its eligibility.

The shared app picker shows real app icons and names.

Unprotected apps are visible but disabled.

Select All Locked Apps is explicit, not automatic.

Wi-Fi and place rows display verification and selected-app counts.

Empty app selections never authorise bypass.

Existing per-app schedules continue to work.

The order of trust evaluation matches this brief.

Required unit tests

fixIsUsable rejects mock locations on API 31+.

fixIsUsable rejects mock locations below API 31.

fixIsUsable rejects future timestamps.

fixIsUsable rejects fixes older than 10 seconds.

fixIsUsable rejects accuracy worse than 50m.

fixIsUsable accepts a valid fresh precise non-mock fix.

Location timeout and unavailable-fix paths fail closed.

Wi-Fi matching rejects SSID-only matches.

Wi-Fi matching rejects BSSID mismatches.

Wi-Fi matching rejects security-type mismatches.

Wi-Fi matching accepts a matching saved BSSID/security pair.

Wi-Fi matching supports multiple BSSIDs for one SSID.

The per-app matrix covers matching and non-matching packages for Wi-Fi, places, and schedules.

A trusted Wi-Fi entry for app A cannot bypass app B.

A trusted place for app A cannot bypass app B.

A schedule for app A cannot bypass app B.

A valid Wi-Fi match can bypass when place verification fails.

A valid place match can bypass when Wi-Fi verification fails.

An unprotected package receives no trust bypass.

Migration tests cover old SSID sets, old places, and existing schedules.

Migration tests prove legacy entries cannot bypass before re-verification and app selection.

Running migration twice produces the same state.

Definition of done: No SSID-only or stale-location path can bypass the lock. Trusted networks and places grant bypass only to explicitly selected, currently protected apps. All uncertainty, unavailable permissions, unsupported identity information, and failed location checks result in normal locking—not silent fallback.

2. Code

Scope: PIN quality, biometric controls, lockout integrity, and authentication flow consistency.

2.1 Enforce PIN quality in every PIN setter

The three code-setting paths are setPin, setGuestPin, and setDuressPin. Apply one shared validation function to all three. Do not validate only in the UI.

Keep the existing length range: minimum HirzState.MIN_CODE (4), maximum 64.

Reject:

All-identical digits, such as 0000 and 1111.

Simple ascending or descending sequences of four or more digits, such as 1234 and 4321.

Common weak codes: 0000, 1111, 1212, 1234, 4321, 2222, 2580, 6969, 7777, 8888, and 9999.

A new main PIN that equals the guest PIN or duress PIN.

A new guest PIN or duress PIN that equals the main PIN or the other secondary PIN.

Keep PINs as strings; do not parse them as integers or strip leading zeroes.

Use a shared result type so the UI can distinguish too short, too long, weak pattern, common code, and duplicate code. Do not reveal which PIN is configured.

Arabic validation messages:

«يجب أن يتكون الرمز من ٤ أحرف على الأقل.»

«هذا الرمز سهل التخمين. اختر رمزًا أكثر أمانًا.»

«يجب أن تختلف رموز الدخول عن بعضها.»

2.2 Preserve and verify lockout behaviour

The current lockout uses SystemClock.elapsedRealtime() and boot count, re-serves the remaining lockout after restart, and includes migration from a legacy wall-clock deadline. Keep the monotonic-time implementation.

Preserve:

FREE_ATTEMPTS free failures.

Exponential doubling from BASE_LOCKOUT_MS.

Cap at MAX_LOCKOUT_MS.

Lockout duration/start/deadline stored against elapsed realtime and boot count.

Restart behaviour that re-serves the full lockout when the boot count changes.

Do not replace elapsed realtime with wall-clock time. Do not allow PIN, guest PIN, duress PIN, or biometric attempts to reset the lockout unless the existing authentication rules explicitly permit it.

Audit every authentication entry point to ensure the same lockout gate is applied before verification.

2.3 Strong biometrics with a persistent kill switch

Accept only Class 3 / BiometricManager.Authenticators.BIOMETRIC_STRONG for biometric unlock.

API 30+: use BiometricManager with BIOMETRIC_STRONG only.

Never use BIOMETRIC_WEAK.

Never include DEVICE_CREDENTIAL in Hirz's biometric prompt. Hirz's own PIN is the fallback.

Pre-API-30: use the legacy fingerprint API only when the device's sensor can be confirmed as Class 3. If its strength cannot be confirmed, treat biometrics as unavailable. Do not assume an older fingerprint sensor is strong.

Do not silently downgrade to a weaker authenticator on any API level.

Persistent setting and location

Add a persisted biometricEnabled setting to HirzState.

Default to true for existing users to preserve their preference, but only activate it when a strong biometric is enrolled and available.

Place the switch in Settings → Security, alongside the PIN and other unlock methods.

The switch controls biometric unlock completely; it does not affect PIN authentication.

When switched off:

Never launch the biometric prompt automatically or manually.

Hide or disable the lock screen's fingerprint affordance.

The top-left corner gesture does nothing: no state change, no haptic, and no confirmation indicator.

Do not change the saved setting when the gesture is used.

When switched on:

Show the fingerprint affordance only while a strong biometric is enrolled and available.

Automatically prompt on lock-screen entry only when the setting is on and the strong sensor is currently available.

Keep the top-left corner gesture as a temporary per-unlock toggle. It may suppress fingerprint authentication until the next unlock, but must not modify biometricEnabled.

Reset the temporary override for each new unlock session.

No strong biometric enrolled or available

Re-check BiometricManager.canAuthenticate(BIOMETRIC_STRONG) on API 30+ and the verified Class 3 availability on older APIs.

If no qualifying biometric is enrolled or available:

Disable or hide the switch row; do not present an enabled switch that implies biometric protection exists.

Show honest explanatory copy.

Hide the lock screen fingerprint affordance.

Do not launch the prompt.

Keep PIN entry fully available.

If a user revokes or removes biometric enrolment in system settings, refresh availability when they return to Hirz Settings or the lock screen. Do not leave a stale enabled affordance or repeatedly attempt a prompt that can no longer succeed.

If strong biometric authentication fails, is cancelled, or returns an unavailable/error result:

Keep PIN entry visible and usable.

Do not treat the failure as a successful unlock.

Do not repeatedly relaunch the prompt during the same lock-screen session.

Allow another biometric attempt only through an explicit user action, if the sensor remains available and the saved setting is enabled.

Arabic strings

Add missing keys in values-ar/strings.xml and English equivalents in values/strings.xml. Follow the existing settings-key naming convention; reuse matching existing keys if present.

    <string name="settings_biometric_title">فتح القفل ببصمة الإصبع</string>
    <string name="settings_biometric_summary">استخدم بصمة قوية لفتح التطبيقات المحمية.</string>
    <string name="settings_biometric_off">بصمة الإصبع متوقفة</string>
    <string name="settings_biometric_unavailable">البصمة القوية غير متاحة أو لم يتم تسجيلها على هذا الجهاز. يمكنك استخدام رمز الدخول.</string>

When disabled, show settings_biometric_off as the supporting state. When unavailable, show settings_biometric_unavailable and disable or hide the switch rather than implying that enabling it will work immediately.

2.4 Authentication flow

Apply the lockout gate before every biometric prompt and PIN verification.

Launch biometrics only when biometricEnabled is true, strong biometric availability is confirmed, and the temporary per-unlock override is off.

Use BIOMETRIC_STRONG only on API 30+.

On older APIs, require confirmed Class 3 sensor capability; otherwise use PIN only.

Never include DEVICE_CREDENTIAL in Hirz's prompt.

PIN remains Hirz's only fallback and remains usable when biometrics are disabled, unavailable, cancelled, or fail.

Do not repeatedly launch a failing or unavailable prompt in one lock-screen session.

Refresh biometric availability on return to Settings and on lock-screen entry.

The top-left gesture must do nothing - including no haptic or visual confirmation - when the saved biometric setting is off or strong biometrics are unavailable.

When enabled and available, the gesture temporarily suppresses biometrics for the current unlock only; it never changes the saved preference.

Guest and duress authentication outcomes remain distinct from a normal successful unlock.

2.5 Code acceptance checklist

setPin, setGuestPin, and setDuressPin use the same validation function.

PIN length remains 4–64 characters.

All-identical digit PINs are rejected.

Ascending and descending sequences are rejected.

Listed common weak codes are rejected.

Main, guest, and duress codes cannot duplicate one another.

Leading zeroes are preserved.

Validation is enforced in the state/business layer, not only the UI.

Unit tests cover every validation category and all three setter paths.

Existing monotonic lockout logic is preserved.

Lockout survives process restart and device reboot as specified.

Wall-clock changes cannot shorten or bypass a lockout.

All authentication entry points apply the same lockout gate.

Biometric unlock uses BIOMETRIC_STRONG only; no path uses BIOMETRIC_WEAK.

Hirz's biometric prompt does not include DEVICE_CREDENTIAL.

Hirz's PIN remains the only in-app fallback.

Pre-API-30 biometric unlock requires confirmed Class 3 sensor capability; an unconfirmed sensor is treated as unavailable.

biometricEnabled is persisted in HirzState and defaults to enabled for existing users, subject to strong-biometric availability.

The switch appears under Settings → Security.

Turning the switch off prevents automatic and manual biometric prompts and hides or disables the lock-screen fingerprint affordance.

When the switch is off, the top-left corner gesture has no effect, no haptic and no confirmation.

When enabled and available, the top-left gesture temporarily disables biometrics for the current unlock only and never changes the persisted setting.

The temporary override resets for each new unlock session.

Devices without an enrolled strong biometric show honest unavailable copy and a disabled or hidden switch, and do not display a fingerprint affordance or launch a prompt.

Sensor availability is re-checked when returning to Settings and on lock-screen entry; removing enrolment in system settings removes stale affordances.

Failed, cancelled or unavailable biometric prompts leave PIN entry usable and are not repeatedly relaunched in the same lock-screen session.

Unit tests cover strong-only authenticator configuration, legacy Class 3 gating, persisted switch behaviour, the unavailable state, refresh after enrolment changes, and the temporary gesture.

3. State

Scope: Make persisted state versioned, recoverable, and fail-closed. Corrupt, truncated, downgraded, or partially migrated data must never be interpreted as a fresh, unlocked installation.

3.1 Distinguish first launch from damaged state

Today, a missing key and a JSON parse failure both return HirzState(). Remove this ambiguity.

Introduce an explicit read result:

sealed interface StateReadResult {
    data class Valid(val state: HirzState) : StateReadResult
    data object NeverInitialised : StateReadResult
    data class RecoveryRequired(val reason: StateFailure) : StateReadResult
}

NeverInitialised is permitted only when there is no state, no initialisation marker, and no evidence that the app was previously configured.

A missing state key after the initialisation marker exists is corruption—not a new installation.

Add a durable initialisation marker outside the main JSON blob. Set it only after the first valid state has been committed.

Do not route RecoveryRequired to the normal onboarding flow or create a blank state.

3.2 Version and validate the state schema

Add a schema version to the JSON representation.

Every write stores the current schema version.

Every migration has an explicit source and destination version.

Migrations run in order and are idempotent.

Validate required fields, credential records, collections, and value ranges after parsing and after every migration.

Reject unknown future schema versions as unsupported/downgraded state; never overwrite them with an older schema.

A truncated JSON blob, invalid JSON, invalid credential record, or incomplete migration enters recovery mode.

Never default a missing credential hash to “no PIN”.

Never interpret malformed locked-app data as an empty protected-app set.

Keep a copy of the last known-good committed state. Use two independently written state slots with generation numbers and integrity checks; write and validate the new slot before switching the active-generation pointer. On startup, validate both slots and select the newest valid generation. If the active slot is damaged, recover from the other valid slot and record that recovery occurred.

If neither slot is valid, enter RecoveryRequired. Do not silently create a new state.

3.3 Credential and recovery-code durability

The recovery code is a 12-character code from the existing no-ambiguity alphabet. Continue storing only its salted hash; never persist or log the plaintext recovery code.

Move the recovery credential record out of the replaceable main state blob into a separately committed credential record, with its own integrity validation and version. The main state migration must preserve this record. Keep a recoverable previous credential-record copy so a partial write cannot destroy the only recovery hash.

A normal lock-code change must not spend or regenerate the recovery code.

Changing the main PIN preserves the recovery-code hash.

Changing the main PIN may continue to drop the duress code and set duressDropped, as the current behaviour specifies.

A schema migration preserves the recovery-code hash and its salt.

A recovery-code reset operation is the only operation that spends the recovery code.

Spend it only after the recovery-authorised PIN reset has been durably committed.

If that commit fails, the recovery code remains valid.

After successful use, clear the recovery hash and mark the recovery code as spent.

Tell the user that the code has been used and that a new recovery code must be generated.

Do not clear the recovery hash before the replacement PIN and state are safely committed.

3.4 The unrecoverable PIN-hash case

The app cannot ask the user to enter a PIN whose verifier no longer exists. Do not display the normal PIN screen, pretend the PIN is empty, or accept an arbitrary PIN.

Use this recovery decision:

Try the last known-good state slot.

If the PIN hash remains unavailable, check the separately stored recovery credential record.

If that recovery hash is intact, show a dedicated Security recovery screen. Ask for the 12-character recovery code—not the lost PIN. On successful verification, let the user set a new main PIN and rebuild a valid state. Preserve the remaining recoverable settings and protected-app configuration.

If both the PIN verifier and recovery verifier are unrecoverable, show a terminal Security data damaged screen. Explain that Hirz cannot verify the owner because both credentials are damaged. Do not offer PIN entry, guest access, duress access, or a blank-state continuation. Do not claim the app can recover data that no longer exists.

Arabic messages:

Recovery screen title: «استعادة أمان حِرز»

Recovery explanation: «تعذّر قراءة رمز الدخول المحفوظ. أدخل رمز الاستعادة لإعداد رمز دخول جديد.»

Damaged-state title: «بيانات الأمان تالفة»

Damaged-state explanation: «تعذّر استعادة بيانات التحقق، ولا يستطيع حِرز التأكد من هويتك. لن يتم فتح التطبيق أو تجاوز الحماية.»

Recovery success: «تم تحديث رمز الدخول. أنشئ رمز استعادة جديدًا لحماية حسابك.»

Recovery spent: «تم استخدام رمز الاستعادة. أنشئ رمزًا جديدًا الآن.»

Do not suggest clearing app data as a recovery path. Clearing data destroys the evidence and credentials needed to preserve the lock configuration; it is not a secure in-app recovery method.

3.5 Protect recovery-code display

FLAG_SECURE is already set on MainActivity, the lock activity, and their covers. Extend and verify its coverage for every screen and dialog that can display the recovery code.

Apply secure-window protection before rendering the plaintext recovery code.

Keep it active while the code is visible, including dialogs, sheets, navigation transitions, and screenshots/recents snapshots.

Do not put the plaintext recovery code in logs, analytics, saved UI state, clipboard history, crash reports, or persistent preferences.

Do not automatically copy the code.

Make the user explicitly acknowledge that they have saved it.

Hide the plaintext immediately when leaving the recovery-code presentation.

Verify protection on every activity/window used by this flow.

3.6 State acceptance checklist

Missing state on a genuinely new installation is distinguishable from missing state after initialisation.

Invalid, truncated, or malformed JSON never becomes HirzState().

A durable initialisation marker distinguishes first launch from state loss.

State JSON includes a schema version.

Unknown future versions are rejected without being overwritten.

Migrations are ordered, validated, and idempotent.

State is written through two validated generation slots.

A failed write does not replace the last known-good state.

Startup recovers the newest valid slot if the active slot is corrupt.

If no valid slot exists, the app enters RecoveryRequired.

Missing or malformed PIN hashes never mean “no PIN”.

Missing or malformed locked-app data never means “no locked apps”.

Recovery credential data is stored separately from the main state blob.

Recovery credential writes have integrity checks and a recoverable previous copy.

Main PIN changes preserve the recovery-code hash and salt.

Schema migrations preserve the recovery credential.

Recovery code is spent only after a recovery-authorised PIN reset is durably committed.

Failed recovery commits leave the recovery code valid.

Successful recovery tells the user the old recovery code has been spent.

If the PIN hash is lost but recovery hash survives, the recovery code can restore access.

If both verifiers are lost, the app shows the terminal damaged-state screen and never opens normally.

No recovery or damaged-state path silently creates a blank unlocked state.

FLAG_SECURE covers every screen, dialog, sheet, and transition displaying the recovery code.

Recovery-code plaintext is never logged, persisted, or copied automatically.

Tests cover missing, corrupt, truncated, downgraded, and half-migrated state.

Tests cover recovery-code preservation through PIN changes and schema migrations.

Tests cover successful recovery, failed recovery commit, and spent-code rejection.

Tests cover loss of the PIN hash with recovery hash intact and loss of both hashes.

4. UI

Scope: Secret lock-screen corner gestures, the lock-style screen, and the intruder photo viewer.

4.1 Secret lock-screen corners

Each physical top corner has an invisible 64dp × 64dp touch target.

Top-left: double tap toggles fingerprint authentication off/on for this unlock only. It must work regardless of decoy mode. Decoy.fingerprintAllowed() must not read the decoy setting.

Top-right: double tap toggles the saved decoy setting.

A single tap does nothing.

A tap in the status-bar area does nothing.

Only a valid registered double tap triggers a state change or confirmation.

The two gestures must remain independent and must not overlap.

Shared confirmation component

Create one reusable SecretCornerConfirmation component for both corners.

Show a clear, anonymous visual confirmation that does not disclose which setting changed.

Position it immediately inside the corresponding physical top corner, below the status-bar inset.

Use a 30dp circular indicator, inset 12dp from the physical side and top safe area.

Use a dark, opaque-enough circular base (88% opacity), a 1.5dp white outline, a white check/dash symbol (17dp, 2.5dp stroke), and a 3dp dark halo.

Use the same visual language for both corners; do not show labels or setting names.

Enter in 100ms, hold for 500ms, fade over 250ms (total 850ms).

The indicator must remain legible over photographs, all four lock looks, and light/dark system themes.

Do not show confirmation for a single tap, an invalid sequence, or a status-bar tap.

Do not add a persistent visible affordance that reveals the secret gesture.

Accessibility

The invisible gesture targets must not be exposed as misleading TalkBack buttons or labelled controls. Do not create empty accessibility nodes. Keep the normal lock-screen accessibility tree unchanged.

4.2 LooksScreen.kt rebuild

Replace the current layout while preserving existing state, controls, ranges, and behaviour.

Current content includes a section title, two-column theme cards with 3dp selected borders and abstract miniatures, a 250dp real lock preview, four Material3 sliders, and background-selection rows.

New order

Section title.

Real lock preview.

Four-look theme gallery.

Four adjustment rows.

Background selection rows.

Preview

Keep the real lock preview at 250dp.

Render the actual LockSkin using LocalLockLook.

The preview must update when a theme or adjustment changes.

Do not substitute a decorative approximation.

Theme gallery

Two-column grid.

Four looks: HIRZ, NIGHT, SAND, EMERALD.

Each card is 150dp high.

Use a real miniature of the corresponding lock skin.

Selected border: 2dp, using the current theme's accent token.

Unselected border: 1dp, using divider.

Use 12dp gaps.

Keep theme names below their miniature.

Preserve test tags: theme-<NAME>.

Adjustment rows

Replace stock Material3 sliders with designed adjustment rows.

Keep all four controls and their current state/ranges:

blur

shade

bar

keys

Use one card with rows that have:

Minimum height 72dp.

18dp horizontal padding.

12dp vertical padding.

4dp track.

20dp thumb.

Active track and thumb using accent.

Inactive track using divider.

Label and percentage value.

RTL-aware value/track direction.

Preserve or replace test tags exactly:

adjust-blur

adjust-shade

adjust-bar

adjust-keys

Background selection

Keep two clear rows:

«اختيار صورة»

«خلفية بسيطة»

Reuse existing photo-picker and plain-background behaviour. Do not remove wallpaper adjustment settings.

Use HirzPage, HirzCard, HirzRow, SectionTitle, HirzTheme.colors, LockSkin, and LocalLockLook where appropriate.

Use the actual palette properties: accent for selected/active elements and divider for unselected borders/tracks. There is no primary, hairline, or textFaint token.

Arabic strings

Add only missing keys in values-ar/strings.xml; add English equivalents in values/strings.xml.

lockstyle_title

lockstyle_preview

lockstyle_themes

lockstyle_background

lockstyle_pick_photo

lockstyle_plain

lockstyle_selected

lockstyle_hirz

lockstyle_night

lockstyle_sand

lockstyle_emerald

Reuse existing adjust_* strings.

4.3 Intruder photo viewer

Current PhotosScreen lists downsampled photo cards with a date label, red remove action, and confirmation dialog. Tapping a photo must now open it at full size.

Create IntruderPhotoViewer.

Viewer layout

Full-screen dark background.

Top app bar: 56dp plus status-bar inset.

Back action: 40dp touch target with 22dp icon at logical start.

Date and current photo counter in 12sp.

Delete action at logical end, using a 22dp danger-coloured icon.

Display the full-resolution photo, not the list thumbnail.

Keep system bars and controls readable over the image.

Navigation and zoom

Swipe horizontally between photos.

No wraparound at either end.

LTR: swipe left moves to the next photo; RTL reverses the direction.

Pinch zoom from 1× to 4×.

Double tap toggles between 1× and 2×.

Pan is clamped to image bounds.

Reset zoom and pan when changing photos.

Counter format: %1$d من %2$d.

Delete behaviour

Delete is available inside the viewer.

Require confirmation before deleting the file.

Use ConfirmDialog.

Delete only after explicit confirmation.

On success, move to the next photo if available; otherwise move to the previous photo.

If the deleted photo was the last remaining photo, close the viewer and show the existing empty state.

On failure, retain the photo and show a snackbar using the error string.

The list remains functional and refreshes after deletion.

Back behaviour

Toolbar back, system back, and edge-back gesture close the viewer.

Back never deletes a photo.

Returning to the list preserves its scroll position.

Arabic strings

Add missing keys in values-ar/strings.xml and English equivalents in values/strings.xml:

<string name="photos_viewer_title">صور المتطفلين</string>
<string name="photos_viewer_counter">%1$d من %2$d</string>
<string name="photos_delete_photo">حذف الصورة</string>
<string name="photos_delete_title">حذف الصورة؟</string>
<string name="photos_delete_message">لا يمكن استعادة الصورة بعد حذفها.</string>
<string name="photos_delete_confirm">حذف</string>
<string name="photos_delete_cancel">إلغاء</string>
<string name="photos_delete_error">تعذّر حذف الصورة. حاول مرة أخرى.</string>
4.4 UI acceptance checklist
Secret corners

Both physical top corners have independent invisible 64dp × 64dp targets.

Top-left double tap toggles fingerprint only for the current unlock.

Top-left behaviour is independent of decoy mode.

Decoy.fingerprintAllowed() does not read the decoy setting.

Top-right double tap toggles the saved decoy setting.

Single taps do nothing.

Status-bar taps do nothing.

Confirmation appears only after a valid registered double tap.

Shared SecretCornerConfirmation is used for both corners.

Confirmation is legible over all lock looks, photos, and light/dark themes.

Confirmation disappears within 1 second.

TalkBack does not expose empty or misleading gesture controls.

Looks screen

Screen order matches this brief.

Preview uses the real LockSkin and LocalLockLook.

All four looks render correctly.

Theme selection updates the preview.

All four adjustment controls remain functional with unchanged ranges.

Adjustment rows replace stock Material3 sliders.

Background photo and plain-background actions still work.

Test tags are preserved or replaced consistently.

accent and divider are used instead of nonexistent token names.

Arabic and English strings are resource-backed.

Intruder photo viewer

Tapping a photo opens the full-resolution viewer.

Date and counter identify the current photo.

Swipe navigation works in both LTR and RTL without wraparound.

Pinch zoom, double-tap zoom, and bounded pan work.

Zoom resets when changing photos.

Delete requires confirmation.

Successful deletion selects the next/previous photo correctly.

Deleting the last photo closes the viewer and shows the empty state.

Failed deletion retains the photo and shows an error.

Returning to the list preserves scroll position.

Toolbar, system, and edge back never delete a photo.

5. Design brief conformance — every screen

Scope: Conformance work, not a component-layer rebuild. docs/design-brief.md on design/brief is the standard. The app already has HirzPage, HirzCard, HirzRow, SectionTitle, EmptyState, ConfirmDialog, HirzTheme.colors, the type scale, LockSkin, and four lock looks.

Implement in this order. Do not start by restyling individual screens with local overrides.

5.1 Order of work
Step 1 — Audit and implement the token layer

Use the real HirzColors properties:

background

surface

surfaceHigh

accent

accentText

onAccent

secondary

text

textSecondary

success

warning

danger

divider

isDark

Do not use nonexistent token names such as primary, hairline, or textFaint.

Verify both light and dark palettes. Remove hard-coded screen-level colours where a semantic token exists. Do not use opacity or colour substitutions that make text, dividers, disabled states, or controls illegible.

Step 2 — Audit and implement the component layer

Conform the existing shared components before changing individual screens:

HirzPage: consistent screen insets, scrolling, and safe-area handling.

HirzCard: consistent surface, shape, and internal spacing.

HirzRow: consistent alignment, minimum touch target, and RTL behaviour.

SectionTitle: consistent hierarchy and spacing.

EmptyState: consistent icon, message, and action placement.

ConfirmDialog: consistent title, body, action order, and dismissal behaviour.

Use these components rather than duplicating their styling in individual screens. Add a shared component only when a repeated pattern cannot be expressed cleanly by the existing layer.

Step 3 — Conform screens one by one

Work in this order and complete the checklist for each screen before moving on:

Onboarding.

Lock screen and all lock covers.

Home/dashboard.

Apps.

Permissions.

Rules and schedules.

Trusted Wi-Fi.

Trusted places.

Looks/lock-style.

Settings.

Activity log.

Intruder photos list and viewer.

PIN, guest PIN, duress PIN, recovery-code, and security-recovery flows.

Every dialog, confirmation, bottom sheet, snackbar, and empty state used by those screens.

Do not leave secondary screens or overlays on the old visual language.

5.2 Deviations to remove

Remove or correct the following wherever found:

Hard-coded colours that conflict with HirzTheme.colors.

References to nonexistent palette properties.

Screen-specific card, row, or page implementations that duplicate the shared components.

Inconsistent horizontal margins, card radii, row heights, touch targets, or vertical spacing.

Stock Material components whose default styling conflicts with the established component language.

Decorative glow, neon, excessive gradients, or heavy glass effects.

Oversized icons or decorative illustrations that compete with the content.

Unnecessary animation or continuous motion.

Fake security scores or visual claims that permissions/protection are active when they are not.

Empty states that omit the next useful action.

Disabled controls that look active.

Dialogs and sheets that do not match the shared component language.

Hard-coded text in composables where string resources already exist.

Inconsistent Arabic numerals or mixed-direction strings.

Controls with touch targets smaller than 48dp.

Do not change security behaviour or data semantics as part of visual conformance.

5.3 RTL and language pass

Test every screen in Arabic RTL and English LTR.

Use logical start/end, not physical left/right, for normal layout.

Arabic leading icons appear on the right; trailing icons appear on the left.

Back arrow points right in Arabic and left in English.

Bottom navigation logical order remains Home, Apps, Settings; the first item appears at the right in RTL.

Text aligns to logical start.

Buttons remain centred unless the design explicitly specifies otherwise.

Mirror directional navigation icons, not app icons or security symbols.

Do not mirror keypad digit order, fingerprint artwork, lock artwork, package names, Wi-Fi names, recovery codes, or time values.

Use bidi isolation/formatting for mixed Arabic and Latin content.

Keep each counter consistently in one numeral system; do not mix Arabic-Indic and Western digits within one counter.

Check long Arabic labels, validation messages, and translated buttons for clipping and overflow.

Check system bars, dialogs, bottom sheets, and edge-to-edge insets in both directions.

5.4 Per-screen conformance acceptance checklist
Shared foundation

All screens use the actual HirzColors properties.

No references remain to primary, hairline, or textFaint.

Light and dark palettes both pass contrast and legibility checks.

HirzPage, HirzCard, HirzRow, SectionTitle, EmptyState, and ConfirmDialog are used consistently.

Shared components have consistent spacing, shapes, and minimum touch targets.

No duplicate screen-local implementation remains where a shared component applies.

Type scale matches docs/design-brief.md.

No unnecessary glow, decorative animation, or misleading security state remains.

Onboarding

Every onboarding page uses the shared page, card, and typography components.

Permission explanations accurately describe what is granted and what remains incomplete.

Primary and secondary actions are visually distinct.

Arabic and English layouts pass without clipping.

Lock screen and covers

All four LockSkin looks conform to the shared theme and type scale.

Lock screen, covers, and authentication states use consistent spacing and controls.

PIN, biometric, guest, and duress states are visually distinguishable without revealing secret modes.

Error, lockout, and pending states are clear and do not imply success.

Secret-corner confirmation meets Section 4.

RTL does not mirror keypad digits or security artwork.

Home/dashboard

Dashboard hierarchy and protected-app count match the design brief.

Cards, status rows, and actions use shared components.

Empty and partially configured states are accurate.

No fake protection score or unsupported security claim appears.

Apps

App rows use consistent icon sizing, row height, and alignment.

Protected/unprotected states are immediately distinguishable.

Search, selection, and empty states conform to shared components.

App icons and package identifiers are not mirrored in RTL.

Permissions

Granted, denied, unavailable, and action-required states are distinct.

Status copy reflects actual system permission state.

Permission actions use consistent row and button patterns.

Returning from system settings refreshes the displayed state.

Rules and schedules

Rule cards and time-window rows use shared components.

Enabled, disabled, and conflicting states are clear.

Time values remain correctly formatted and are not mirrored.

Add/edit/delete dialogs use ConfirmDialog or the shared dialog pattern.

Trusted Wi-Fi

Current-network and saved-network cards conform to the shared component layer.

Verification, unverified, and unavailable states are clear.

BSSID/security and app-count information is readable.

App selection uses the shared picker.

Wi-Fi identity limitations are explained honestly.

Trusted places

Location permission, pending, rejected, and unavailable states are clear.

Saved-place rows show radius and selected-app count.

App selection uses the shared picker.

No stale or unverified fix is presented as success.

Looks/lock-style

Preview, gallery, adjustment rows, and background actions conform to the shared component layer.

All four looks are represented by real lock previews.

All four adjustments remain usable and readable in both themes and directions.

Selected and unselected states use actual semantic tokens.

Settings

Settings rows use HirzRow and consistent grouping.

Toggles, descriptions, and secondary status text use the type scale.

Destructive actions are clearly distinguished.

Biometric preference and other security settings reflect persisted state.

Activity log

Event rows use consistent date, title, and supporting-text hierarchy.

Empty state uses EmptyState.

Timestamps and mixed-direction text remain readable in Arabic.

No event is presented as recorded if it was not actually captured.

Intruder photos list and viewer

Photo cards, dates, and delete actions conform to shared components.

Viewer controls remain legible over photos.

Empty state and delete confirmation conform to shared patterns.

Viewer navigation and counter work in RTL and LTR.

PIN and recovery flows

PIN setup, guest PIN, and duress PIN screens use shared fields and validation presentation.

Recovery-code display is visually clear and protected by FLAG_SECURE.

Security-recovery and damaged-state screens use the shared page and typography components.

Recovery and destructive confirmations use ConfirmDialog.

No screen suggests a damaged credential can be replaced by simply entering an unknown PIN.

Dialogs, sheets, snackbars, and empty states

Every overlay follows the shared component language.

Dialog action order is correct in RTL and LTR.

Bottom sheets respect safe areas and have consistent shape and spacing.

Snackbars use accurate success/error wording.

Empty states explain the current condition and provide the next useful action.

No overlay clips, overlaps system controls, or exposes protected recovery content.

Definition of done: Every screen, overlay, and state conforms to docs/design-brief.md through the existing token and component layer. Arabic RTL and English LTR both pass. No screen uses an obsolete palette name or an isolated visual system.
