package com.conreo.couchytv.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.LANGUAGES
import com.conreo.couchytv.data.LANGUAGE_REGIONS
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.FireHome
import com.conreo.couchytv.data.READ_TV_LISTINGS
import com.conreo.couchytv.data.RemoteButtonSession
import com.conreo.couchytv.data.TopShelf
import com.conreo.couchytv.data.homeAssistantUrl
import com.conreo.couchytv.data.withWizardDefaults
import com.conreo.couchytv.data.tvInputsFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.launch

internal enum class WizardStage {
    Language, Restore, RestoreSource, Path, Layout, Wallpaper, Apps, Status, Weather, Content, SmartHome, Widgets, Backup, Home, RemoteButtons;

    val preview: Boolean get() = this in Layout..Backup
}

@Composable
internal fun SetupWizard(
    config: LauncherConfig,
    apps: List<AppEntry>,
    store: ConfigStore,
    saving: Boolean,
    rerun: Boolean,
    languageApplied: Boolean,
    useInitialIpLocation: Boolean,
    pendingRestoreReview: Long?,
    isAppLocked: (String) -> Boolean,
    onDone: (pressHome: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var route by rememberSaveable { mutableStateOf(arrayListOf(WizardStage.Language.name)) }
    val stage = WizardStage.valueOf(route.last())
    var pressHomeAfterSetup by rememberSaveable { mutableStateOf(false) }
    DisposableEffect(Unit) {
        RemoteButtonSession.inSetupWizard.value = true
        onDispose { RemoteButtonSession.inSetupWizard.value = false }
    }
    var restore by rememberSaveable { mutableStateOf(false) }
    var customize by rememberSaveable { mutableStateOf(true) }
    var choosingLanguage by rememberSaveable { mutableStateOf(false) }
    var restored by rememberSaveable { mutableStateOf(false) }
    var defaultsInProgress by remember { mutableStateOf(false) }
    var weatherDraft by remember { mutableStateOf<WizardWeatherDraft?>(null) }
    fun next(target: WizardStage) {
        if (route.last() == stage.name) route = ArrayList(route + target.name)
    }
    fun back() {
        if (route.size > 1 && route.last() == stage.name && pendingRestoreReview == null && !defaultsInProgress) {
            route = ArrayList(route.dropLast(1))
        }
    }
    LaunchedEffect(stage) { BetaDiagnostics.event("Setup wizard step=${stage.name}") }
    LaunchedEffect(pendingRestoreReview) {
        if (pendingRestoreReview != null && stage != WizardStage.RestoreSource) {
            route = arrayListOf(WizardStage.Language.name, WizardStage.Restore.name, WizardStage.RestoreSource.name)
        }
    }
    BackHandler(enabled = stage != WizardStage.Language && stage != WizardStage.Home) { back() }
    WizardPage(
        step = stage.ordinal,
        home = stage == WizardStage.Home,
        preview = if (stage.preview) ({
            val display = if (stage == WizardStage.Weather) {
                weatherDraft?.takeIf { it.canContinue(config) }?.applyTo(config)
                    ?: config.copy(weatherEnabled = false)
            } else config
            WizardHomePreview(display, apps, stage, isAppLocked)
        }) else null,
    ) { openWizardSettings ->
        val backAction: (() -> Unit)? = if (stage == WizardStage.Language) null else ::back
        when (stage) {
            WizardStage.Language -> {
                Title(stringResource(R.string.wizard_language_title))
                val focus = initialFocus()
                SettingsItem(
                    onClick = { choosingLanguage = true },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    headlineContent = { Text(languageName(config.language)) },
                    leadingContent = { LanguageFlag(config.language) },
                    trailingContent = { Icon(AppIcons.Down, contentDescription = null) },
                )
                WizardNavigation(nextEnabled = languageApplied) { next(WizardStage.Restore) }
            }
            WizardStage.Restore -> {
                Title(stringResource(R.string.wizard_restore_title))
                val focus = initialFocus()
                WizardOption(R.string.wizard_restore_no, !restore, modifier = if (!restore) Modifier.focusRequester(focus) else Modifier) { restore = false }
                WizardOption(R.string.wizard_restore_yes, restore, modifier = if (restore) Modifier.focusRequester(focus) else Modifier) { restore = true }
                WizardNavigation(backAction) { next(if (restore) WizardStage.RestoreSource else WizardStage.Path) }
            }
            WizardStage.RestoreSource -> {
                WizardBackupStep(store, config, restoring = true, restored = restored, canContinue = languageApplied && pendingRestoreReview == null,
                    onRestored = { restored = true }, onBack = ::back, onNext = { next(WizardStage.Home) })
            }
            WizardStage.Path -> {
                Title(stringResource(R.string.wizard_customize_title))
                val focus = initialFocus()
                WizardOption(R.string.wizard_customize, customize, modifier = if (customize) Modifier.focusRequester(focus) else Modifier) { customize = true }
                WizardOption(R.string.wizard_use_defaults, !customize, modifier = if (!customize) Modifier.focusRequester(focus) else Modifier) { customize = false }
                if (!customize) Text(stringResource(R.string.weather_geoip_notice), style = MaterialTheme.typography.bodyMedium)
                WizardNavigation(backAction, nextEnabled = !defaultsInProgress) {
                    if (customize) next(WizardStage.Layout)
                    else if (!defaultsInProgress) {
                        defaultsInProgress = true
                        scope.launch {
                            try {
                                store.update(LauncherConfig::withWizardDefaults)
                                next(WizardStage.Home)
                            } catch (_: IOException) {
                                Actions.toast(context, context.getString(R.string.toast_config_save_failed))
                            } finally { defaultsInProgress = false }
                        }
                    }
                }
            }
            WizardStage.Weather -> WizardWeatherStep(
                config, useInitialIpLocation, ::back,
                onSave = { choice ->
                    store.saveSetupWeather(choice.enabled && choice.unit != null, choice::applyTo)
                },
                draft = weatherDraft, onPreview = { weatherDraft = it },
            ) { next(WizardStage.Content) }
            WizardStage.Backup -> {
                WizardBackupStep(store, config, restoring = false, restored = false, canContinue = true,
                    onRestored = {}, onBack = ::back, onNext = { next(WizardStage.Home) })
            }
            WizardStage.Home -> HomeSetupContent(
                onBack = ::back,
                saving = saving,
                openSettings = openWizardSettings,
                onDone = { pressHome ->
                    pressHomeAfterSetup = pressHome
                    next(WizardStage.RemoteButtons)
                },
                onFireDone = {
                    pressHomeAfterSetup = false
                    next(WizardStage.RemoteButtons)
                    scope.launch {
                        withFrameNanos {}
                        Actions.launchApp(context, FireHome.PACKAGE)
                    }
                },
                rerun = rerun,
            )
            WizardStage.RemoteButtons -> {
                val inputs by remember(context) { tvInputsFlow(context) }.collectAsStateWithLifecycle(initialValue = emptyList())
                var finishing by remember { mutableStateOf(false) }
                val listingsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    scope.launch {
                        try {
                            if (!granted) store.update { it.copy(appContentPreviewEnabled = false) }
                            onDone(pressHomeAfterSetup)
                        } catch (_: IOException) {
                            Actions.toast(context, context.getString(R.string.toast_config_save_failed))
                        } finally {
                            finishing = false
                        }
                    }
                }
                RemoteButtonSettingsScreen(
                    settings = config.remoteButtons,
                    apps = apps,
                    store = store,
                    savedMoodQuery = config.moodSearchQuery,
                    hasTvInputs = inputs.isNotEmpty(),
                    wizardFooter = {
                        WizardNavigation(back = ::back, nextEnabled = !saving && !finishing, nextLabel = R.string.done) {
                            if (!restored && config.appContentPreviewEnabled && !TopShelf.hasPermission(context)) {
                                finishing = true
                                listingsPermission.launch(READ_TV_LISTINGS)
                            } else onDone(pressHomeAfterSetup)
                        }
                    },
                )
            }
            else -> {
                val target = when (stage) {
                    WizardStage.Layout -> WizardStage.Wallpaper
                    WizardStage.Wallpaper -> WizardStage.Apps
                    WizardStage.Apps -> WizardStage.Status
                    WizardStage.Status -> WizardStage.Content
                    WizardStage.Content -> WizardStage.SmartHome
                    WizardStage.SmartHome -> WizardStage.Widgets
                    else -> WizardStage.Backup
                }
                val media = rememberSaveable { mutableStateOf(false) }
                WizardCustomization(
                    stage, config, apps, store, media,
                    onWeather = { next(WizardStage.Weather) },
                    onBack = ::back,
                    onNext = { next(target) },
                )
            }
        }
    }
    if (choosingLanguage) LanguageDropdown(config.language, { language ->
        choosingLanguage = false
        scope.launch {
            try { store.update { it.copy(language = language) } }
            catch (_: IOException) { Actions.toast(context, context.getString(R.string.toast_config_save_failed)) }
        }
    }) { choosingLanguage = false }
    if (pendingRestoreReview != null && languageApplied) {
        key(pendingRestoreReview) {
            RestorePermissionReview(
                config,
                onSmbChanged = { profile -> store.update { it.copy(smbSetup = profile?.setup) } },
                onHomeAssistantPaired = { server -> store.update { current ->
                    if (homeAssistantUrl(current.homeAssistant.server) == server)
                        current.copy(homeAssistant = current.homeAssistant.copy(wasPaired = true))
                    else current
                } },
                onFinished = {
                    store.finishRestorePermissionReview(pendingRestoreReview)
                    restored = true
                },
            )
        }
    }
}

@Composable
internal fun HomeSetupStep(onBack: () -> Unit, onFireDone: () -> Unit, onDone: (Boolean) -> Unit) {
    WizardPage(step = WizardStage.Home.ordinal, home = true) { openSettings ->
        HomeSetupContent(onBack, saving = false, openSettings = openSettings, onDone = onDone, onFireDone = onFireDone)
    }
}

@Composable
private fun HomeSetupContent(
    onBack: () -> Unit,
    saving: Boolean,
    openSettings: (String) -> Unit,
    onDone: (Boolean) -> Unit,
    onFireDone: () -> Unit,
    rerun: Boolean = false,
) {
    Title(stringResource(R.string.wizard_home_title))
    if (Actions.isFireTv(LocalContext.current)) {
        if (rerun) WizardFireHomeRerun(onBack, saving, openSettings, onFireDone, onDone)
        else FireHomeSetup(onBack, saving, openSettings, onFireDone, onSkip = { onDone(false) })
        return
    }
    HomeLauncherControls(
        wizardBack = onBack,
        wizardSaving = saving,
        wizardRerun = rerun,
        onWizardSettings = openSettings,
        onWizardDone = onDone,
    )
}

@Composable
private fun WizardPage(
    step: Int,
    home: Boolean = false,
    preview: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.((String) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showingAndroidSettings by rememberSaveable { mutableStateOf(false) }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        showingAndroidSettings = false
    }
    fun openWizardSettings(action: String) {
        if (showingAndroidSettings) return
        showingAndroidSettings = true
        scope.launch {
            // Let Compose fit the wizard beside the native panel before it opens.
            withFrameNanos {}
            withFrameNanos {}
            val opened = Actions.settingsIntents(context, action).any { intent ->
                runCatching { settingsLauncher.launch(intent) }.isSuccess
            }
            if (!opened) {
                showingAndroidSettings = false
                Actions.toast(context, context.getString(R.string.toast_cannot_open))
            }
        }
    }
    val scroll = key(step) { rememberScrollState() }
    val besideSettings = home && showingAndroidSettings
    val systemIsRtl =
        context.applicationContext.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
    val alignment = when {
        !besideSettings -> Alignment.Center
        systemIsRtl -> AbsoluteAlignment.CenterRight
        else -> AbsoluteAlignment.CenterLeft
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(WALLPAPERS[0].brush()),
        contentAlignment = alignment,
    ) {
        // The native single-pane Settings window occupies the trailing three eighths.
        val paneWidth = if (besideSettings) maxWidth * (5f / 8f) else minOf(maxWidth, 680.dp)
        val horizontalPadding = if (besideSettings) (paneWidth * 0.07f).coerceIn(18.dp, 56.dp) else 36.dp
        Row(
            modifier = if (preview != null) Modifier.fillMaxWidth().padding(horizontal = 24.dp) else Modifier.width(paneWidth),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                (if (preview == null) Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)
                    else Modifier.weight(1f))
                    .padding(vertical = 16.dp).verticalScroll(scroll).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SettingsControlGap)) {
                    BrandLogo(Modifier.size(44.dp))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                }
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    key(step) { content(::openWizardSettings) }
                }
            }
            if (preview != null) Column(Modifier.weight(1f)) {
                CompositionLocalProvider(LocalContentColor provides Color.White) { preview() }
            }
        }
    }
}

@Composable
internal fun languageName(code: String): String =
    if (code.isEmpty()) stringResource(R.string.lang_system)
    else Locale.forLanguageTag(code).let { it.getDisplayLanguage(it) }.replaceFirstChar { it.uppercase() }

@Composable
internal fun LanguageFlag(code: String) {
    val region = LANGUAGE_REGIONS[code].orEmpty()
    if (region.isEmpty()) {
        Icon(AppIcons.Language, contentDescription = null, modifier = Modifier.size(24.dp))
    } else {
        val flag = buildString {
            for (letter in region) appendCodePoint(0x1F1E6 + (letter - 'A'))
        }
        Text(flag, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun LanguageDropdown(
    selected: String,
    onChoose: (String) -> Unit,
    titleRes: Int = R.string.item_language,
    onDismiss: () -> Unit,
) {
    val current = selected.takeIf { it in LANGUAGES }.orEmpty()
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.width(390.dp).padding(16.dp)) {
                Title(stringResource(titleRes))
                val focus = initialFocus()
                LazyColumn(
                    state = rememberLazyListState(initialFirstVisibleItemIndex = LANGUAGES.indexOf(current)),
                    modifier = Modifier.heightIn(max = 390.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(LANGUAGES, key = { it }) { code ->
                        SettingsItem(
                            onClick = { onChoose(code) },
                            modifier = if (code == current) Modifier.focusRequester(focus) else Modifier,
                            headlineContent = { Text(languageName(code)) },
                            leadingContent = { LanguageFlag(code) },
                            trailingContent = { CheckMark(code == current) },
                        )
                    }
                }
            }
        }
    }
}

/* ------------------------------ pieces ------------------------------ */

@Composable
private fun Title(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = Color.White)
}

@Composable
internal fun WizardNavigation(
    back: (() -> Unit)? = null,
    nextEnabled: Boolean = true,
    nextLabel: Int = R.string.next,
    onNext: () -> Unit,
) {
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(SettingsControlGap)) {
        if (back != null) SettingsButton(onClick = back) { Text(stringResource(R.string.back)) }
        SettingsButton(onClick = onNext, enabled = nextEnabled) { Text(stringResource(nextLabel)) }
    }
}

@Composable
internal fun WizardOption(label: Int, checked: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    SettingsItem(
        modifier = modifier,
        onClick = onClick,
        headlineContent = { Text(stringResource(label)) },
        trailingContent = { CheckMark(checked) },
    )
}
