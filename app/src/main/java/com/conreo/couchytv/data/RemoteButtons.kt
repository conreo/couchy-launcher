package com.conreo.couchytv.data

import android.content.Context
import android.provider.Settings
import android.view.KeyEvent
import androidx.annotation.StringRes
import com.conreo.couchytv.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable

@Serializable
enum class RemoteAction(@StringRes internal val label: Int) {
    App(R.string.remote_action_app),
    Mood(R.string.mood_mode),
    Weather(R.string.item_weather),
    SmartHome(R.string.smart_home),
    Settings(R.string.item_launcher_settings),
    AndroidSettings(R.string.item_android_settings),
    AndroidActions(R.string.remote_android_actions),
}

@Serializable
data class RemoteButton(
    val vendor: Boolean = false,
    val device: String,
    val code: Int,
    val scan: Int = 0,
) {
    internal fun valid() = device.isNotBlank() && device.length <= 256 && device.none(Char::isISOControl) &&
        scan >= 0 && if (vendor) VendorRemoteEvents.isSupported(code) && scan == 0
        else code in 0..0xffff && code !in protectedKeys && (code != 0 || scan > 0)

    internal fun label(): String =
        if (vendor) VendorRemoteEvents.keyName(code) ?: "0x" + code.toString(16)
        else if (code == 0) "0x" + scan.toString(16)
        else KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").replace('_', ' ')

    companion object {
        private val protectedKeys = setOf(
            KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_TV_POWER,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_SLEEP, KeyEvent.KEYCODE_WAKEUP, KeyEvent.KEYCODE_SOFT_SLEEP,
            KeyEvent.KEYCODE_VOICE_ASSIST, KeyEvent.KEYCODE_ASSIST,
        )

        internal fun from(event: KeyEvent): RemoteButton? {
            val input = event.device ?: return null
            if (input.isVirtual || event.isPrintingKey) return null
            return RemoteButton(device = input.descriptor, code = event.keyCode, scan = event.scanCode)
                .takeIf(RemoteButton::valid)
        }
    }
}

internal enum class RemotePressType(@StringRes val label: Int) {
    Single(R.string.remote_single_click),
    Double(R.string.remote_double_click),
    Long(R.string.remote_long_press),
}

@Serializable
enum class RemoteSystemAction(@StringRes internal val label: Int) {
    Restart(R.string.remote_android_restart),
    TurnOff(R.string.remote_android_turn_off),
    Sleep(R.string.remote_android_sleep),
    PowerMenu(R.string.remote_android_power_menu),
    Home(R.string.remote_android_home),
    Recents(R.string.remote_android_recents),
    TvInputs(R.string.tv_inputs),
}

@Serializable
data class RemoteAssignment(
    val action: RemoteAction,
    val app: String = "",
    val moodId: String = "",
    val moodQuery: String = "",
    val systemAction: RemoteSystemAction? = null,
) {
    internal fun valid(): Boolean {
        if ((action == RemoteAction.AndroidActions) != (systemAction != null)) return false
        return when (action) {
            RemoteAction.App -> app.length in 1..255 && PACKAGE_NAME.matches(app) && moodId.isEmpty() && moodQuery.isEmpty()
            RemoteAction.Mood -> app.isEmpty() && (moodId.isEmpty() || MOOD_ID.matches(moodId)) &&
                (moodQuery.isEmpty() || (moodId.isEmpty() && moodQuery.isNotBlank() &&
                    moodQuery.length <= MAX_MOOD_QUERY_LENGTH && moodQuery.none(Char::isISOControl)))
            else -> app.isEmpty() && moodId.isEmpty() && moodQuery.isEmpty()
        }
    }

    private companion object {
        val PACKAGE_NAME = Regex("""[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+""")
        val MOOD_ID = Regex("[a-z][a-z-]{0,39}")
    }
}

@Serializable
data class RemoteMapping(
    val button: RemoteButton,
    // Older backups store the single-click assignment in these two fields.
    val action: RemoteAction? = null,
    val app: String = "",
    val name: String = "",
    val doubleClick: RemoteAssignment? = null,
    val longPress: RemoteAssignment? = null,
    val moodId: String = "",
    val moodQuery: String = "",
    val systemAction: RemoteSystemAction? = null,
) {
    internal fun assignment(type: RemotePressType): RemoteAssignment? = when (type) {
        RemotePressType.Single -> action?.let { RemoteAssignment(it, app, moodId, moodQuery, systemAction) }
        RemotePressType.Double -> doubleClick
        RemotePressType.Long -> longPress
    }

    internal fun withAssignment(type: RemotePressType, assignment: RemoteAssignment?): RemoteMapping = when (type) {
        RemotePressType.Single -> copy(
            action = assignment?.action,
            app = assignment?.app.orEmpty(),
            moodId = assignment?.moodId.orEmpty(),
            moodQuery = assignment?.moodQuery.orEmpty(),
            systemAction = assignment?.systemAction,
        )
        RemotePressType.Double -> copy(doubleClick = assignment)
        RemotePressType.Long -> copy(longPress = assignment)
    }

    /** Null means wait for a possible second click before sending the single click. */
    internal fun releaseType(heldMs: Long, longPressTimeoutMs: Int, secondClick: Boolean): RemotePressType? = when {
        heldMs >= longPressTimeoutMs && longPress != null -> RemotePressType.Long
        secondClick -> RemotePressType.Double
        doubleClick == null -> RemotePressType.Single
        else -> null
    }

    internal val hasActions get() = action != null || doubleClick != null || longPress != null

    internal fun valid() = button.valid() && name.length <= MAX_REMOTE_BUTTON_NAME &&
        name.none(Char::isISOControl) && (action != null || (app.isEmpty() && moodId.isEmpty() && moodQuery.isEmpty() && systemAction == null)) &&
        RemotePressType.entries.all { assignment(it)?.valid() != false }
}

internal const val MAX_REMOTE_BUTTON_NAME = 100

@Serializable
data class RemoteButtonSettings(
    val enabled: Boolean = false,
    val vendorAdb: Boolean = false,
    val mappings: List<RemoteMapping> = emptyList(),
) {
    internal fun requiresAdbForActions(): Boolean = enabled && (vendorAdb || mappings.any { mapping ->
        RemotePressType.entries.any { type ->
            when (mapping.assignment(type)?.systemAction) {
                RemoteSystemAction.Restart, RemoteSystemAction.TurnOff -> true
                else -> false
            }
        }
    })

    /** Replace only the physical input, preserving the name, actions, and position. */
    internal fun withReplacementButton(original: RemoteButton, replacement: RemoteButton): RemoteButtonSettings? {
        if (original == replacement || !replacement.valid() || mappings.none { it.button == original }) return this
        if (mappings.any { it.button == replacement }) return null
        return copy(mappings = mappings.map { mapping ->
            if (mapping.button == original) mapping.copy(button = replacement) else mapping
        })
    }

    internal fun disableAndClearAssignments() = copy(
        enabled = false,
        mappings = mappings.map { mapping ->
            RemotePressType.entries.fold(mapping) { current, type -> current.withAssignment(type, null) }
        },
    )

    internal fun valid() = mappings.size <= MAX_REMOTE_MAPPINGS &&
        mappings.all(RemoteMapping::valid) && mappings.map { it.button }.distinct().size == mappings.size
}

internal const val MAX_REMOTE_MAPPINGS = 32

internal fun remoteAccessibilityEnabled(context: Context): Boolean {
    if (Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 0) return false
    val component = RemoteCompanion.ACCESSIBILITY_COMPONENT
    return Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        .orEmpty().split(':').any { android.content.ComponentName.unflattenFromString(it) == component } &&
        RemoteCompanion.isInstalled(context)
}

/** Prepare only this installation's restricted settings through the authorized local ADB session. */
internal suspend fun prepareRemoteAccessibility(context: Context): Boolean =
    RemoteCompanion.isInstalled(context) && LocalAdb(context).shell(
        "cmd appops set ${RemoteCompanion.PACKAGE} ACCESS_RESTRICTED_SETTINGS allow",
    ).exitCode == 0

internal fun remoteAppInfoIntent() = RemoteCompanion.settingsIntent("OPEN_APP_INFO")

internal fun remoteAccessibilityIntent() = RemoteCompanion.settingsIntent("OPEN_ACCESSIBILITY")

internal object RemoteButtonSession {
    class Capture(val vendor: Boolean)
    data class Captured(val capture: Capture, val button: RemoteButton)
    class Launch(val button: RemoteButton, val type: RemotePressType, val assignment: RemoteAssignment, val at: Long)

    val inSetupWizard = MutableStateFlow(false)
    val capture = MutableStateFlow<Capture?>(null)
    val captured = MutableStateFlow<Captured?>(null)
    val adbConnected = MutableStateFlow(false)
    val launch = MutableStateFlow<Launch?>(null)
}

/** ADB input paths change on reboot. Match the reported input device name and raw button code. */
internal class VendorRemoteEvents {
    private val devices = mutableMapOf<String, String>()
    private var announcedPath: String? = null

    fun parse(line: String): Pair<RemoteButton, Boolean>? {
        deviceLine.matchEntire(line)?.let {
            announcedPath = it.groupValues[1]
            devices.remove(it.groupValues[1])
            return null
        }
        nameLine.matchEntire(line)?.let {
            announcedPath?.let { path -> devices[path] = it.groupValues[1] }
            announcedPath = null
            return null
        }
        removeLine.matchEntire(line)?.let { devices.remove(it.groupValues[1]); return null }
        val match = keyLine.matchEntire(line) ?: return null
        val name = devices[match.groupValues[1]] ?: return null
        if (devices.values.count { it == name } != 1) return null
        val raw = match.groupValues[2]
        val code = raw.toIntOrNull(16) ?: linuxKeys[raw] ?: programmableKeys[raw] ?: return null
        // Explicit codes for remappable TV controls and the vendor-defined key range. Leave
        // navigation, power, voice, and keyboards alone even when the firmware omits labels.
        val button = RemoteButton(vendor = true, device = name, code = code)
        return button.takeIf(RemoteButton::valid)?.let { it to (match.groupValues[3] in setOf("DOWN", "00000001")) }
    }

    companion object {
        fun isSupported(code: Int) = code in programmableKeys.values || code in linuxKeys.values

        fun keyName(code: Int): String? =
            (linuxKeys.entries.firstOrNull { it.value == code } ?: programmableKeys.entries.firstOrNull { it.value == code })
                ?.key?.removePrefix("KEY_")?.replace('_', ' ')

        private val deviceLine = Regex("""add device \d+: (/dev/input/event\d+)""")
        private val removeLine = Regex("""remove device \d+: (/dev/input/event\d+)""")
        private val nameLine = Regex("""\s*name:\s*"([^"]{1,256})"\s*""")
        private val keyLine = Regex("""(/dev/input/event\d+):\s+EV_KEY\s+(\w{1,48})\s+(DOWN|UP|00000000|00000001)\s*""")
        // Linux uapi input-event-codes.h. getevent prints either names or numeric hex.
        private val programmableKeys =
            (1..10).associate { "KEY_F$it" to 58 + it } +
                mapOf("KEY_F11" to 87, "KEY_F12" to 88, "KEY_PROG1" to 148, "KEY_PROG2" to 149,
                    "KEY_PROG3" to 202, "KEY_PROG4" to 203) +
                (13..24).associate { "KEY_F$it" to 170 + it } +
                (1..30).associate { "KEY_MACRO$it" to 0x28f + it }
        private val linuxKeys = mapOf(
            "KEY_MENU" to 139, "KEY_PLAYPAUSE" to 164, "KEY_NEXTSONG" to 163, "KEY_PREVIOUSSONG" to 165,
            "KEY_REWIND" to 168, "KEY_FASTFORWARD" to 208, "KEY_PROGRAM" to 362, "KEY_EPG" to 365,
            "KEY_RED" to 398, "KEY_GREEN" to 399, "KEY_YELLOW" to 400, "KEY_BLUE" to 401,
            "KEY_CHANNELUP" to 402, "KEY_CHANNELDOWN" to 403, "KEY_APPSELECT" to 580,
            "KEY_VIDEO" to 393, "KEY_TV" to 377, "KEY_FAVORITES" to 364,
        )
    }
}
