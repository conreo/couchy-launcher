package com.conreo.couchytv.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.BuildConfig
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppUpdate
import com.conreo.couchytv.data.AppUpdateChecks
import com.conreo.couchytv.data.AppUpdates
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.UpdateChannel
import com.conreo.couchytv.data.UpdateWizardRequest
import java.io.IOException
import java.text.NumberFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class UpdateCheckStatus(val message: Int) {
    Checking(R.string.update_checking),
    UpToDate(R.string.update_up_to_date),
    Failed(R.string.update_check_failed),
}

@Stable
internal class AppUpdatePrompt(
    private val context: Context,
    private val repository: AppUpdates,
    private val scope: CoroutineScope,
    private val channel: UpdateChannel,
) {
    private val preferences = context.applicationContext.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private val deferredKey = if (channel == UpdateChannel.Stable) "deferred_version" else "deferred_version_beta"
    private var deferred by mutableStateOf(preferences.getString(deferredKey, null))
    private var inFlight: Deferred<Result<AppUpdate?>>? = null
    private var latestKnown: AppUpdate? = null
    var checkStatus by mutableStateOf<UpdateCheckStatus?>(null)
        private set
    var available by mutableStateOf<AppUpdate?>(null)
        private set
    var visible by mutableStateOf(false)
        private set

    val shouldOffer: Boolean
        get() = available?.version?.let { it != deferred } == true && !visible

    fun open() { if (available != null) visible = true }

    fun checkNow() {
        if (checkStatus == UpdateCheckStatus.Checking) return
        checkStatus = UpdateCheckStatus.Checking
        scope.launch {
            checkOnline().fold(
                onSuccess = { update ->
                    latestKnown = update
                    if (!visible) available = update
                    checkStatus = if (update == null) UpdateCheckStatus.UpToDate else null
                    open()
                },
                onFailure = { checkStatus = UpdateCheckStatus.Failed },
            )
        }
    }

    fun acceptBackgroundResult(update: AppUpdate?) {
        latestKnown = update
        if (!visible && checkStatus != UpdateCheckStatus.Checking) {
            available = update
            if (update != null) checkStatus = null
        }
    }

    private suspend fun checkOnline(): Result<AppUpdate?> {
        // If a periodic check is already running, give the manual check its result too.
        val lookup = inFlight?.takeUnless { it.isCompleted } ?: scope.async {
            try {
                Result.success(AppUpdateChecks.check(context, repository, channel))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                BetaDiagnostics.event("Update check failed channel=$channel type=${error.javaClass.simpleName}")
                Result.failure(error)
            }
        }.also { inFlight = it }
        return lookup.await()
    }

    fun later() {
        deferred = available?.version
        preferences.edit().putString(deferredKey, deferred).apply()
        visible = false
        available = latestKnown
    }
}

@Composable
internal fun rememberAppUpdatePrompt(
    channel: UpdateChannel,
    homeIdle: Boolean,
): AppUpdatePrompt? = key(channel) {
    if (!BuildConfig.GITHUB_UPDATES) return@key null
    val context = LocalContext.current.applicationContext
    val focused = LocalWindowInfo.current.isWindowFocused
    val repository = remember(context) { AppUpdates(context) }
    val scope = rememberCoroutineScope()
    val prompt = remember(context, repository, scope) { AppUpdatePrompt(context, repository, scope, channel) }
    val supported by produceState(false, repository) {
        value = withContext(Dispatchers.IO) { repository.isSupported() }
    }
    LaunchedEffect(prompt, supported) {
        if (supported) AppUpdateChecks.results(context, channel).collect(prompt::acceptBackgroundResult)
    }
    LaunchedEffect(prompt.shouldOffer, focused, homeIdle) {
        if (focused && homeIdle && prompt.shouldOffer) prompt.open()
    }
    prompt.takeIf { supported }
}

@Composable
internal fun AppUpdateDialog(prompt: AppUpdatePrompt) {
    val update = prompt.available ?: return
    if (!prompt.visible) return
    val context = LocalContext.current
    val repository = remember(context) { AppUpdates(context) }
    val scope = rememberCoroutineScope()
    var status by remember(update) { mutableStateOf(UpdateStatus.Ready) }
    var progress by remember(update) { mutableStateOf(0) }
    var runWizard by rememberSaveable(update.version) { mutableStateOf(false) }
    var showReleaseNotes by remember(update) { mutableStateOf(false) }
    val locale = context.resources.configuration.locales[0]
    val percentFormat = remember(locale) { NumberFormat.getPercentInstance(locale) }

    val installer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            prompt.later()
        } else {
            UpdateWizardRequest.cancel(context, update.version)
            status = if (result.resultCode == android.app.Activity.RESULT_CANCELED) UpdateStatus.Ready
                else UpdateStatus.Failed
        }
    }

    fun downloadAndInstall() {
        val requestWizard = runWizard
        status = UpdateStatus.Downloading
        scope.launch {
            try {
                val apk = BetaDiagnostics.operation("Update APK download ${update.version}") {
                    repository.download(update) { progress = it }
                }
                if (!withContext(Dispatchers.IO) { UpdateWizardRequest.save(context, update.version, requestWizard) }) {
                    throw IOException("Could not save the update wizard choice")
                }
                status = UpdateStatus.Installing
                installer.launch(repository.installerIntent(apk))
                BetaDiagnostics.event("Update installer launched version=${update.version}")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                UpdateWizardRequest.cancel(context, update.version)
                BetaDiagnostics.failure("Update install flow", error)
                status = UpdateStatus.Failed
            }
        }
    }

    val unknownSourceSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (context.packageManager.canRequestPackageInstalls()) downloadAndInstall()
        else status = UpdateStatus.PermissionRequired
    }
    fun requestUpdate() {
        if (context.packageManager.canRequestPackageInstalls()) {
            downloadAndInstall()
        } else {
            status = UpdateStatus.PermissionRequired
            try {
                unknownSourceSettings.launch(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                )
            } catch (_: Exception) {
                // On TVs without that settings activity, the system installer owns the permission prompt.
                downloadAndInstall()
            }
        }
    }

    val installing = status == UpdateStatus.Installing || status == UpdateStatus.Downloading
    Dialog(onDismissRequest = { if (!installing) prompt.later() }) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.width(390.dp).padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SettingsControlGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.update_title),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    SettingsIconButton(
                        AppIcons.Info,
                        stringResource(R.string.update_release_notes),
                    ) { showReleaseNotes = true }
                }
                Text(stringResource(R.string.update_available, update.version, Formatter.formatShortFileSize(context, update.size)))
                val statusText = when (status) {
                    UpdateStatus.Ready, UpdateStatus.Installing -> null
                    UpdateStatus.Downloading -> stringResource(R.string.update_downloading, percentFormat.format(progress / 100.0))
                    UpdateStatus.PermissionRequired -> stringResource(R.string.update_permission)
                    UpdateStatus.Failed -> stringResource(R.string.update_failed)
                }
                if (statusText != null) Text(statusText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SettingsItem(
                    enabled = !installing,
                    onClick = { runWizard = !runWizard },
                    headlineContent = { Text(stringResource(R.string.update_run_customization_wizard)) },
                    trailingContent = { CheckMark(runWizard) },
                )
                val focus = initialFocus()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SettingsControlGap),
                    verticalAlignment = Alignment.CenterVertically) {
                    SettingsButton(onClick = prompt::later, modifier = Modifier.focusRequester(focus), enabled = !installing) {
                        Text(stringResource(R.string.update_later))
                    }
                    SettingsButton(onClick = ::requestUpdate, enabled = !installing) {
                        Text(stringResource(R.string.update_action))
                    }
                }
            }
        }
    }
    if (showReleaseNotes) ReleaseNotesDialog(update) { showReleaseNotes = false }
}

private enum class UpdateStatus { Ready, Downloading, Installing, PermissionRequired, Failed }
