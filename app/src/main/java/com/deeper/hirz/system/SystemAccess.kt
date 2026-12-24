package com.deeper.hirz.system

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.deeper.hirz.admin.HirzDeviceAdminReceiver
import com.deeper.hirz.service.HirzAccessibilityService

/**
 * Reads the real state of every permission Hirz needs, and opens the right
 * system screen for each one. No guessing, no fake "granted" labels.
 */
data class AccessState(
    val accessibility: Boolean,
    val notificationAccess: Boolean,
    val location: Boolean,
    val batteryExempt: Boolean,
    val deviceAdmin: Boolean,
) {
    val grantedCount: Int
        get() = listOf(accessibility, notificationAccess, location, batteryExempt, deviceAdmin)
            .count { it }
}

object SystemAccess {

    fun read(context: Context): AccessState = AccessState(
        accessibility = isAccessibilityEnabled(context),
        notificationAccess = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName),
        location = hasLocation(context),
        batteryExempt = isBatteryExempt(context),
        deviceAdmin = isDeviceAdmin(context),
    )

    fun isAccessibilityEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ).orEmpty()
        val expected = ComponentName(context, HirzAccessibilityService::class.java)
        return enabled.split(':').any { it.equals(expected.flattenToString(), ignoreCase = true) }
    }

    fun hasLocation(context: Context): Boolean =
        context.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

    fun isBatteryExempt(context: Context): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return power.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isDeviceAdmin(context: Context): Boolean {
        val manager = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return manager.isAdminActive(ComponentName(context, HirzDeviceAdminReceiver::class.java))
    }

    fun accessibilitySettings(context: Context): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun notificationSettings(context: Context): Intent =
        Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")

    fun batterySettings(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData(Uri.parse("package:" + context.packageName))

    fun deviceAdminIntent(context: Context): Intent =
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(
                DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                ComponentName(context, HirzDeviceAdminReceiver::class.java),
            )
            .putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Hirz asks for device admin so the app is harder to remove while protection is on.",
            )

    fun charging(context: Context): Boolean {
        val battery = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            ?: return false
        return battery.isCharging
    }
}

/**
 * The launcher entry is an activity-alias, so the icon can be taken away and
 * brought back without touching the app itself.
 */
object IconHider {
    fun setVisible(context: Context, visible: Boolean) {
        val alias = ComponentName(context, "com.deeper.hirz.LauncherAlias")
        val state = if (visible) {
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        runCatching {
            context.packageManager.setComponentEnabledSetting(
                alias,
                state,
                android.content.pm.PackageManager.DONT_KILL_APP,
            )
        }
    }
}
