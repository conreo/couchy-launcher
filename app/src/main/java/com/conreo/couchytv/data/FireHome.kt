package com.conreo.couchytv.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings

internal object FireHome {
    private const val STOCK_PACKAGE = "com.amazon.tv.launcher"
    private const val OLD_PACKAGE = "io.github.toolicious.homeonfire"
    private const val PERMISSION = "android.permission.WRITE_SECURE_SETTINGS"
    const val GRANT_COMMAND = "pm grant --user current ${RemoteCompanion.PACKAGE} $PERMISSION"
    private val endpoint = Uri.parse("content://${RemoteCompanion.PACKAGE}.fire-home")

    fun hasCompanion(context: Context): Boolean =
        (RemoteCompanion.installedPackage(context)?.longVersionCode ?: 0L) >= RemoteCompanion.FIRE_HOME_VERSION

    fun hasGrant(context: Context): Boolean =
        context.packageManager.checkPermission(PERMISSION, RemoteCompanion.PACKAGE) == PackageManager.PERMISSION_GRANTED

    fun oldServiceEnabled(context: Context): Boolean =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty().split(':').any { ComponentName.unflattenFromString(it)?.packageName == OLD_PACKAGE }

    fun isActive(context: Context): Boolean =
        remoteAccessibilityEnabled(context) && call(context, "status")?.getBoolean("enabled") == true

    fun setActive(context: Context, enabled: Boolean): Boolean =
        call(context, "set", Bundle().apply { putBoolean("enabled", enabled) })
            ?.getBoolean("enabled") == enabled

    private fun call(context: Context, method: String, extras: Bundle? = null): Bundle? =
        if (!hasCompanion(context)) null else runCatching {
            context.contentResolver.call(endpoint, method, null, extras)
        }.getOrNull()

    fun stockHomeIntent() = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        .setPackage(STOCK_PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
