package com.deeper.hirz.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    /** ApplicationInfo.CATEGORY_*, as the app declares it; -1 when it declares none. */
    val category: Int = -1,
)

/**
 * Every app the user can actually open, minus Hirz itself.
 */
fun loadInstalledApps(context: Context): List<InstalledApp> {
    val manager = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = manager.queryIntentActivities(intent, 0)
    val seen = mutableSetOf<String>()
    return resolved.mapNotNull { info ->
        val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
        if (packageName == context.packageName) return@mapNotNull null
        if (!seen.add(packageName)) return@mapNotNull null
        runCatching {
            InstalledApp(
                packageName = packageName,
                label = info.loadLabel(manager).toString(),
                icon = info.loadIcon(manager),
                category = info.activityInfo.applicationInfo?.category ?: -1,
            )
        }.getOrNull()
    }.sortedBy { it.label }
}

fun appLabel(context: Context, packageName: String): String = runCatching {
    val manager = context.packageManager
    manager.getApplicationLabel(manager.getApplicationInfo(packageName, 0)).toString()
}.getOrDefault(packageName)

fun appIcon(context: Context, packageName: String): Drawable? = runCatching {
    context.packageManager.getApplicationIcon(packageName)
}.getOrNull()

fun isInstalled(context: Context, packageName: String): Boolean = runCatching {
    context.packageManager.getApplicationInfo(packageName, 0)
    true
}.getOrDefault(false)

@Suppress("unused")
fun PackageManager.launchablePackages(): Set<String> =
    queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .mapNotNull { it.activityInfo?.packageName }
        .toSet()
