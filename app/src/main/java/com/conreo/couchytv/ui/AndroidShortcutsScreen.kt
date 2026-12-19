package com.conreo.couchytv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import kotlinx.coroutines.launch

@Composable
internal fun AndroidShortcutsScreen() {
    val context = LocalContext.current
    val fireTv = Actions.isFireTv(context)
    val ambient = fireTv && Actions.hasFireAmbientSettings(context)
    val keyboardSettingsAvailable = !fireTv || Actions.hasFireTvKeyboardSettings(context)
    val focus = initialFocus()
    val scope = rememberCoroutineScope()
    var restarting by remember { mutableStateOf(false) }
    var choosingTimeout by remember { mutableStateOf(false) }
    SettingsPage {
        SettingsTitle(stringResource(if (fireTv) R.string.fire_tv_shortcuts else R.string.android_shortcuts))
        SettingsItem(
            onClick = { Actions.openScreenPositionSettings(context) },
            headlineContent = { Text(stringResource(if (fireTv) R.string.fire_tv_calibrate_display else R.string.screen_resize)) },
            supportingContent = if (fireTv) ({ Text(stringResource(R.string.fire_tv_calibrate_path)) }) else null,
            leadingContent = { Icon(AppIcons.Display, contentDescription = null) },
            modifier = Modifier.focusRequester(focus),
        )
        SettingsItem(
            onClick = { Actions.openGboardLanguages(context) },
            enabled = keyboardSettingsAvailable,
            headlineContent = { Text(stringResource(R.string.shortcut_keyboard_languages)) },
            supportingContent = if (!keyboardSettingsAvailable) {
                { Text(stringResource(R.string.fire_tv_keyboard_unavailable)) }
            } else null,
            leadingContent = { Icon(AppIcons.Language, contentDescription = null) },
        )
        SettingsItem(
            onClick = { Actions.openScreensaverSettings(context) },
            headlineContent = { Text(stringResource(if (ambient) R.string.fire_tv_ambient else R.string.shortcut_screensaver)) },
            supportingContent = if (fireTv && !ambient) ({ Text(stringResource(R.string.fire_tv_screensaver_path)) }) else null,
            leadingContent = { Icon(AppIcons.WeatherMoon, contentDescription = null) },
        )
        SettingsItem(
            onClick = {
                if (!Actions.openPowerTimeoutSettings(context)) {
                    if (fireTv) Actions.toast(context, context.getString(R.string.fire_tv_timeout_unavailable))
                    else choosingTimeout = true
                }
            },
            headlineContent = {
                Text(stringResource(if (ambient) R.string.fire_tv_ambient_timeout else R.string.shortcut_power_timeout))
            },
            supportingContent = if (ambient) ({ Text(stringResource(R.string.fire_tv_ambient_timeout_path)) }) else null,
            leadingContent = { Icon(AppIcons.Bolt, contentDescription = null) },
        )
        SettingsItem(
            enabled = !restarting,
            onClick = if (fireTv) ({ Actions.openFireTvDeviceSettings(context) }) else ({
                restarting = true
                scope.launch {
                    try {
                        Actions.restartDevice(context)
                    } finally {
                        restarting = false
                    }
                }
            }),
            headlineContent = { Text(stringResource(R.string.shortcut_restart)) },
            supportingContent = if (fireTv) ({ Text(stringResource(R.string.fire_tv_restart_path)) }) else null,
            leadingContent = { Icon(AppIcons.Refresh, contentDescription = null) },
        )
    }
    if (choosingTimeout) AndroidPowerTimeoutDialog(onDismiss = { choosingTimeout = false })
}
