package com.conreo.couchytv.ui

import android.content.ActivityNotFoundException
import android.os.Build
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.BuildConfig
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.HomeAssistant
import com.conreo.couchytv.data.HomeAssistantAuthException
import com.conreo.couchytv.data.HomeAssistantCredentials
import com.conreo.couchytv.data.restoredHomeAssistantServer
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.LocalAdb
import com.conreo.couchytv.data.prepareRemoteAccessibility
import com.conreo.couchytv.data.RemoteCompanion
import com.conreo.couchytv.data.remoteAccessibilityEnabled
import com.conreo.couchytv.data.READ_TV_LISTINGS
import com.conreo.couchytv.data.SmbProfile
import com.conreo.couchytv.data.SmbProfiles
import com.conreo.couchytv.data.SmbSetup
import com.conreo.couchytv.data.WidgetKind
import com.conreo.couchytv.data.hasWallpaperVideoAccess
import com.conreo.couchytv.data.hasWallpaperMediaAccess
import com.conreo.couchytv.data.needsIndexedPhotoAccess
import com.conreo.couchytv.data.wallpaperMediaPermission
import com.conreo.couchytv.data.wallpaperMediaPermissions
import com.conreo.couchytv.data.needsIndexedVideoAccess
import com.conreo.couchytv.data.wallpaperVideoPermission
import com.conreo.couchytv.data.wallpaperVideoPermissions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl

private data class RestoredRuntimePermission(
    val name: String,
    @StringRes val label: Int,
    val required: (LauncherConfig) -> Boolean,
    val request: () -> Array<String> = { arrayOf(name) },
    val granted: (android.content.Context) -> Boolean = {
        it.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED
    },
)

// Add a rule here when an enabled backup setting requires another runtime permission.
private val restoredRuntimePermissions = listOf(
    RestoredRuntimePermission(
        READ_TV_LISTINGS,
        R.string.restore_permission_tv_listings,
        { it.appContentPreviewEnabled || it.widgets.visibleSlots.any { widget -> widget?.kind == WidgetKind.TopShelf } },
    ),
    RestoredRuntimePermission(
        wallpaperVideoPermission,
        R.string.wallpaper_folder_access,
        { BuildConfig.GITHUB_UPDATES && it.needsIndexedVideoAccess },
        request = ::wallpaperVideoPermissions,
        granted = { it.hasWallpaperVideoAccess() },
    ),
    RestoredRuntimePermission(
        wallpaperMediaPermission(photo = true),
        R.string.wallpaper_photo_access,
        { BuildConfig.GITHUB_UPDATES && (it.needsIndexedPhotoAccess || it.widgets.needsIndexedPhotoAccess) },
        request = { wallpaperMediaPermissions(photo = true) },
        granted = { it.hasWallpaperMediaAccess(photo = true) },
    ),
)

@Composable
internal fun RestorePermissionReview(
    config: LauncherConfig,
    onSmbChanged: suspend (SmbProfile?) -> Unit,
    onHomeAssistantPaired: suspend (HttpUrl) -> Unit,
    onFinished: suspend () -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    var smbReviewed by rememberSaveable { mutableStateOf(false) }
    val restoredSetup = remember { config.smbSetup }
    val restoredHomeServer = remember { config.restoredHomeAssistantServer() }
    var approved by rememberSaveable { mutableStateOf(false) }
    var attempted by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var inFlight by rememberSaveable { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        inFlight?.let {
            BetaDiagnostics.event("Restore permission result permission=$it granted=${results.values.any { granted -> granted }}")
            attempted = ArrayList(attempted + it)
        }
        inFlight = null
    }
    var accessibilityReviewed by rememberSaveable { mutableStateOf(false) }
    var adbReviewed by rememberSaveable { mutableStateOf(false) }
    var settingsInFlight by rememberSaveable { mutableStateOf(false) }
    val needsRemote = config.remoteButtons.enabled
    var companionReviewed by rememberSaveable { mutableStateOf(false) }
    var companionInstalled by remember(context, lifecycleState) { mutableStateOf(RemoteCompanion.isInstalled(context)) }
    val needsCompanion = needsRemote && !companionInstalled && !companionReviewed
    val accessibilityGranted = rememberRemoteAccessibilityEnabled(context)
    val needsAccessibility = needsRemote && companionInstalled && !accessibilityReviewed && !accessibilityGranted
    val needsRestrictedSettings = needsAccessibility && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val requiresAdb = (companionInstalled && config.remoteButtons.requiresAdbForActions()) || needsRestrictedSettings
    val adbAvailable by produceState<Boolean?>(if (requiresAdb) null else true, requiresAdb, lifecycleState) {
        if (lifecycleState == Lifecycle.State.RESUMED) {
            value = !requiresAdb || LocalAdb.isNetworkDebuggingAvailable()
        }
    }
    val needsAdb = requiresAdb && !adbReviewed && adbAvailable == false
    val specialSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        settingsInFlight = false
    }

    val missing = restoredRuntimePermissions.filter {
        it.required(config) && it.name !in attempted && !it.granted(context)
    }
    val next = missing.firstOrNull()

    LaunchedEffect(lifecycleState, approved, inFlight, next) {
        if (lifecycleState != Lifecycle.State.RESUMED || inFlight != null) return@LaunchedEffect
        if (next != null && approved) {
            inFlight = next.name
            BetaDiagnostics.event("Restore permission requested permission=${next.name}")
            launcher.launch(next.request())
        }
    }

    LaunchedEffect(lifecycleState, approved, next, inFlight, needsAccessibility, adbAvailable, needsAdb, settingsInFlight, needsCompanion) {
        if (!approved || next != null || inFlight != null || settingsInFlight || needsCompanion ||
            (requiresAdb && !adbReviewed && adbAvailable == null) ||
            lifecycleState != Lifecycle.State.RESUMED || (!needsAccessibility && !needsAdb)
        ) return@LaunchedEffect
        val intent = if (needsAdb) {
            adbReviewed = true
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        } else {
            if (remoteAccessibilityEnabled(context)) {
                accessibilityReviewed = true
                return@LaunchedEffect
            }
            if (needsRestrictedSettings && LocalAdb.isNetworkDebuggingAvailable()) {
                try {
                    val prepared = prepareRemoteAccessibility(context)
                    BetaDiagnostics.event("Restored remote Accessibility prepared=$prepared")
                } catch (timeout: TimeoutCancellationException) {
                    BetaDiagnostics.failure("Restored remote Accessibility preparation", timeout)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    BetaDiagnostics.failure("Restored remote Accessibility preparation", error)
                }
            }
            accessibilityReviewed = true
            if (remoteAccessibilityEnabled(context)) return@LaunchedEffect
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        }
        settingsInFlight = true
        try {
            specialSettings.launch(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                specialSettings.launch(Intent(Settings.ACTION_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                settingsInFlight = false
            }
        }
    }

    if (approved && next == null && inFlight == null && needsCompanion) {
        RemoteCompanionInstall(
            onInstalled = { companionInstalled = true; companionReviewed = true },
            onDismiss = { companionReviewed = true },
        )
    } else if (next == null && inFlight == null && !settingsInFlight &&
        (adbAvailable != null || adbReviewed) && !needsAccessibility && !needsAdb && !needsCompanion
    ) {
        if (!smbReviewed) {
            RestoredSmbReview(restoredSetup, onSmbChanged, onFinished = { smbReviewed = true })
        } else {
            RestoredHomeAssistantReview(restoredHomeServer, onHomeAssistantPaired, onFinished)
        }
    } else if ((missing.isNotEmpty() || needsAccessibility || needsAdb || needsCompanion) && !approved &&
        (!requiresAdb || adbAvailable != null)
    ) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        ) {
            Surface(shape = RoundedCornerShape(20.dp)) {
                Column(
                    Modifier.widthIn(max = 520.dp).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.restore_permissions_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.restore_permissions_body), style = MaterialTheme.typography.bodyMedium)
                    missing.forEach {
                        Text(stringResource(it.label), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (needsCompanion) {
                        Text(stringResource(R.string.remote_companion_required), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (needsAccessibility) {
                        Text(
                            stringResource(R.string.remote_access_required),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(stringResource(R.string.remote_access_description), style = MaterialTheme.typography.bodySmall)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Text(stringResource(R.string.remote_companion_restricted), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (needsAdb) {
                        val message = if (config.remoteButtons.vendorAdb && !needsRestrictedSettings) {
                            R.string.remote_restore_debugging
                        } else R.string.adb_enable_required
                        Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
                    }
                    val focus = initialFocus()
                    SettingsButton(onClick = { approved = true }, modifier = Modifier.focusRequester(focus)) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            }
        }
    }
}

@Composable
private fun RestoredSmbReview(
    setup: SmbSetup?,
    onSmbChanged: suspend (SmbProfile?) -> Unit,
    onFinished: suspend () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    var reconnect by rememberSaveable { mutableStateOf(false) }
    val stored by produceState<Pair<Boolean, SmbProfile?>?>(null, context, setup) {
        value = withContext(Dispatchers.IO) {
            val profile = runCatching { SmbProfiles.matching(context, setup) }.getOrElse { error ->
                BetaDiagnostics.failure("Restored SMB credentials read", error)
                null
            }
            (setup != null && profile?.verified != true) to profile
        }
    }
    val (needsReconnect, savedProfile) = stored ?: return
    if (!needsReconnect) {
        LaunchedEffect(lifecycleState) {
            if (lifecycleState == Lifecycle.State.RESUMED) onFinished()
        }
        return
    }
    var draftProfile by remember { mutableStateOf(savedProfile) }
    val dismiss: () -> Unit = { scope.launch { onFinished() } }

    Dialog(onDismissRequest = dismiss) {
        if (reconnect) {
            Surface(
                modifier = Modifier.widthIn(max = 520.dp).heightIn(max = 460.dp),
                shape = RoundedCornerShape(20.dp),
            ) {
                SmbSettings(
                    setup = draftProfile?.setup ?: setup,
                    profile = draftProfile,
                    focusPassword = savedProfile == null,
                    onChanged = { profile ->
                        onSmbChanged(profile)
                        draftProfile = profile
                        if (profile == null || profile.verified) onFinished()
                    },
                )
            }
        } else {
            Surface(shape = RoundedCornerShape(20.dp)) {
                Column(
                    Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.smb_setup), style = MaterialTheme.typography.titleMedium)
                    val message = if (savedProfile == null) R.string.smb_restore_password else R.string.smb_unverified
                    Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
                    val focus = initialFocus()
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingsButton(onClick = { reconnect = true }, modifier = Modifier.focusRequester(focus)) {
                            Text(stringResource(android.R.string.ok))
                        }
                        SettingsButton(onClick = dismiss) { Text(stringResource(R.string.update_later)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestoredHomeAssistantReview(
    server: HttpUrl?,
    onPaired: suspend (HttpUrl) -> Unit,
    onFinished: suspend () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    var needsSignIn by remember(server) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(server, lifecycleState) {
        if (lifecycleState != Lifecycle.State.RESUMED || needsSignIn != null) return@LaunchedEffect
        val required = server != null && withContext(Dispatchers.IO) {
            val saved = runCatching { HomeAssistantCredentials.read(context, server) }.getOrElse { failure ->
                BetaDiagnostics.failure("Restored Home Assistant credentials read", failure)
                null
            }
            if (saved == null) true else try {
                HomeAssistant(server, saved).validateSignIn()
                false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: HomeAssistantAuthException) {
                true
            } catch (failure: Exception) {
                // An unreachable server does not invalidate a locally saved sign-in.
                BetaDiagnostics.failure("Restored Home Assistant connection check", failure)
                false
            }
        }
        if (required) needsSignIn = true else onFinished()
    }
    if (needsSignIn == true && server != null) {
        SmartHomePairDialog(
            server = server,
            dismissLabel = R.string.update_later,
            onDismiss = { scope.launch { onFinished() } },
            onPaired = {
                scope.launch {
                    onPaired(server)
                    onFinished()
                }
            },
        )
    }
}
