# Change Brief — Remove Locked-App Notification Placeholders

Written by ChatGPT in the Hirz تطبيقات project, against work/combined.

Scope: Remove only the placeholder notification Hirz posts when hiding a locked app's notification. Apply to every locked app, including the permission controller. Intruder alerts and security alerts are unchanged.

## 1. Silently cancel locked-app notifications

When a locked app posts a clearable notification and all existing hiding conditions are met, cancel the original notification and show nothing.

Do not post a replacement or any other Hirz notification.

Do not show the source app's name, a hidden-content message, or any Hirz notice in the notification shade.

Keep existing eligibility rules: content hiding enabled, no notification exception, no guest exception, and no active unlock grace period.

Leave non-clearable/ongoing notifications untouched, as today.

Rule: A locked app's notification is silently suppressed, not replaced.

## 2. Cancellation failure and restoration behaviour

Use cancelNotification(sbn.key) as the suppression action. If the OEM prevents cancellation and the original notification remains visible, attempt to snooze it for 15 minutes, using the existing snoozeNotification mechanism. Do not leave a known content leak untouched merely because cancellation failed.

If cancellation succeeds, do not snooze.

If cancellation fails or cannot be confirmed, snooze the original notification.

If snoozing is also ineffective, do not post a placeholder; record/report the suppression failure through the existing real-failure path where appropriate. Do not claim the notification was hidden successfully.

Snoozing is temporary, not permanent deletion. The original may reappear when the snooze expires, including while the app is still locked. The listener should suppress it again if it is reposted and still meets the hiding conditions.

Unlocking an app does not restore a notification that Hirz successfully cancelled. This is already the current behaviour; do not imply otherwise in the UI.

Rule: Prefer temporary snoozing over leaving potentially sensitive notification content visible when cancellation fails.

## 3. Remove placeholder-only code and wording

Delete the placeholder implementation and all references that exist solely to support it:

- Remove HirzNotifier.showHiddenNotice.
- Remove replaceThenCancel; replace its use with the direct cancel-then-fallback decision flow.
- Remove the hirz_hidden notification channel and its creation.
- Remove notif_channel_hidden, notif_channel_hidden_body, and notif_hidden_text.
- Keep the NOTIFICATION_HIDDEN activity-log event and its activity_hidden label. There is no replacement any more, but the log line stays: it is written when a notification is successfully suppressed, so the app still holds a trace inside its own activity log. Settled by the owner.
- Remove any stale placeholder notification IDs or package-derived placeholder bookkeeping.

Update the setting copy so it no longer promises to show the app name:

- notifications_toggle: «إخفاء إشعارات التطبيقات المقفلة»
- notifications_toggle_sub: «إخفاء الإشعارات دون عرض بديل من حِرز»
- access_post_why: remove the reference to hidden-content notifications; explain only the status notification needed when the launcher icon is hidden.

Add English equivalents:

- Hide notifications from locked apps
- Hide notifications without showing a replacement from Hirz
- Accessibility explanation: For the status notification that provides a way back into Hirz when its launcher icon is hidden.

## 4. Remaining Hirz notifications

Do not remove all Hirz notifications indiscriminately.

hirz_status: Keep the ongoing, silent status notification when the launcher icon is hidden. It is the existing way back into Hirz. It must not appear during ordinary use when the icon is visible. Do not add an off switch unless an equally reliable alternative way back into the app is implemented and tested.

CrashGuard problem channel: Keep it for genuine reported failures only. It is not a routine notification and must not be used for ordinary notification suppression. The owner can control it through Android's notification-channel settings; do not silently disable it in code.

Intruder and security alerts: Unchanged.

Rule: After this change, Hirz posts no routine notification for a locked app's hidden notification. The status notification remains only when needed for access; problem notifications remain only for real failures.

## 5. Strings and acceptance checklist

Arabic resource changes (values-ar/strings.xml)

- Change notifications_toggle to «إخفاء إشعارات التطبيقات المقفلة».
- Change notifications_toggle_sub to «إخفاء الإشعارات دون عرض بديل من حِرز».
- Change access_post_why to «لإشعار الحالة الذي يتيح العودة إلى حِرز عند إخفاء الأيقونة».
- Delete notif_channel_hidden, notif_channel_hidden_body and notif_hidden_text. Keep activity_hidden, which still labels the suppression entry in the activity log.
- Remove any other string used only by the hidden-notification placeholder.

Add matching English resources in values/strings.xml.

Acceptance checklist

- Every eligible clearable notification from every locked app is cancelled without posting a Hirz replacement.
- The permission controller follows the same rule as every other locked app.
- Non-clearable/ongoing notifications remain untouched.
- Cancellation failure triggers a 15-minute snooze attempt; Hirz never deliberately leaves a known content leak visible as its fallback.
- If cancellation and snoozing both fail, the failure is not recorded as successful suppression.
- Snoozed notifications may reappear after 15 minutes; if still eligible, they are suppressed again.
- Successfully cancelled notifications do not return merely because the app is unlocked.
- showHiddenNotice, replaceThenCancel, hirz_hidden and the placeholder-only strings are removed; the NOTIFICATION_HIDDEN activity-log entry is kept.
- Setting and accessibility copy accurately describe the new behaviour in Arabic and English.
- hirz_status still appears only when the launcher icon is hidden and provides a working route back into Hirz.
- CrashGuard problem notifications remain available for genuine failures; intruder and security alerts are unchanged.
- Unit tests cover the suppression decision function: eligible notification, each exception, grace period, non-clearable notification, successful cancellation, cancellation failure with snooze fallback, and failure of both actions.
- Tests verify that no branch posts a placeholder, and that a successful suppression still writes the NOTIFICATION_HIDDEN activity-log entry.
- Regression test confirms the hidden-icon status notification still provides a way back into Hirz.
