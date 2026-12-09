package com.conreo.couchytv.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.FireHome
import com.conreo.couchytv.data.FireHomePhoneGuide
import com.conreo.couchytv.data.remoteAccessibilityEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FireHomeSetup(
    onBack: () -> Unit,
    saving: Boolean,
    openSettings: (String) -> Unit,
    onDone: () -> Unit,
    onSkip: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    val nativeAccessibility = remember(context) {
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).resolveActivity(context.packageManager)
            ?.className?.endsWith("CTSDummyIntentHandler") == false
    }
    var installed by remember(context) { mutableStateOf(FireHome.hasCompanion(context)) }
    var accessible by remember(context) { mutableStateOf(remoteAccessibilityEnabled(context)) }
    var granted by remember(context) { mutableStateOf(FireHome.hasGrant(context)) }
    var active by remember(context) { mutableStateOf(FireHome.isActive(context)) }
    var oldService by remember(context) { mutableStateOf(FireHome.oldServiceEnabled(context)) }
    var install by rememberSaveable { mutableStateOf(false) }
    var adbSetup by rememberSaveable { mutableStateOf(false) }
    var phoneStep by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }

    val collectDiagnostics = BetaDiagnostics.enabled
    LaunchedEffect(collectDiagnostics, installed, accessible, granted, active, oldService) {
        if (collectDiagnostics) {
            BetaDiagnostics.event(
                "Fire Home readiness companionInstalled=$installed accessibilityEnabled=$accessible " +
                    "permissionGranted=$granted couchyHomeActive=$active previousService=$oldService",
            )
        }
    }
    LaunchedEffect(context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                installed = FireHome.hasCompanion(context)
                accessible = remoteAccessibilityEnabled(context)
                granted = FireHome.hasGrant(context)
                active = FireHome.isActive(context)
                oldService = FireHome.oldServiceEnabled(context)
                delay(750)
            }
        }
    }
    fun activate() {
        busy = true
        message = null
        scope.launch {
            try {
                BetaDiagnostics.event("Fire Home activation requested")
                val activated = withContext(Dispatchers.IO) { FireHome.setActive(context, true) }
                BetaDiagnostics.event("Fire Home activation accepted=$activated")
                if (activated) onDone()
                else message = R.string.fire_companion_enable_failed
            } finally { busy = false }
        }
    }

    BackHandler(enabled = !install) {
        if (!busy && !saving) {
            if (phoneStep) { phoneStep = false; message = null }
            else if (adbSetup) adbSetup = false
            else onBack()
        }
    }
    if (install) {
        RemoteCompanionInstall(
            onInstalled = { installed = true; install = false },
            onDismiss = { install = false },
            fireHome = true,
        )
    }
    if (installed && phoneStep) {
        FireHomePhoneStep(
            granting = busy,
            message = message,
            onConfirm = {
                val hasGrant = FireHome.hasGrant(context)
                val ready = hasGrant || remoteAccessibilityEnabled(context)
                BetaDiagnostics.event("Fire Home phone step confirmed permissionGranted=$hasGrant ready=$ready")
                if (ready) {
                    granted = hasGrant
                    phoneStep = false
                    adbSetup = false
                    message = null
                } else message = R.string.fire_home_grant_pending
            },
            onSkip = onSkip,
            onBack = { phoneStep = false; message = null },
        )
        return
    }
    val focus = key(installed, accessible || granted, adbSetup) { initialFocus() }
    Text(stringResource(R.string.fire_companion_home_intro), color = Color.White)
    when {
        !installed -> SettingsItem(
            onClick = { install = true },
            enabled = !saving,
            modifier = Modifier.focusRequester(focus),
            headlineContent = { Text(stringResource(R.string.remote_companion_download)) },
            supportingContent = { Text(stringResource(R.string.fire_home_installer_done)) },
            leadingContent = { Icon(AppIcons.Download, null) },
        )
        accessible || granted -> SettingsItem(
            onClick = { if (active) onDone() else activate() },
            enabled = !busy && !saving,
            modifier = Modifier.focusRequester(focus),
            headlineContent = { Text(stringResource(if (active) R.string.done else R.string.home_use_couchy)) },
            leadingContent = { Icon(AppIcons.Home, null) },
        )
        adbSetup -> {
            SettingsItem(
                onClick = { openSettings(Settings.ACTION_DEVICE_INFO_SETTINGS) },
                modifier = Modifier.focusRequester(focus),
                headlineContent = { Text(stringResource(R.string.wizard_developer_options)) },
                supportingContent = { Text(stringResource(R.string.fire_home_developer_steps)) },
                leadingContent = { Icon(AppIcons.Info, null) },
            )
            SettingsItem(
                onClick = { openSettings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) },
                headlineContent = { Text(stringResource(R.string.fire_home_enable_adb)) },
                supportingContent = { Text(stringResource(R.string.fire_home_adb_steps)) },
                leadingContent = { Icon(AppIcons.Gear, null) },
            )
            SettingsItem(
                onClick = { phoneStep = true },
                headlineContent = { Text(stringResource(R.string.fire_home_phone_title)) },
                leadingContent = { Icon(AppIcons.Info, null) },
            )
        }
        else -> {
            if (nativeAccessibility) {
                SettingsItem(
                    onClick = { openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                    modifier = Modifier.focusRequester(focus),
                    headlineContent = { Text(stringResource(R.string.remote_open_accessibility)) },
                    supportingContent = { Text(stringResource(R.string.fire_companion_access_help)) },
                    leadingContent = { Icon(AppIcons.Gear, null) },
                )
            }
            SettingsItem(
                onClick = { adbSetup = true },
                modifier = if (nativeAccessibility) Modifier else Modifier.focusRequester(focus),
                headlineContent = { Text(stringResource(R.string.fire_home_phone_title)) },
                leadingContent = { Icon(AppIcons.Info, null) },
            )
        }
    }
    if (oldService) Text(stringResource(R.string.fire_companion_previous_service), color = Color.White)
    message?.let { Text(stringResource(it), color = Color.White) }
    SettingsButton(onClick = onSkip, enabled = !busy && !saving) { Text(stringResource(R.string.home_keep_current)) }
    SettingsButton(onClick = onBack, enabled = !busy && !saving) { Text(stringResource(R.string.back)) }
}

@Composable
private fun FireHomePhoneStep(
    granting: Boolean,
    message: Int?,
    onConfirm: () -> Unit,
    onSkip: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    var unavailable by remember { mutableStateOf(false) }
    LaunchedEffect(context) {
        try {
            withContext(Dispatchers.IO) {
                FireHomePhoneGuide.open(context)?.use { guide ->
                    val bitmap = encodeQrBitmap(guide.url)
                    withContext(Dispatchers.Main) { qr = bitmap }
                    guide.serve()
                }
            }
            unavailable = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            BetaDiagnostics.failure("Fire TV phone guide", error)
            qr = null
            unavailable = true
        }
    }
    val focus = initialFocus()
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        qr?.let {
            Image(
                it, stringResource(R.string.fire_companion_phone_qr),
                Modifier.size(188.dp).background(Color.White).padding(8.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.fire_home_phone_title), color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (unavailable) R.string.fire_home_phone_unavailable else R.string.fire_home_phone_instructions),
                color = Color.White,
            )
            Text("adb shell ${FireHome.GRANT_COMMAND}", color = Color.White, style = MaterialTheme.typography.bodySmall)
        }
    }
    if (granting) Text(stringResource(R.string.home_connecting), color = Color.White)
    else if (message != null) Text(stringResource(message), color = Color.White)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsButton(onClick = onConfirm, enabled = !granting, modifier = Modifier.focusRequester(focus)) {
            Text(stringResource(R.string.done))
        }
        SettingsButton(onClick = onSkip, enabled = !granting) { Text(stringResource(R.string.home_keep_current)) }
        SettingsButton(onClick = onBack, enabled = !granting) { Text(stringResource(R.string.back)) }
    }
}
