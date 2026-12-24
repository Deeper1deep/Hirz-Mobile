package com.deeper.hirz.admin

import android.app.admin.DeviceAdminReceiver

/**
 * Exists only so Hirz can be a device admin: a small deterrent against a quick
 * uninstall. It never locks the screen, wipes anything or reads data.
 */
class HirzDeviceAdminReceiver : DeviceAdminReceiver()
