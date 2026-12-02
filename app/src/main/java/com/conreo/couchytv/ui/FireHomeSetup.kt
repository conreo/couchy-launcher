package com.conreo.couchytv.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.BuildConfig
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.FireHome
import com.conreo.couchytv.data.FireHomePhoneGuide
import com.conreo.couchytv.data.LocalAdb
import com.conreo.couchytv.data.RecommendedApps
import com.conreo.couchytv.data.RecommendedDownload
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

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
    val entry = FireHome.companion
    val inAppInstall = BuildConfig.GITHUB_UPDATES && !BuildConfig.DEBUG
    val downloads = remember(context) { RecommendedApps(context, FireHome.RELEASES) }
    var installed by remember(context) { mutableStateOf(Actions.isInstalled(context, FireHome.PACKAGE)) }
    var official by remember(context) { mutableStateOf(installed && FireHome.isOfficial(context)) }
    var granted by remember(context) { mutableStateOf(official && FireHome.hasGrant(context)) }
    var debugging by remember { mutableStateOf<Boolean?>(null) }
    var waitingForInstallPermission by rememberSaveable { mutableStateOf(false) }
    var installing by rememberSaveable { mutableStateOf(false) }
    var granting by remember { mutableStateOf(false) }
    var phoneStep by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    val busy = saving || installing || granting

    LaunchedEffect(context, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                installed = Actions.isInstalled(context, FireHome.PACKAGE)
                official = installed && FireHome.isOfficial(context)
                granted = official && FireHome.hasGrant(context)
                debugging = LocalAdb.isNetworkDebuggingAvailable()
                if (official && !granted && debugging == true) phoneStep = true
                if (waitingForInstallPermission && context.packageManager.canRequestPackageInstalls()) {
                    waitingForInstallPermission = false
                    if (!installed) {
                        message = null
                        installing = true
                    }
                }
                delay(1_500)
            }
        }
    }

    val allowInstalls = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        // Fire OS may recreate Couchy before delivering the result. The resume check
        // handles permission changes even when the settings activity returns early.
    }
    LaunchedEffect(installing) {
        if (!installing) return@LaunchedEffect
        try {
            downloads.enqueue(entry, appSpecific = true)
            withTimeout(120_000) {
                var state = downloads.downloads(listOf(entry))[entry.key]
                while (state is RecommendedDownload.Active) {
                    delay(350)
                    state = downloads.downloads(listOf(entry))[entry.key]
                }
                if (state != RecommendedDownload.Ready) throw IOException("Home on Fire download failed")
            }
            val installer = FireHome.installer(context, downloads)
            lifecycle.withResumed {
                if (!Actions.isInstalled(context, FireHome.PACKAGE)) context.startActivity(installer)
            }
        } catch (_: TimeoutCancellationException) {
            message = R.string.recommended_download_failed
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            BetaDiagnostics.failure("Home on Fire download or install", error)
            message = if (error is IOException) R.string.recommended_download_failed else R.string.toast_cannot_open
        } finally {
            installing = false
        }
    }

    BackHandler { if (!busy) onBack() }
    if (official && phoneStep && (debugging == true || granted)) {
        FireHomePhoneStep(
            granting = granting,
            message = message,
            showLocalGrant = !granted,
            onLocalGrant = {
                message = null
                granting = true
                scope.launch {
                    try {
                        if (FireHome.grant(context)) granted = true
                        else message = R.string.fire_home_grant_failed
                    } catch (_: TimeoutCancellationException) {
                        message = R.string.fire_home_adb_external
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: IOException) {
                        BetaDiagnostics.failure("Home on Fire grant ADB", error)
                        message = R.string.fire_home_adb_external
                    } catch (error: Exception) {
                        BetaDiagnostics.failure("Home on Fire permission grant", error)
                        message = R.string.fire_home_grant_failed
                    } finally {
                        granting = false
                    }
                }
            },
            onConfirm = {
                granted = FireHome.isOfficial(context) && FireHome.hasGrant(context)
                if (granted) {
                    phoneStep = false
                    message = null
                } else {
                    message = R.string.fire_home_grant_pending
                }
            },
            onSkip = onSkip,
            onBack = onBack,
        )
        return
    }
    val showDebugSteps = !granted && debugging == false
    val focus = key(showDebugSteps, installed, granted) { initialFocus() }
    if (showDebugSteps) {
        SettingsItem(
            onClick = { openSettings(Settings.ACTION_DEVICE_INFO_SETTINGS) },
            enabled = !busy,
            modifier = Modifier.focusRequester(focus),
            headlineContent = { Text(stringResource(R.string.wizard_developer_options)) },
            supportingContent = { Text(stringResource(R.string.fire_home_developer_steps)) },
            leadingContent = { Icon(AppIcons.Info, null) },
        )
        SettingsItem(
            onClick = { openSettings(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS) },
            enabled = !busy,
            headlineContent = { Text(stringResource(R.string.fire_home_enable_adb)) },
            supportingContent = { Text(stringResource(R.string.fire_home_adb_steps)) },
            leadingContent = { Icon(AppIcons.Gear, null) },
        )
    }
    if (!installed) {
        SettingsItem(
            onClick = {
                message = null
                if (!inAppInstall) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(FireHome.RELEASES))) }
                        .onFailure { message = R.string.toast_cannot_open }
                } else if (context.packageManager.canRequestPackageInstalls()) {
                    waitingForInstallPermission = false
                    installing = true
                } else {
                    val unknownSources = Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"),
                    )
                    val developerSettings = Actions.settingsIntents(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                    message = R.string.fire_home_allow_install
                    waitingForInstallPermission = true
                    val opened = (listOf(unknownSources) + developerSettings).any { intent ->
                        runCatching { allowInstalls.launch(intent) }.isSuccess
                    }
                    if (!opened) waitingForInstallPermission = false
                }
            },
            enabled = !busy,
            modifier = if (showDebugSteps) Modifier else Modifier.focusRequester(focus),
            headlineContent = {
                Text(stringResource(if (inAppInstall) R.string.fire_home_install else R.string.fire_home_download))
            },
            supportingContent = { Text(stringResource(R.string.fire_home_installer_done)) },
            leadingContent = { Icon(AppIcons.Download, null) },
        )
    }
    if (granted) {
        SettingsItem(
            onClick = {
                if (FireHome.isOfficial(context) && FireHome.hasGrant(context)) onDone()
                else granted = false
            },
            enabled = !busy,
            modifier = Modifier.focusRequester(focus),
            headlineContent = { Text(stringResource(R.string.fire_home_open)) },
            supportingContent = { Text(stringResource(R.string.fire_home_handoff)) },
            leadingContent = { Icon(AppIcons.Home, null) },
        )
    }
    val status = when {
        granting -> R.string.home_connecting
        installing -> R.string.fire_home_downloading
        installed && !official -> R.string.fire_home_unverified
        else -> message
    }
    if (status != null) Text(stringResource(status), color = Color.White)
    SettingsButton(
        onClick = onSkip,
        enabled = !busy,
        modifier = if (!showDebugSteps && installed && !granted) {
            Modifier.focusRequester(focus)
        } else Modifier,
    ) { Text(stringResource(R.string.home_keep_current)) }
    SettingsButton(onClick = onBack, enabled = !busy) { Text(stringResource(R.string.back)) }
}

@Composable
private fun FireHomePhoneStep(
    granting: Boolean,
    message: Int?,
    showLocalGrant: Boolean,
    onLocalGrant: () -> Unit,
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
        } catch (error: IOException) {
            BetaDiagnostics.failure("Fire TV phone guide", error)
            unavailable = true
        }
    }
    val focus = initialFocus()
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        qr?.let {
            Image(
                it, stringResource(R.string.fire_home_phone_qr),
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
        if (showLocalGrant) {
            SettingsButton(onClick = onLocalGrant, enabled = !granting) {
                Text(stringResource(R.string.fire_home_try_on_tv))
            }
        }
        SettingsButton(onClick = onSkip, enabled = !granting) { Text(stringResource(R.string.home_keep_current)) }
        SettingsButton(onClick = onBack, enabled = !granting) { Text(stringResource(R.string.back)) }
    }
}
