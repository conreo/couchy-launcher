package com.conreo.couchytv.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LocalAdb
import com.conreo.couchytv.data.MAX_REMOTE_MAPPINGS
import com.conreo.couchytv.data.MAX_REMOTE_BUTTON_NAME
import com.conreo.couchytv.data.RemoteAction
import com.conreo.couchytv.data.RemoteAssignment
import com.conreo.couchytv.data.RemoteButton
import com.conreo.couchytv.data.RemoteButtonSession
import com.conreo.couchytv.data.RemoteButtonSettings
import com.conreo.couchytv.data.RemoteCompanion
import com.conreo.couchytv.data.RemoteMapping
import com.conreo.couchytv.data.RemotePressType
import com.conreo.couchytv.data.RemoteSystemAction
import com.conreo.couchytv.data.prepareRemoteAccessibility
import com.conreo.couchytv.data.remoteAccessibilityEnabled
import com.conreo.couchytv.data.remoteAccessibilityIntent
import com.conreo.couchytv.data.remoteAppInfoIntent
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun rememberRemoteAccessibilityEnabled(context: Context): Boolean {
    var enabled by remember(context) { mutableStateOf(remoteAccessibilityEnabled(context)) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                enabled = remoteAccessibilityEnabled(context)
            }
        }
        resolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES), false, observer,
        )
        resolver.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED), false, observer,
        )
        enabled = remoteAccessibilityEnabled(context)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return enabled
}

private enum class RemoteSetupStep { Preparing, Debugging, Retry, Accessibility }

private data class ButtonCapture(
    val request: RemoteButtonSession.Capture,
    val replacing: RemoteButton?,
)

@Composable
internal fun RemoteButtonSettingsScreen(
    settings: RemoteButtonSettings,
    apps: List<AppEntry>,
    store: ConfigStore,
    savedMoodQuery: String,
    hasTvInputs: Boolean,
    wizardFooter: (@Composable () -> Unit)? = null,
    onStartAccessibilitySetup: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.CREATED)
    val accessibilityGranted = rememberRemoteAccessibilityEnabled(context)
    val adbAvailable by produceState(false, settings.vendorAdb, lifecycleState) {
        value = settings.vendorAdb && LocalAdb.isNetworkDebuggingAvailable()
    }
    var capture by remember { mutableStateOf<ButtonCapture?>(null) }
    var naming by remember { mutableStateOf<RemoteButton?>(null) }
    var deleting by remember { mutableStateOf<RemoteButton?>(null) }
    var confirmDisable by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Pair<RemoteButton, RemotePressType>?>(null) }
    var captureFailed by remember { mutableStateOf(false) }
    // Setup can open system settings, so require a fresh user action after process death.
    var setupStep by remember { mutableStateOf<RemoteSetupStep?>(null) }
    var addAfterGrant by remember { mutableStateOf<ButtonCapture?>(null) }
    var companionInstall by rememberSaveable { mutableStateOf(false) }
    var companionInstalled by remember(context, lifecycleState) { mutableStateOf(RemoteCompanion.isInstalled(context)) }
    LaunchedEffect(accessibilityGranted, settings.enabled, lifecycleState) {
        if (accessibilityGranted && settings.enabled && lifecycleState == Lifecycle.State.RESUMED) {
            addAfterGrant?.let { capture = it }
            addAfterGrant = null
            setupStep = null
        }
    }
    val debuggingSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (setupStep == RemoteSetupStep.Debugging) setupStep = RemoteSetupStep.Preparing
    }
    LaunchedEffect(setupStep) {
        if (setupStep != RemoteSetupStep.Preparing) return@LaunchedEffect
        setupStep = if (!LocalAdb.isNetworkDebuggingAvailable()) {
            RemoteSetupStep.Debugging
        } else {
            try {
                if (prepareRemoteAccessibility(context)) RemoteSetupStep.Accessibility else RemoteSetupStep.Retry
            } catch (timeout: TimeoutCancellationException) {
                BetaDiagnostics.failure("Remote Accessibility setup", timeout)
                RemoteSetupStep.Retry
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                BetaDiagnostics.failure("Remote Accessibility setup", error)
                RemoteSetupStep.Retry
            }
        }
    }

    fun beginAccessibilitySetup() {
        if (!RemoteCompanion.isInstalled(context)) {
            companionInstall = true
            return
        }
        setupStep = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RemoteSetupStep.Preparing
        } else {
            RemoteSetupStep.Accessibility
        }
    }


    LaunchedEffect(onStartAccessibilitySetup != null) {
        onStartAccessibilitySetup?.invoke()
        if (onStartAccessibilitySetup != null && settings.enabled && !remoteAccessibilityEnabled(context)) {
            beginAccessibilitySetup()
        }
    }

    fun save(onSaved: () -> Unit = {}, transform: (RemoteButtonSettings) -> RemoteButtonSettings) {
        scope.launch {
            try {
                store.update { it.copy(remoteButtons = transform(it.remoteButtons)) }
                onSaved()
            } catch (_: IOException) {
                Actions.toast(context, context.getString(R.string.toast_config_save_failed))
            }
        }
    }

    fun openAccessibilitySettings() {
        try {
            context.startActivity(remoteAccessibilityIntent())
        } catch (_: ActivityNotFoundException) {
            Actions.openSystemSettings(context)
        }
    }

    fun captureButton(vendor: Boolean, replacing: RemoteButton? = null) {
        val request = ButtonCapture(RemoteButtonSession.Capture(vendor), replacing)
        captureFailed = false
        if (remoteAccessibilityEnabled(context)) {
            capture = request
        } else {
            addAfterGrant = request
            beginAccessibilitySetup()
        }
    }

    val controls: @Composable () -> Unit = {
        SettingsTitle(stringResource(R.string.remote_buttons))
        val focus = initialFocus()
        SettingsItem(
            onClick = {
                when {
                    settings.enabled && settings.mappings.any(RemoteMapping::hasActions) -> confirmDisable = true
                    settings.enabled -> save { it.copy(enabled = false) }
                    remoteAccessibilityEnabled(context) -> save { it.copy(enabled = true) }
                    else -> beginAccessibilitySetup()
                }
            },
            modifier = Modifier.focusRequester(focus),
            headlineContent = { Text(stringResource(R.string.remote_enable)) },
            supportingContent = { Text(stringResource(R.string.remote_access_description)) },
            trailingContent = { CheckMark(settings.enabled || setupStep != null) },
        )
        if (settings.enabled && !accessibilityGranted) {
            SettingsItem(
                onClick = ::beginAccessibilitySetup,
                headlineContent = { Text(stringResource(
                    if (companionInstalled) R.string.remote_open_accessibility else R.string.remote_companion_download,
                )) },
                supportingContent = { Text(stringResource(
                    if (companionInstalled) R.string.remote_access_required else R.string.remote_companion_required,
                )) },
            )
            if (companionInstalled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                SettingsItem(
                    onClick = {
                        try {
                            context.startActivity(remoteAppInfoIntent())
                        } catch (_: ActivityNotFoundException) {
                            Actions.openSystemSettings(context)
                        }
                    },
                    headlineContent = { Text(stringResource(R.string.remote_companion_app_info)) },
                    supportingContent = { Text(stringResource(R.string.remote_companion_restricted)) },
                )
            }
        }
        SettingsItem(
            enabled = settings.enabled,
            onClick = { save { it.copy(vendorAdb = !it.vendorAdb) } },
            headlineContent = { Text(stringResource(R.string.remote_vendor_adb)) },
            supportingContent = { Text(stringResource(R.string.remote_vendor_description)) },
            trailingContent = { CheckMark(settings.vendorAdb) },
        )
        if (settings.enabled && settings.vendorAdb && !adbAvailable) {
            SettingsItem(
                onClick = { Actions.openDebuggingSettings(context) },
                headlineContent = { Text(stringResource(R.string.remote_open_debugging)) },
                supportingContent = { Text(stringResource(R.string.adb_enable_required)) },
            )
        }
        val canAdd = settings.enabled && settings.mappings.size < MAX_REMOTE_MAPPINGS
        SettingsItem(
            enabled = canAdd,
            onClick = { captureButton(vendor = false) },
            supportingContent = if (canAdd && !accessibilityGranted) {
                { Text(stringResource(R.string.remote_access_required)) }
            } else null,
            headlineContent = { Text(stringResource(R.string.remote_add)) },
            leadingContent = { Icon(AppIcons.Shortcut, null) },
        )
        if (settings.vendorAdb) {
            SettingsItem(
                enabled = canAdd && adbAvailable,
                onClick = { captureButton(vendor = true) },
                headlineContent = { Text(stringResource(R.string.remote_add_vendor)) },
                leadingContent = { Icon(AppIcons.Shortcut, null) },
            )
        }
        if (captureFailed) Text(stringResource(R.string.remote_capture_timeout))
        settings.mappings.forEach { mapping ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SettingsItem(
                    onClick = { naming = mapping.button },
                    modifier = Modifier.weight(1f),
                    headlineContent = { Text(mapping.name.ifBlank { remoteButtonTitle(mapping.button) }) },
                )
                RemotePressType.entries.forEach { type ->
                    val assignment = mapping.assignment(type)
                    val icon = when (type) {
                        RemotePressType.Single -> AppIcons.RemoteSingleClick
                        RemotePressType.Double -> AppIcons.RemoteDoubleClick
                        RemotePressType.Long -> AppIcons.RemoteLongPress
                    }
                    SettingsIconButton(
                        icon = icon,
                        label = stringResource(R.string.remote_press_action, stringResource(type.label), remoteMappingStatus(assignment, apps)),
                        iconAlpha = if (assignment == null) .55f else 1f,
                        outlined = assignment != null,
                    ) { editing = mapping.button to type }
                }
                SettingsIconButton(
                    icon = AppIcons.Pencil,
                    label = stringResource(R.string.remote_edit_button),
                    enabled = settings.enabled,
                ) {
                    captureButton(vendor = mapping.button.vendor && settings.vendorAdb && adbAvailable, replacing = mapping.button)
                }
                SettingsIconButton(AppIcons.Delete, stringResource(R.string.remote_remove_button)) {
                    deleting = mapping.button
                }
            }
        }
    }

    if (wizardFooter == null) {
        SettingsPage { controls() }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
            controls()
            wizardFooter()
        }
    }

    if (companionInstall) {
        RemoteCompanionInstall(
            onInstalled = {
                companionInstalled = true
                companionInstall = false
                if (remoteAccessibilityEnabled(context)) save { it.copy(enabled = true) }
                else beginAccessibilitySetup()
            },
            onDismiss = { companionInstall = false; addAfterGrant = null },
        )
    }

    setupStep?.let { step ->
        val cancel = { setupStep = null; addAfterGrant = null }
        val message = when (step) {
            RemoteSetupStep.Preparing -> R.string.remote_access_preparing
            RemoteSetupStep.Debugging -> R.string.remote_access_debugging
            RemoteSetupStep.Retry -> R.string.remote_access_prepare_failed
            RemoteSetupStep.Accessibility -> R.string.remote_access_required
        }
        val action = when (step) {
            RemoteSetupStep.Preparing -> null
            RemoteSetupStep.Debugging -> R.string.remote_open_debugging
            RemoteSetupStep.Retry -> R.string.remote_access_retry
            RemoteSetupStep.Accessibility -> R.string.remote_open_accessibility
        }
        Dialog(onDismissRequest = cancel) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.widthIn(max = 480.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.remote_access_title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(message), style = MaterialTheme.typography.bodyMedium)
                    key(step) {
                        val focus = initialFocus()
                        Column(verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                            if (action != null) {
                                SettingsItem(
                                    onClick = {
                                        when (step) {
                                            RemoteSetupStep.Preparing -> Unit
                                            RemoteSetupStep.Debugging -> {
                                                val opened = Actions.settingsIntents(
                                                    context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
                                                ).any { intent ->
                                                    runCatching { debuggingSettings.launch(intent) }.isSuccess
                                                }
                                                if (!opened) Actions.openSystemSettings(context)
                                            }
                                            RemoteSetupStep.Retry -> setupStep = RemoteSetupStep.Preparing
                                            RemoteSetupStep.Accessibility -> {
                                                setupStep = null
                                                save(onSaved = {
                                                    if (!remoteAccessibilityEnabled(context)) openAccessibilitySettings()
                                                }) { it.copy(enabled = true) }
                                            }
                                        }
                                    },
                                    modifier = Modifier.focusRequester(focus),
                                    headlineContent = { Text(stringResource(action)) },
                                )
                            }
                            if (step == RemoteSetupStep.Debugging || step == RemoteSetupStep.Retry) {
                                SettingsItem(
                                    onClick = { setupStep = RemoteSetupStep.Accessibility },
                                    headlineContent = { Text(stringResource(R.string.remote_open_accessibility)) },
                                    supportingContent = { Text(stringResource(R.string.remote_companion_restricted)) },
                                )
                            }
                            SettingsItem(
                                onClick = cancel,
                                modifier = if (action == null) Modifier.focusRequester(focus) else Modifier,
                                headlineContent = { Text(stringResource(R.string.cancel)) },
                            )
                        }
                    }
                }
            }
        }
    }

    capture?.let { pending ->
        key(pending.request) {
            RemoteButtonCapture(
                request = pending.request,
                replacing = pending.replacing != null,
                onSwitchCapture = if (pending.replacing != null && settings.vendorAdb && adbAvailable) {
                    { captureButton(vendor = !pending.request.vendor, replacing = pending.replacing) }
                } else null,
                onCaptured = { button ->
                    capture = null
                    val original = pending.replacing
                    if (original == null) naming = button
                    else {
                        var duplicate = false
                        save(onSaved = {
                            if (duplicate) Actions.toast(context, context.getString(R.string.remote_button_already_mapped))
                        }) { current ->
                            val updated = current.withReplacementButton(original, button)
                            duplicate = updated == null
                            updated ?: current
                        }
                    }
                },
                onCancel = { timedOut -> capture = null; captureFailed = timedOut },
            )
        }
    }
    if (confirmDisable) {
        MenuDialog(
            title = stringResource(R.string.remote_disable_confirm),
            entries = listOf(
                MenuEntry(stringResource(R.string.cancel), AppIcons.Back) { confirmDisable = false },
                MenuEntry(stringResource(R.string.remote_disable_clear), AppIcons.Stop) {
                    confirmDisable = false
                    save { it.disableAndClearAssignments() }
                },
            ),
            onDismiss = { confirmDisable = false },
        )
    }
    deleting?.let { button ->
        settings.mappings.firstOrNull { it.button == button }?.let { mapping ->
            val name = mapping.name.ifBlank { remoteButtonTitle(button) }
            MenuDialog(
                title = stringResource(R.string.remote_remove_button_confirm, name),
                entries = listOf(
                    MenuEntry(stringResource(R.string.cancel), AppIcons.Back) { deleting = null },
                    MenuEntry(stringResource(R.string.remote_remove_button), AppIcons.Delete) {
                        save { current -> current.copy(mappings = current.mappings.filterNot { it.button == button }) }
                        deleting = null
                    },
                ),
                onDismiss = { deleting = null },
            )
        }
    }
    naming?.let { button ->
        val existing = settings.mappings.firstOrNull { it.button == button }
        val systemName = remoteButtonTitle(button)
        TextEntryDialog(
            title = stringResource(R.string.remote_button_name),
            initial = existing?.name?.ifBlank { systemName } ?: systemName,
            submitLabel = if (existing == null) R.string.remote_add_confirm else R.string.save,
            positionAboveKeyboard = true,
            onDismiss = { naming = null },
            onSave = { text ->
                val name = text.filterNot(Char::isISOControl).take(MAX_REMOTE_BUTTON_NAME).trim()
                if (name.isNotBlank()) {
                    save { current ->
                        val mappings = current.mappings
                        when {
                            mappings.any { it.button == button } ->
                                current.copy(mappings = mappings.map { if (it.button == button) it.copy(name = name) else it })
                            mappings.size < MAX_REMOTE_MAPPINGS ->
                                current.copy(mappings = mappings + RemoteMapping(button = button, name = name))
                            else -> current
                        }
                    }
                    naming = null
                }
            },
        )
    }
    editing?.let { (button, type) ->
        settings.mappings.firstOrNull { it.button == button }?.let { mapping ->
            fun setAssignment(assignment: RemoteAssignment?) {
                save { current ->
                    current.copy(mappings = current.mappings.map {
                        if (it.button == button) it.withAssignment(type, assignment) else it
                    })
                }
                editing = null
            }
            RemoteMappingEditor(
                description = stringResource(R.string.remote_press_action, mapping.name.ifBlank { remoteButtonTitle(button) }, stringResource(type.label)),
                apps = apps,
                current = mapping.assignment(type),
                savedMoodQuery = savedMoodQuery,
                hasTvInputs = hasTvInputs,
                onSave = { assignment -> if (assignment.valid()) setAssignment(assignment) },
                onRemove = { setAssignment(null) },
                onDismiss = { editing = null },
            )
        }
    }
}

@Composable
private fun remoteButtonTitle(button: RemoteButton): String =
    if (button.vendor) stringResource(R.string.remote_vendor_button_format, button.label()) else button.label()

@Composable
private fun RemoteButtonCapture(
    request: RemoteButtonSession.Capture,
    replacing: Boolean,
    onSwitchCapture: (() -> Unit)?,
    onCaptured: (RemoteButton) -> Unit,
    onCancel: (Boolean) -> Unit,
) {
    val captured by RemoteButtonSession.captured.collectAsStateWithLifecycle()
    val adbConnected by RemoteButtonSession.adbConnected.collectAsStateWithLifecycle()
    DisposableEffect(request) {
        RemoteButtonSession.capture.value = request
        onDispose {
            RemoteButtonSession.capture.compareAndSet(request, null)
            RemoteButtonSession.captured.value?.takeIf { it.capture === request }?.let {
                RemoteButtonSession.captured.compareAndSet(it, null)
            }
        }
    }
    LaunchedEffect(captured) {
        captured?.takeIf { it.capture === request }?.let { onCaptured(it.button) }
    }
    LaunchedEffect(request) {
        delay(if (request.vendor) 55_000 else 15_000)
        onCancel(true)
    }
    Dialog(onDismissRequest = { onCancel(false) }) {
        Surface(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.widthIn(max = 480.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (replacing) SettingsTitle(stringResource(R.string.remote_edit_button))
                Text(stringResource(if (request.vendor && !adbConnected) R.string.remote_connecting else R.string.remote_press))
                val focus = initialFocus()
                if (onSwitchCapture != null) {
                    SettingsButton(onSwitchCapture) {
                        Text(stringResource(if (request.vendor) R.string.remote_add else R.string.remote_add_vendor))
                    }
                }
                SettingsButton({ onCancel(false) }, Modifier.focusRequester(focus)) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
private fun remoteMappingStatus(assignment: RemoteAssignment?, apps: List<AppEntry>): String {
    if (assignment == null) return stringResource(R.string.remote_unassigned)
    val action = when (assignment.action) {
        RemoteAction.App -> apps.firstOrNull { it.pkg == assignment.app }?.label ?: assignment.app
        RemoteAction.Mood -> Mood.fromId(assignment.moodId)?.let { stringResource(it.label) }
            ?: assignment.moodQuery.ifBlank { stringResource(R.string.mood_mode) }
        RemoteAction.AndroidActions -> stringResource(assignment.systemAction?.label ?: assignment.action.label)
        else -> stringResource(assignment.action.label)
    }
    return stringResource(R.string.remote_mapped_to, action)
}

@Composable
private fun RemoteMappingEditor(
    description: String,
    apps: List<AppEntry>,
    current: RemoteAssignment?,
    savedMoodQuery: String,
    hasTvInputs: Boolean,
    onSave: (RemoteAssignment) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    var choosingTarget by remember { mutableStateOf<RemoteAction?>(null) }
    if (choosingTarget == RemoteAction.App) {
        AppIconPickDialog(
            apps = apps,
            onPick = { app -> onSave(RemoteAssignment(RemoteAction.App, app = app.pkg)) },
            onDismiss = { choosingTarget = null },
            titleRes = R.string.remote_action_app,
        )
        return
    }
    if (choosingTarget == RemoteAction.Mood) {
        MoodPicker(
            initialQuery = current?.moodQuery?.ifBlank { savedMoodQuery } ?: savedMoodQuery,
            onSelect = { mood -> onSave(RemoteAssignment(RemoteAction.Mood, moodId = mood.id)) },
            onSearchResults = {},
            onDismiss = { choosingTarget = null },
            onChooseQuery = { query -> onSave(RemoteAssignment(RemoteAction.Mood, moodQuery = query)) },
        )
        return
    }
    if (choosingTarget == RemoteAction.AndroidActions) {
        RemoteSystemActionPicker(
            hasTvInputs = hasTvInputs,
            onSelect = { onSave(RemoteAssignment(RemoteAction.AndroidActions, systemAction = it)) },
            onDismiss = { choosingTarget = null },
        )
        return
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(.88f)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsTitle(stringResource(R.string.remote_choose_action))
                Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(description)
                    Text(
                        remoteMappingStatus(current, apps),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val focus = initialFocus()
                SettingsTileGrid {
                    items(RemoteAction.entries, key = { it.name }) { action ->
                        val icon = when (action) {
                            RemoteAction.App -> AppIcons.Apps
                            RemoteAction.Mood -> AppIcons.Mood
                            RemoteAction.Weather -> AppIcons.WeatherPartlyCloudy
                            RemoteAction.SmartHome -> AppIcons.Home
                            RemoteAction.Settings -> AppIcons.Gear
                            RemoteAction.AndroidSettings -> AppIcons.Display
                            RemoteAction.AndroidActions -> AppIcons.Shortcut
                        }
                        SettingsPickerTile(
                            label = stringResource(action.label),
                            icon = icon,
                            onClick = {
                                when (action) {
                                    RemoteAction.App, RemoteAction.Mood, RemoteAction.AndroidActions -> choosingTarget = action
                                    else -> onSave(RemoteAssignment(action))
                                }
                            },
                            modifier = if (action == RemoteAction.App) Modifier.focusRequester(focus) else Modifier,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
                    SettingsButton(onClick = onRemove, enabled = current != null) {
                        Text(stringResource(R.string.remote_remove))
                    }
                    SettingsButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                }
            }
        }
    }
}

@Composable
private fun RemoteSystemActionPicker(
    hasTvInputs: Boolean,
    onSelect: (RemoteSystemAction) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth(.88f)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsTitle(stringResource(R.string.remote_android_actions))
                Text(
                    stringResource(R.string.remote_android_adb_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val focus = initialFocus()
                SettingsTileGrid {
                    items(RemoteSystemAction.entries.filter { hasTvInputs || it != RemoteSystemAction.TvInputs }, key = { it.name }) { action ->
                        val icon = when (action) {
                            RemoteSystemAction.Restart -> AppIcons.Refresh
                            RemoteSystemAction.TurnOff -> AppIcons.Power
                            RemoteSystemAction.Sleep -> AppIcons.WeatherMoon
                            RemoteSystemAction.PowerMenu -> AppIcons.Gear
                            RemoteSystemAction.Home -> AppIcons.Home
                            RemoteSystemAction.Recents -> AppIcons.Apps
                            RemoteSystemAction.TvInputs -> AppIcons.TvInputs
                        }
                        SettingsPickerTile(
                            label = stringResource(action.label),
                            icon = icon,
                            onClick = { onSelect(action) },
                            modifier = if (action == RemoteSystemAction.Restart) Modifier.focusRequester(focus) else Modifier,
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    SettingsButton(onClick = onDismiss) { Text(stringResource(R.string.back)) }
                }
            }
        }
    }
}
