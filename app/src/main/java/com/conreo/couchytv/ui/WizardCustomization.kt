package com.conreo.couchytv.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.BuildConfig
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.AppPlacement
import com.conreo.couchytv.data.AppRepository
import com.conreo.couchytv.data.BuiltinAerials
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.isDockLayout
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.READ_TV_LISTINGS
import com.conreo.couchytv.data.SmbProfile
import com.conreo.couchytv.data.SmbProfiles
import com.conreo.couchytv.data.TopShelf
import com.conreo.couchytv.data.WidgetKind
import com.conreo.couchytv.data.WidgetSpec
import com.conreo.couchytv.data.applyDockReorder
import com.conreo.couchytv.data.applyReorder
import com.conreo.couchytv.data.appsInDockOrder
import com.conreo.couchytv.data.isSmbWallpaper
import com.conreo.couchytv.data.keepWallpaperAccess
import com.conreo.couchytv.data.tvInputsFlow
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun WizardCustomization(
    stage: WizardStage,
    config: LauncherConfig,
    apps: List<AppEntry>,
    store: ConfigStore,
    showMedia: androidx.compose.runtime.MutableState<Boolean>,
    onWeather: () -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun update(transform: (LauncherConfig) -> LauncherConfig) {
        if (busy) return
        busy = true
        scope.launch {
            try { store.update(transform) }
            catch (_: IOException) { Actions.toast(context, context.getString(R.string.toast_config_save_failed)) }
            finally { busy = false }
        }
    }
    val focus = initialFocus()
    val title = when (stage) {
        WizardStage.Layout -> R.string.wizard_layout_title
        WizardStage.Wallpaper -> R.string.item_wallpaper
        WizardStage.Apps -> R.string.wizard_apps_title
        WizardStage.Status -> R.string.item_statusbar
        WizardStage.Content -> R.string.app_content_preview
        WizardStage.SmartHome -> R.string.wizard_smart_home_title
        else -> R.string.widgets
    }
    Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
    when (stage) {
        WizardStage.Layout -> DisplayControls(config, Modifier.focusRequester(focus), ::update)
        WizardStage.Wallpaper -> {
            WizardOption(R.string.builtin_aerials, config.useBuiltinAerials, Modifier.focusRequester(focus)) {
                update { it.copy(useBuiltinAerials = true, useCustomWallpaper = false, useVideoWallpaper = false) }
            }
            if (config.useBuiltinAerials) {
                SelectorRow(
                    label = stringResource(R.string.aerial_quality),
                    value = if (config.aerialQuality == BuiltinAerials.QUALITY_720P) "720p" else "1080p",
                    steps = 2, current = config.aerialQuality.coerceIn(0, 1),
                    onSelect = { value -> update { it.copy(aerialQuality = value) } },
                )
            }
            val gradient = !config.useBuiltinAerials && !config.useCustomWallpaper && !config.useVideoWallpaper
            WizardOption(R.string.color_gradient, gradient) {
                update { it.copy(useBuiltinAerials = false, useCustomWallpaper = false, useVideoWallpaper = false) }
            }
            if (gradient) WizardSelector(
                R.string.preset_label, listOf(R.string.wp_midnight, R.string.wp_aurora, R.string.wp_sunset, R.string.wp_deep, R.string.wp_charcoal),
                config.wallpaper,
            ) { value -> update { it.copy(wallpaper = value) } }
            var mode by rememberSaveable { mutableStateOf(WallpaperPickerMode.Photo) }
            listOf(WallpaperPickerMode.Photo, WallpaperPickerMode.PhotoFolder, WallpaperPickerMode.Videos, WallpaperPickerMode.Folder)
                .forEach { option ->
                    val folder = if (option.photo) config.photoFolderUri else config.videoFolderUri
                    val active = if (option.photo) config.useCustomWallpaper else config.useVideoWallpaper
                    SettingsItem(
                        onClick = { mode = option; showMedia.value = true },
                        headlineContent = { Text(stringResource(option.title)) },
                        supportingContent = if (option.folder) ({
                            Text(stringResource(if (option.photo) R.string.pick_photo_folder_sub else R.string.pick_video_folder_sub))
                        }) else null,
                        trailingContent = { CheckMark(active && folder.isNotBlank() == option.folder) },
                    )
                }
            if (showMedia.value) WizardMediaPicker(mode, config, store, onDismiss = { showMedia.value = false }) { result ->
                val files = result.takeUnless { mode.folder }.orEmpty()
                val folder = result.firstOrNull().orEmpty().takeIf { mode.folder }.orEmpty()
                update {
                    if (mode.photo) it.copy(useCustomWallpaper = true, useVideoWallpaper = false,
                        useBuiltinAerials = false, photoFiles = files, photoFolderUri = folder)
                    else it.copy(useCustomWallpaper = false, useVideoWallpaper = true, useBuiltinAerials = false,
                        videoUri = "", videoUris = files.filter { isSmbWallpaper(it) || it.startsWith("content://") },
                        videoFolderUri = folder, indexedVideoFiles = files.filterNot { isSmbWallpaper(it) || it.startsWith("content://") })
                }
            }
        }
        WizardStage.Apps -> {
            val rows = remember(config, apps) { AppRepository.categorize(apps, config) }
            val dock = if (config.layout.isDockLayout()) appsInDockOrder(rows, config.dockOrder) else null
            var reorder by rememberSaveable { mutableStateOf(false) }
            val first = rows.firstOrNull { it.second.isNotEmpty() }
            val app = dock?.firstOrNull() ?: first?.second?.firstOrNull()
            Text(stringResource(R.string.wizard_apps_help), style = MaterialTheme.typography.bodyMedium)
            SettingsItem(
                modifier = Modifier.focusRequester(focus),
                enabled = app != null && !busy,
                onClick = { reorder = true },
                headlineContent = { Text(stringResource(R.string.menu_reorder)) },
                leadingContent = { androidx.tv.material3.Icon(AppIcons.Move, null) },
            )
            if (reorder && first != null && app != null) {
                Dialog(onDismissRequest = { reorder = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    FillDialogWindow()
                    Surface(modifier = Modifier.fillMaxSize()) {
                        AppReorderScreen(
                            rows, dock, ReorderStart.App(AppPlacement(first.first.id, app.pkg)), config,
                            ACCENTS[config.accent.coerceIn(ACCENTS.indices)].color, 140.dp, 10.dp, busy,
                            widgetContent = { _, _, _ -> },
                        ) { original, reordered, _, _ ->
                            update {
                                if (dock != null) it.applyDockReorder(original.single().second, reordered.single().second)
                                else it.applyReorder(original, reordered)
                            }
                            reorder = false
                        }
                    }
                }
            }
        }
        WizardStage.Status -> {
            val inputs by remember(context) { tvInputsFlow(context) }.collectAsState(initial = emptyList())
            WizardOption(R.string.show_statusbar, config.showStatusBar, Modifier.focusRequester(focus)) {
                update { it.copy(showStatusBar = !it.showStatusBar) }
            }
            WizardOption(R.string.clock_24h, config.h24) { update { it.copy(h24 = !it.h24) } }
            SettingsItem(onClick = onWeather, headlineContent = { Text(stringResource(R.string.weather_enable)) },
                supportingContent = { if (config.weatherEnabled) Text(config.weatherCityLabel) },
                trailingContent = { CheckMark(config.weatherEnabled) })
            if (inputs.isNotEmpty()) WizardOption(R.string.show_tv_inputs, config.showTvInputs) {
                update { it.copy(showTvInputs = !it.showTvInputs) }
            }
            WizardOption(R.string.show_vpn_button, config.showVpnButton) { update { it.copy(showVpnButton = !it.showVpnButton) } }
            WizardOption(R.string.show_mood_button, config.showMoodButton) {
                update { it.copy(showMoodButton = !it.showMoodButton) }
            }
            var vpn by rememberSaveable { mutableStateOf(false) }
            if (config.showVpnButton) SettingsItem(onClick = { vpn = true }, headlineContent = { Text(stringResource(R.string.vpn_opens)) })
            if (vpn) Dialog(onDismissRequest = { vpn = false }) {
                Surface {
                    Column(Modifier.heightIn(max = 410.dp).padding(16.dp).verticalScroll(rememberScrollState())) {
                        VpnDestinationList(apps, config.vpnApp) { pkg ->
                            update { it.copy(vpnApp = pkg) }
                            vpn = false
                        }
                    }
                }
            }
        }
        WizardStage.Content -> {
            val access = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                if (granted) update { it.copy(appContentPreviewEnabled = true) }
                else Actions.toast(context, context.getString(R.string.app_content_preview_need_permission))
            }
            Text(stringResource(R.string.wizard_content_preview_help), style = MaterialTheme.typography.bodyMedium)
            WizardOption(R.string.app_content_preview_toggle, config.appContentPreviewEnabled, Modifier.focusRequester(focus)) {
                if (config.appContentPreviewEnabled || TopShelf.hasPermission(context))
                    update { it.copy(appContentPreviewEnabled = !it.appContentPreviewEnabled) }
                else access.launch(READ_TV_LISTINGS)
            }
            if (config.appContentPreviewEnabled) {
                WizardOption(R.string.app_content_preview_trailers, config.appContentPreviewTrailers) {
                    update { it.copy(appContentPreviewTrailers = !it.appContentPreviewTrailers) }
                }
                if (config.appContentPreviewTrailers) WizardOption(R.string.app_content_preview_mute, config.appContentPreviewMuted) {
                    update { it.copy(appContentPreviewMuted = !it.appContentPreviewMuted) }
                }
            }
        }
        WizardStage.SmartHome -> {
            Text(stringResource(R.string.wizard_smart_home_help), style = MaterialTheme.typography.bodyMedium)
            var connect by rememberSaveable { mutableStateOf(config.homeAssistant.server.isNotBlank()) }
            if (connect) SmartHomeSettings(config.homeAssistant, store, onCredentialsChanged = {}, wizard = true)
            else SettingsItem(
                onClick = { connect = true },
                modifier = Modifier.focusRequester(focus),
                headlineContent = { Text(stringResource(R.string.smart_home_pair)) },
            )
        }
        WizardStage.Widgets -> {
            Text(stringResource(R.string.wizard_widgets_help), style = MaterialTheme.typography.bodyMedium)
            val client = rememberHomeAssistant(config.homeAssistant.server, 0)
            var photoSlot by rememberSaveable { mutableStateOf<Int?>(null) }
            Box(Modifier.heightIn(max = 300.dp)) {
                WidgetsSettings(
                    config.widgets, apps, store, config.vpnApp, client, config.homeAssistant.favorites,
                    config.homeAssistant.includeRoomName, config.widgets.smartHomeWidgetGrid(LocalConfiguration.current.screenWidthDp.dp).capacity,
                    onOpenSmartHomeSettings = onBack, wizard = true,
                ) { photoSlot = it }
            }
            val slot = photoSlot
            if (slot != null) WizardMediaPicker(WallpaperPickerMode.PhotoFolder, config, store, onDismiss = { photoSlot = null }) { files ->
                files.firstOrNull()?.let { source ->
                    update { it.copy(widgets = it.widgets.copy(slots = it.widgets.slots + (slot to WidgetSpec(WidgetKind.Photos, source)))) }
                }
            }
        }
        else -> Unit
    }
    WizardNavigation(onBack, nextEnabled = !busy, onNext = onNext)
}

@Composable
internal fun WizardSelector(label: Int, values: List<Int>, index: Int, modifier: Modifier = Modifier, select: (Int) -> Unit) {
    val selected = index.coerceIn(values.indices)
    SelectorRow(label = stringResource(label), value = stringResource(values[selected]), current = selected,
        steps = values.size, modifier = modifier, onSelect = select)
}

@Composable
private fun WizardMediaPicker(
    mode: WallpaperPickerMode,
    config: LauncherConfig,
    store: ConfigStore,
    onDismiss: () -> Unit,
    onSelect: (List<String>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var configureSmb by rememberSaveable { mutableStateOf(false) }
    var smbRevision by remember { mutableStateOf(0) }
    val profile by produceState<SmbProfile?>(null, config.smbSetup, smbRevision) {
        value = withContext(Dispatchers.IO) { runCatching { SmbProfiles.matching(context, config.smbSetup) }.getOrNull() }
    }
    fun choose(files: List<String>, persist: List<Uri> = emptyList()) {
        if (files.isEmpty()) return
        scope.launch {
            try {
                withContext(Dispatchers.IO) { persist.forEach(context::keepWallpaperAccess) }
                onSelect(files)
                onDismiss()
            } catch (_: SecurityException) {
                Actions.toast(context, context.getString(R.string.wallpaper_video_access_failed))
            }
        }
    }
    val docs = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        choose(uris.map(Uri::toString), uris)
    }
    val tree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) choose(listOf(uri.toString()), listOf(uri))
    }
    if (configureSmb) {
        Dialog(onDismissRequest = { configureSmb = false }) {
            Surface {
                Box(Modifier.heightIn(max = 430.dp)) {
                    SmbSettings(config.smbSetup, profile) { next ->
                        withContext(Dispatchers.IO) {
                            if (next == null) SmbProfiles.remove(context) else SmbProfiles.save(context, next)
                        }
                        store.update { it.copy(smbSetup = next?.setup) }
                        smbRevision++
                        if (next?.verified == true) configureSmb = false
                    }
                }
            }
        }
    } else WallpaperFilePicker(
        mode, deviceMediaEnabled = BuildConfig.GITHUB_UPDATES, smbProfile = profile?.takeIf { it.verified }, selectedFiles = emptyList(),
        onSelect = { choose(it) },
        onAndroidBrowse = {
            runCatching {
                if (mode.folder) tree.launch(null) else docs.launch(arrayOf(if (mode.photo) "image/*" else "video/*"))
            }.onFailure { Actions.toast(context, context.getString(R.string.toast_no_picker)) }
        },
        onConfigureSmb = { configureSmb = true },
        onDismiss = onDismiss,
    )
}
