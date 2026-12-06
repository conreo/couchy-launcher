package com.conreo.couchytv

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import android.view.inputmethod.InputMethodManager
import com.conreo.couchytv.data.AdbShellResult
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.LocalAdb
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException

object Actions {
    private const val FIRE_TV_FEATURE = "amazon.hardware.fire_tv"
    internal fun isFireTv(context: Context): Boolean =
        context.packageManager.hasSystemFeature(FIRE_TV_FEATURE)

    private fun launchIntent(context: Context, pkg: String): Intent? {
        val pm = context.packageManager
        return pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
    }

    fun toast(context: Context, msg: String) {
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun launchApp(context: Context, pkg: String) {
        val intent = launchIntent(context, pkg)
        if (intent != null) {
            runCatching { context.startActivity(intent) }
                .onSuccess { BetaDiagnostics.event("App launch intent dispatched") }
                .onFailure {
                    BetaDiagnostics.failure("App launch", it)
                    toast(context, context.getString(R.string.toast_cannot_open))
                }
        } else {
            BetaDiagnostics.event("App launch unavailable: no launchable activity")
            toast(context, context.getString(R.string.toast_no_launchable))
        }
    }

    fun openAppInfo(context: Context, pkg: String) {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:$pkg")
                )
            )
        }
    }

    internal fun uninstallIntent(pkg: String): Intent =
        Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null))
            .putExtra(Intent.EXTRA_RETURN_RESULT, true)

    internal enum class CloseResult { Complete, Stopped, AdbUnavailable, Unavailable }

    internal suspend fun closeAndClearCache(context: Context, pkg: String): CloseResult {
        val command = closeCacheCommand(pkg) ?: return CloseResult.Unavailable
        if (pkg == context.packageName || !isInstalled(context, pkg)) return CloseResult.Unavailable
        return try {
            closeCacheResult(LocalAdb(context).shell(command))
        } catch (_: IOException) {
            CloseResult.AdbUnavailable
        } catch (_: TimeoutCancellationException) {
            CloseResult.AdbUnavailable
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            CloseResult.Unavailable
        }
    }

    internal suspend fun restartDevice(context: Context) = runAdbPowerAction(context, "restart") { reboot() }

    internal suspend fun turnOffDevice(context: Context) = runAdbPowerAction(context, "shutdown") {
        val result = shell("svc power shutdown")
        result.exitCode == 0 && result.output.isBlank()
    }

    private suspend fun runAdbPowerAction(context: Context, action: String, run: suspend LocalAdb.() -> Boolean) {
        val error = try {
            if (run(LocalAdb(context))) return
            R.string.recommended_action_failed
        } catch (_: IOException) {
            R.string.adb_enable_required
        } catch (_: TimeoutCancellationException) {
            R.string.adb_enable_required
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            BetaDiagnostics.failure("Android power action $action", error)
            R.string.recommended_action_failed
        }
        toast(context, context.getString(error))
    }

    internal fun closeCacheResult(result: AdbShellResult): CloseResult {
        val lines = result.output.lineSequence().map(String::trim).toSet()
        if ("COUCHY_STOPPED" !in lines) return CloseResult.Unavailable
        return if (result.exitCode == 0 && "Success" in lines) CloseResult.Complete else CloseResult.Stopped
    }

    internal fun closeCacheCommand(pkg: String): String? {
        if (!packageName.matches(pkg)) return null
        val permission = "android.permission.INTERNAL_DELETE_CACHE_FILES"
        // Some firmware advertises cache-only but silently ignores it for the shell UID.
        return """
            am force-stop --user current $pkg || exit 1
            echo COUCHY_STOPPED
            pm help | grep -Fq -- --cache-only || exit 1
            if [ "${'$'}(id -u)" = 2000 ] && pm list permissions | grep -Fxq 'permission:$permission'; then
                dumpsys package com.android.shell | grep -Fq '$permission: granted=true' || exit 1
            fi
            timeout -k 1 8 pm clear --user current --cache-only $pkg
        """.trimIndent()
    }

    private val packageName = Regex("[a-zA-Z0-9_]+(?:\\.[a-zA-Z0-9_]+)+")

    fun openScreenPositionSettings(context: Context) {
        if (isFireTv(context)) {
            if (!openFireTvSection(context, "com.amazon.device.settings.action.VIDEO_OVERSCAN")) openSystemSettings(context)
            return
        }
        val amlogicDisplaySettings = Intent().setClassName(
            "com.droidlogic.tv.settings", "com.droidlogic.tv.settings.more.MorePrefFragmentActivity",
        )
        if (tryOpenSettings(context, amlogicDisplaySettings) ||
            tryOpenSettings(context, Intent(Settings.ACTION_DISPLAY_SETTINGS))
        ) return
        openSystemSettings(context)
    }

    fun openGboardLanguages(context: Context) {
        if (isFireTv(context)) {
            val intent = fireTvKeyboardSettingsIntent(context)
            if (intent == null || !tryOpenSettings(context, intent)) {
                toast(context, context.getString(R.string.fire_tv_keyboard_unavailable))
            }
            return
        }
        val gboard = context.getSystemService(InputMethodManager::class.java)
            ?.inputMethodList?.firstOrNull { it.packageName == "com.google.android.inputmethod.latin" }
        if (gboard != null) {
            val languageSettings = Intent("android.view.inputmethod.action.IME_LANGUAGE_SETTINGS").setPackage(gboard.packageName)
            val subtypes = Intent(Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS)
                .putExtra(Settings.EXTRA_INPUT_METHOD_ID, gboard.id)
            if (tryOpenSettings(context, languageSettings) || tryOpenSettings(context, subtypes)) return
        }
        if (!tryOpenSettings(context, Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))) openSystemSettings(context)
    }

    internal fun hasFireTvKeyboardSettings(context: Context): Boolean = fireTvKeyboardSettingsIntent(context) != null

    private fun fireTvKeyboardSettingsIntent(context: Context): Intent? {
        val stock = context.getSystemService(InputMethodManager::class.java)
            ?.inputMethodList?.firstOrNull { it.packageName == "com.amazon.tv.ime" } ?: return null
        val settings = stock.settingsActivity ?: return null
        val intent = Intent().setClassName(stock.packageName, settings)
        val activity = intent.resolveActivityInfo(context.packageManager, 0) ?: return null
        if (!activity.exported) return null
        val permission = activity.permission
        if (permission != null && context.checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) return null
        return intent
    }

    fun openScreensaverSettings(context: Context) {
        if (isFireTv(context)) {
            if (!tryOpenSettings(context, fireAmbientSettingsIntent()) &&
                !openFireTvSection(context, Settings.ACTION_DREAM_SETTINGS)
            ) openSystemSettings(context)
            return
        }
        val tvPicker = Intent().setClassName(
            "com.android.tv.settings", "com.android.tv.settings.device.display.daydream.DaydreamActivity"
        )
        if (tryOpenSettings(context, Intent(Settings.ACTION_DREAM_SETTINGS)) ||
            tryOpenSettings(context, tvPicker) ||
            tryOpenSettings(context, Intent("com.google.android.tv.settings.ambient").setPackage("com.android.tv.settings"))
        ) return
        openSystemSettings(context)
    }

    /** The TV can expose a native timeout activity on vendor firmware. */
    fun openPowerTimeoutSettings(context: Context): Boolean {
        val action = "android.settings.ENERGY_SAVER_SETTINGS"
        if (!isFireTv(context)) return tryOpenSettings(context, Intent(action))
        return tryOpenSettings(context, fireAmbientSettingsIntent()) || openFireTvSection(context, action)
    }

    internal fun hasFireAmbientSettings(context: Context): Boolean =
        fireAmbientSettingsIntent().resolveActivity(context.packageManager) != null

    private fun fireAmbientSettingsIntent() =
        Intent("com.amazon.tv.ftvambient.action.SETTINGS").setPackage("com.amazon.tv.ftvambient")

    internal fun openFireTvDeviceSettings(context: Context) {
        if (!openFireTvSection(context, "com.amazon.device.settings.action.DEVICE")) openSystemSettings(context)
    }

    private fun tryOpenSettings(context: Context, intent: Intent): Boolean {
        val route = intent.action ?: intent.component?.shortClassName.orEmpty()
        return try {
            context.startActivity(intent)
            BetaDiagnostics.event("Android shortcut opened route=$route")
            true
        } catch (error: ActivityNotFoundException) {
            BetaDiagnostics.failure("Android shortcut $route", error)
            false
        } catch (error: SecurityException) {
            BetaDiagnostics.failure("Android shortcut $route", error)
            false
        }
    }

    fun openDebuggingSettings(context: Context) {
        if (settingsIntents(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).none { tryOpenSettings(context, it) }) {
            openSystemSettings(context)
        }
    }

    fun openSystemSettings(context: Context) {
        if (settingsIntents(context, Settings.ACTION_SETTINGS).none { tryOpenSettings(context, it) }) {
            toast(context, context.getString(R.string.toast_cannot_open))
        }
    }

    internal fun settingsIntents(context: Context, action: String): List<Intent> {
        if (!isFireTv(context)) return listOf(action, Settings.ACTION_SETTINGS).distinct().map { Intent(it) }

        if (action == Settings.ACTION_SETTINGS) {
            // The generic action may bounce to Home or resolve to a CTS stub.
            return listOf(Intent().setClassName("com.amazon.tv.launcher", "com.amazon.tv.launcher.ui.MainSettingsActivity"))
        }

        val routes = listOf(action, Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_WIFI_SETTINGS).distinct()
        return routes.flatMap(::fireTvSectionIntents)
    }

    private fun fireTvSectionIntents(action: String): List<Intent> =
        listOf("com.amazon.tv.settings.v2", "com.amazon.tv.settings").map { Intent(action).setPackage(it) }

    private fun openFireTvSection(context: Context, action: String): Boolean =
        fireTvSectionIntents(action).any { tryOpenSettings(context, it) }

    fun openNetworkSettings(context: Context) {
        if (isFireTv(context)) {
            if (!openFireTvSection(context, Settings.ACTION_WIFI_SETTINGS)) openSystemSettings(context)
            return
        }
        runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
            .onFailure { openSystemSettings(context) }
    }

    fun openVpnSettings(context: Context) {
        runCatching { context.startActivity(Intent("android.settings.VPN_SETTINGS")) }
            .onFailure { openSystemSettings(context) }
    }

    /** AerialViews screensaver (github.com/theothernt/AerialViews) */
    const val AERIAL_PKG = "com.neilturner.aerialviews"

    fun isInstalled(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

    fun openAppStore(context: Context, pkg: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        }.onFailure {
            toast(context, context.getString(R.string.toast_no_store))
        }
    }

}
