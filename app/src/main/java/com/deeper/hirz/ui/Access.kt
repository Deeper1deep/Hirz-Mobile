package com.deeper.hirz.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import com.deeper.hirz.R
import com.deeper.hirz.system.SystemAccess

/** Every access Hirz can ask for, with why it needs it and how to recover. */
enum class Access(
    @StringRes val title: Int,
    @StringRes val why: Int,
    @StringRes val recovery: Int,
    @DrawableRes val icon: Int,
) {
    ACCESSIBILITY(R.string.access_accessibility, R.string.access_accessibility_why, R.string.access_accessibility_help, R.drawable.ic_person),
    NOTIFICATION_ACCESS(R.string.access_listener, R.string.access_listener_why, R.string.access_listener_help, R.drawable.ic_bell),
    POST_NOTIFICATIONS(R.string.access_post, R.string.access_post_why, R.string.access_post_help, R.drawable.ic_info),
    LOCATION(R.string.access_location, R.string.access_location_why, R.string.access_location_help, R.drawable.ic_place),
    BATTERY(R.string.access_battery, R.string.access_battery_why, R.string.access_battery_help, R.drawable.ic_battery),
    ADMIN(R.string.access_admin, R.string.access_admin_why, R.string.access_admin_help, R.drawable.ic_shield);

    fun granted(context: Context): Boolean = when (this) {
        ACCESSIBILITY -> SystemAccess.isAccessibilityEnabled(context)
        NOTIFICATION_ACCESS -> NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        POST_NOTIFICATIONS -> NotificationManagerCompat.from(context).areNotificationsEnabled()
        LOCATION -> SystemAccess.hasLocation(context)
        BATTERY -> SystemAccess.isBatteryExempt(context)
        ADMIN -> SystemAccess.isDeviceAdmin(context)
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun appDetailsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))

/**
 * Returns the action that asks for an access. A runtime permission the system
 * will no longer prompt for falls through to Hirz's page in system settings.
 */
@Composable
fun rememberAccessRequest(onResult: () -> Unit = {}): (Access) -> Unit {
    val context = LocalContext.current

    fun afterDenied(permission: String) {
        val activity = context.findActivity() ?: return
        if (!activity.shouldShowRequestPermissionRationale(permission)) {
            Session.openSystem(context, appDetailsIntent(context))
        }
    }

    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.none { it }) afterDenied(Manifest.permission.ACCESS_FINE_LOCATION)
        onResult()
    }
    val post = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted && Build.VERSION.SDK_INT >= 33) afterDenied(Manifest.permission.POST_NOTIFICATIONS)
        onResult()
    }

    return { access ->
        when (access) {
            Access.ACCESSIBILITY -> Session.openSystem(context, SystemAccess.accessibilitySettings(context))
            Access.NOTIFICATION_ACCESS -> Session.openSystem(context, SystemAccess.notificationSettings(context))
            Access.POST_NOTIFICATIONS ->
                if (Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                ) {
                    Session.beginSystemTrip()
                    post.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    Session.openSystem(context, appDetailsIntent(context))
                }
            Access.LOCATION -> {
                Session.beginSystemTrip()
                location.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                )
            }
            Access.BATTERY -> Session.openSystem(context, SystemAccess.batterySettings(context))
            Access.ADMIN -> Session.openSystem(context, SystemAccess.deviceAdminIntent(context))
        }
    }
}
