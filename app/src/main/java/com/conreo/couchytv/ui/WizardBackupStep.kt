package com.conreo.couchytv.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BackupDocument
import com.conreo.couchytv.data.ConfigBackup
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.NeedTelegramLogin
import com.conreo.couchytv.data.TelegramCloudBackup
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WizardBackupStep(
    store: ConfigStore,
    config: LauncherConfig,
    restoring: Boolean,
    restored: Boolean,
    canContinue: Boolean,
    onRestored: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val cloud = remember(context) { TelegramCloudBackup.get(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var auth by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var backupRequested by rememberSaveable { mutableStateOf(false) }
    val waitingForReview = !canContinue && restoring
    BackHandler(enabled = busy || waitingForReview) {}
    suspend fun apply(backup: BackupDocument) {
        store.restore(backup, completeSetup = false)
        onRestored()
        message = R.string.toast_config_loaded
    }
    fun runOperation(failure: Int, work: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                work()
            } catch (_: NeedTelegramLogin) {
                auth = true
            } catch (_: TimeoutCancellationException) {
                message = failure
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                message = failure
            } finally {
                busy = false
            }
        }
    }
    fun cloudBackup() {
        if (!restoring) backupRequested = true
        if (!cloud.isConfigured()) {
            message = R.string.wizard_cloud_unavailable
            return
        }
        runOperation(if (restoring) R.string.toast_cloud_load_fail else R.string.toast_cloud_save_fail) {
            if (restoring) {
                val backup = cloud.loadConfig()
                if (backup != null) apply(backup)
                else message = R.string.toast_cloud_load_missing
            } else {
                cloud.saveConfig(store.portableBackup())
                saved = true
                message = R.string.toast_config_saved_cloud
            }
        }
    }
    fun loadDocument(document: Uri?) {
        if (document != null) runOperation(R.string.toast_config_bad) {
            val backup = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(document)?.use(ConfigBackup::readDocument)
            } ?: throw IOException("Missing backup document")
            apply(backup)
        }
    }
    val localLoad = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument(), ::loadDocument)
    val alternativeLoad = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), ::loadDocument)
    fun hasRealFilePicker(action: String): Boolean {
        val picker = Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json")
        // Some Android TV builds resolve document intents to a framework stub that
        // closes immediately. Treat the stub as unavailable.
        return picker.resolveActivity(context.packageManager)?.packageName?.endsWith(".frameworkpackagestubs") == false
    }
    fun loadDefaultFile() = runOperation(R.string.toast_no_picker) {
        val backup = withContext(Dispatchers.IO) {
            ConfigStore.defaultLocalFile().inputStream().use(ConfigBackup::readDocument)
        }
        apply(backup)
    }
    val localSave = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { document: Uri? ->
        if (document != null) runOperation(R.string.toast_config_save_failed) {
            val text = ConfigBackup.encode(store.portableBackup())
            withContext(Dispatchers.IO) {
                val stream = context.contentResolver.openOutputStream(document, "wt") ?: throw IOException("Missing output stream")
                stream.bufferedWriter().use { it.write(text) }
            }
            saved = true
            message = R.string.toast_config_saved
        }
    }
    val focus = initialFocus()
    Text(stringResource(if (restoring) R.string.item_load_config else R.string.wizard_review_backup), style = MaterialTheme.typography.titleLarge)
    if (!restoring) {
        Text(stringResource(R.string.wizard_backup_help), style = MaterialTheme.typography.bodyMedium)
        val mode = listOf(R.string.mode_carousel, R.string.mode_grid, R.string.mode_dock)
        val wallpaper = when {
            config.useBuiltinAerials -> R.string.builtin_aerials
            config.useVideoWallpaper -> R.string.pick_video
            config.useCustomWallpaper -> R.string.pick_photo
            else -> R.string.color_gradient
        }
        Text(
            listOf(stringResource(mode[config.layout.coerceIn(mode.indices)]), stringResource(wallpaper))
                .joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    SettingsItem(
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        enabled = !busy && !waitingForReview,
        onClick = {
            if (restoring) {
                try {
                    when {
                        hasRealFilePicker(Intent.ACTION_OPEN_DOCUMENT) -> localLoad.launch(arrayOf("application/json", "*/*"))
                        hasRealFilePicker(Intent.ACTION_GET_CONTENT) -> alternativeLoad.launch("application/json")
                        else -> loadDefaultFile()
                    }
                } catch (_: ActivityNotFoundException) { loadDefaultFile() }
            } else {
                backupRequested = true
                runOperation(R.string.toast_config_save_failed) {
                    try {
                        store.exportTo(ConfigStore.defaultLocalFile())
                        saved = true
                        message = R.string.toast_config_saved_local
                    } catch (_: IOException) {
                        localSave.launch(ConfigStore.LOCAL_FILE)
                    } catch (_: SecurityException) {
                        localSave.launch(ConfigStore.LOCAL_FILE)
                    }
                }
            }
        },
        headlineContent = { Text(stringResource(if (restoring) R.string.item_load_local else R.string.item_save_local)) },
    )
    SettingsItem(
        enabled = !busy && !waitingForReview,
        onClick = ::cloudBackup,
        headlineContent = { Text(stringResource(if (restoring) R.string.item_load_cloud else R.string.item_save_cloud)) },
    )
    val status = if (busy) R.string.smart_home_loading else message ?: if (restoring && restored) R.string.toast_config_loaded else null
    status?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium) }
    if (!restoring && backupRequested && !saved) {
        SettingsButton(onClick = { backupRequested = false }, enabled = !busy) { Text(stringResource(R.string.wizard_skip_backup)) }
    }
    WizardNavigation(
        back = { if (!busy && !waitingForReview) onBack() },
        nextEnabled = !busy && canContinue && if (restoring) restored else !backupRequested || saved,
        onNext = onNext,
    )
    if (auth) TelegramAuthDialog(backup = cloud, onSuccess = { auth = false; cloudBackup() }, onDismiss = { auth = false })
}
