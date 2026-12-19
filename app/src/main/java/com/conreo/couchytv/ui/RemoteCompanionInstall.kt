package com.conreo.couchytv.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.BuildConfig
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.RecommendedDownload
import com.conreo.couchytv.data.RemoteCompanion
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

private enum class CompanionInstallStep { Consent, AllowInstalls, Download, Installing, Failed }

@Composable
internal fun RemoteCompanionInstall(
    onInstalled: () -> Unit,
    onDismiss: () -> Unit,
    fireHome: Boolean = false,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val downloads = remember(context) { RemoteCompanion.downloads(context) }
    var step by rememberSaveable { mutableStateOf(CompanionInstallStep.Consent) }
    val minimumVersion = if (fireHome) RemoteCompanion.FIRE_HOME_VERSION else 1L
    val localTestApk = remember(context) { RemoteCompanion.hasLocalTestApk(context) }
    val inAppInstall = BuildConfig.GITHUB_UPDATES && !BuildConfig.DEBUG

    var installationDelivered by remember { mutableStateOf(false) }
    fun finishIfInstalled(): Boolean {
        if ((RemoteCompanion.installedPackage(context)?.longVersionCode ?: 0L) < minimumVersion) return false
        if (!installationDelivered) {
            installationDelivered = true
            onInstalled()
        }
        return true
    }

    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (!finishIfInstalled()) step = CompanionInstallStep.Consent
    }
    val unknownSources = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        step = if (context.packageManager.canRequestPackageInstalls()) CompanionInstallStep.Download
            else CompanionInstallStep.Consent
    }

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { finishIfInstalled() }
    }
    LaunchedEffect(step) {
        if (step != CompanionInstallStep.Download || finishIfInstalled()) return@LaunchedEffect
        try {
            val entry = RemoteCompanion.download
            if (!localTestApk) {
                downloads.enqueue(entry, appSpecific = true)
                withTimeout(120_000) {
                    var state = downloads.downloads(listOf(entry))[entry.key]
                    while (state is RecommendedDownload.Active) {
                        delay(350)
                        state = downloads.downloads(listOf(entry))[entry.key]
                    }
                    if (state != RecommendedDownload.Ready) throw IOException("Companion download failed")
                }
            }
            val intent = RemoteCompanion.installer(context, downloads, minimumVersion, localTestApk)
            lifecycle.withResumed {
                if (!finishIfInstalled()) {
                    step = CompanionInstallStep.Installing
                    installer.launch(intent.putExtra(Intent.EXTRA_RETURN_RESULT, true))
                }
            }
        } catch (error: TimeoutCancellationException) {
            step = CompanionInstallStep.Failed
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            BetaDiagnostics.failure("Remote companion setup", error)
            step = CompanionInstallStep.Failed
        }
    }

    val busy = step == CompanionInstallStep.Download || step == CompanionInstallStep.Installing
    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.widthIn(max = 480.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(if (fireHome) R.string.home_use_couchy else R.string.remote_access_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(when {
                    !inAppInstall -> R.string.remote_companion_manual
                    step == CompanionInstallStep.Failed -> R.string.recommended_download_failed
                    step == CompanionInstallStep.Download -> R.string.remote_companion_downloading
                    step == CompanionInstallStep.Installing -> R.string.recommended_install
                    fireHome -> R.string.fire_companion_required
                    else -> R.string.remote_companion_required
                }))
                val focus = initialFocus()
                if (inAppInstall && !busy && step != CompanionInstallStep.AllowInstalls) {
                    SettingsItem(
                        onClick = {
                            if (context.packageManager.canRequestPackageInstalls()) step = CompanionInstallStep.Download
                            else {
                                step = CompanionInstallStep.AllowInstalls
                                val packageSettings = Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                                val fireSettings = if (Actions.isFireTv(context)) {
                                    Actions.settingsIntents(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                                } else emptyList()
                                if ((listOf(packageSettings) + fireSettings).none {
                                    runCatching { unknownSources.launch(it) }.isSuccess
                                }) step = CompanionInstallStep.Failed
                            }
                        },
                        modifier = Modifier.focusRequester(focus),
                        headlineContent = { Text(stringResource(R.string.remote_companion_download)) },
                    )
                }
                if (!busy) {
                    SettingsItem(
                        onClick = onDismiss,
                        modifier = if (inAppInstall) Modifier else Modifier.focusRequester(focus),
                        headlineContent = { Text(stringResource(R.string.cancel)) },
                    )
                }
            }
        }
    }
}
