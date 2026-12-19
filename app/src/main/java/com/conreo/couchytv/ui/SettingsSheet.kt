package com.conreo.couchytv.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import com.conreo.couchytv.BuildConfig
import com.conreo.couchytv.data.LANGUAGES
import com.conreo.couchytv.data.HomeAssistant
import com.conreo.couchytv.data.WidgetKind
import com.conreo.couchytv.data.WidgetSpec
import com.conreo.couchytv.data.SmbProfile
import com.conreo.couchytv.data.SmbProfiles
import com.conreo.couchytv.data.isSmbWallpaper

import com.conreo.couchytv.data.RecommendedCatalog
import com.conreo.couchytv.data.RecommendedApps
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.AppRepository
import com.conreo.couchytv.data.BUILTIN_ICON_PACKS
import com.conreo.couchytv.data.BUILTIN_ICON_PACK_CATALOG
import com.conreo.couchytv.data.BuiltinAerials
import com.conreo.couchytv.data.CategoryCfg
import com.conreo.couchytv.data.CloudNotConfigured
import com.conreo.couchytv.data.CloudSession
import com.conreo.couchytv.data.UpdateChannel
import com.conreo.couchytv.data.BackupDocument
import com.conreo.couchytv.data.ConfigBackup
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.indexedWallpaperFolderUris
import com.conreo.couchytv.data.keepWallpaperAccess
import com.conreo.couchytv.data.wallpaperFolderMedia
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.DATE_FORMATS
import com.conreo.couchytv.data.IconPack
import com.conreo.couchytv.data.IconPackInfo
import com.conreo.couchytv.data.ICON_SCALE_EXTRA_SMALL
import com.conreo.couchytv.data.GLASS_STYLE_LIQUID
import com.conreo.couchytv.data.GLASS_TINT_STEP_PERCENT
import com.conreo.couchytv.data.GLASS_TINT_STEPS
import com.conreo.couchytv.data.glassTintStep
import com.conreo.couchytv.data.LAYOUT_DOCK
import com.conreo.couchytv.data.APP_PREVIEW_FULL_SCREEN_DELAYS
import com.conreo.couchytv.data.FIXED_DOCK_OVERFLOW_LEVELS
import com.conreo.couchytv.data.appPreviewFullScreenDelayIndex
import com.conreo.couchytv.data.LAYOUT_FIXED_DOCK
import com.conreo.couchytv.data.normalizeRecommendedCatalogUrl
import com.conreo.couchytv.data.fixedDockOverflowIndex
import com.conreo.couchytv.data.isDockLayout
import com.conreo.couchytv.data.LAYOUT_GRID
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.HomeDiagnostics
import com.conreo.couchytv.data.NeedTelegramLogin
import com.conreo.couchytv.data.TelegramRequestFailure
import com.conreo.couchytv.data.ParentalControls
import com.conreo.couchytv.data.ParentalState
import com.conreo.couchytv.data.READ_TV_LISTINGS
import com.conreo.couchytv.data.TopShelf
import com.conreo.couchytv.data.TopShelfArtwork
import com.conreo.couchytv.data.TrailerFallback
import com.conreo.couchytv.data.TelegramCloudBackup
import com.conreo.couchytv.data.WEATHER_CLICK_APP
import com.conreo.couchytv.data.WEATHER_SRC_GEOIP
import com.conreo.couchytv.data.WEATHER_SRC_LATLONG
import com.conreo.couchytv.data.withWeatherLocation
import com.conreo.couchytv.data.resolveGlassStyle
import com.conreo.couchytv.data.WEATHER_SRC_ZIP
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


internal enum class SettingsScreen { Main, Wallpaper, AppContentPreview, Display, StatusBar, Weather, Apps, RecommendedApps, Categories, IconPack, Parental, Launcher, RemoteButtons, SmartHome, Widgets, AndroidShortcuts, About }

/**
 * Settings panel built entirely from focusable rows and buttons — every
 * element is reachable with the D-pad alone. Text entry only ever happens
 * inside a dedicated dialog (opened with the pencil button).
 */
@Composable
internal fun SettingsSheet(
    config: LauncherConfig,
    restoreRevision: Long,
    pendingRestorePermissionReview: Long?,
    smartHomeWidgetCapacity: Int,
    hasTvInputs: Boolean,
    onStartRemoteAccessibilitySetup: (() -> Unit)? = null,
    apps: List<AppEntry>,
    iconPacks: List<IconPackInfo>,
    store: ConfigStore,
    onDismiss: () -> Unit,
    parental: ParentalControls,
    parentalState: ParentalState,
    onLaunchApp: (String) -> Unit,
    onAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    uninstallFocus: UninstallFocus?,
    onWallpaperChanged: () -> Unit,
    onPlaySearchedMood: (List<String>) -> Unit,
    onRestartAerials: () -> Unit,
    onRerunWizard: () -> Unit,
    onHomeSetupComplete: () -> Unit,
    updatePrompt: AppUpdatePrompt?,
    initialScreen: SettingsScreen = SettingsScreen.Main,
    initialPhotoWidgetSlot: Int? = null,
    initialWidgetSlot: Int? = null,
    homeAssistant: HomeAssistant?,
    onHomeCredentialsChanged: () -> Unit,
    weatherStatus: Int? = null,
    weatherLocationName: String? = null,
    canRetryWeather: Boolean = false,
    onRetryWeather: () -> Unit = {},
    // True only when this sheet was opened by a still-held long-press (the
    // weather chip). That hold's eventual key-up must not reach — and
    // activate — whatever ends up focused first once the sheet appears.
    suppressInitialRelease: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var photoWidgetSlot by remember { mutableStateOf(initialPhotoWidgetSlot) }
    suspend fun savePhotoWidget(slot: Int, source: String) {
        store.update { current ->
            val pin = WidgetSpec(WidgetKind.Photos, source)
            current.copy(widgets = current.widgets.copy(slots = current.widgets.slots + (slot to pin)))
        }
    }
    var smbProfile by remember { mutableStateOf<SmbProfile?>(null) }
    LaunchedEffect(context, config.smbSetup, restoreRevision, pendingRestorePermissionReview) {
        smbProfile = withContext(Dispatchers.IO) {
            runCatching { SmbProfiles.matching(context, config.smbSetup) }.getOrNull()
        }
    }
    var screen by rememberSaveable { mutableStateOf(initialScreen) }
    LaunchedEffect(screen) { BetaDiagnostics.event("Settings page=$screen") }
    var settingsReturnTo by rememberSaveable { mutableStateOf(if (initialScreen == SettingsScreen.Main) SettingsScreen.Apps else initialScreen) }
    val mainMenuScroll = rememberScrollState()
    fun openSettings(target: SettingsScreen) {
        settingsReturnTo = target
        screen = target
    }
    var released by remember { mutableStateOf(!suppressInitialRelease) }
    val catalogUrl = config.recommendedAppsUrl.takeIf {
        BuildConfig.GITHUB_UPDATES && !BuildConfig.DEBUG && config.recommendedAppsEnabled && it.isNotBlank()
    }
    val verifiedCatalog by produceState<Pair<String, RecommendedCatalog>?>(null, catalogUrl) {
        if (catalogUrl == null) {
            value = null
            return@produceState
        }
        val repository = RecommendedApps(context, catalogUrl)
        val catalog = repository.cached() ?: try {
            repository.refresh()
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        value = catalog?.let { catalogUrl to it }
    }
    val configuredCatalog = verifiedCatalog?.takeIf { it.first == catalogUrl }

    fun setAppContentPreview(enabled: Boolean) {
        scope.launch { store.update { it.copy(appContentPreviewEnabled = enabled) } }
    }
    val tvListingsPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) setAppContentPreview(true)
        else Actions.toast(context, context.getString(R.string.app_content_preview_need_permission))
    }

    fun setPhotos(files: List<String> = emptyList(), folder: String = "", documents: List<android.net.Uri> = emptyList()) {
        if (files.isEmpty() && folder.isEmpty() && documents.isEmpty()) return
        scope.launch {
            try {
                if (documents.isNotEmpty()) withContext(Dispatchers.IO) {
                    documents.distinct().forEach(context::keepWallpaperAccess)
                }
                store.update {
                    it.copy(
                        photoFiles = if (folder.isEmpty()) (files + documents.map { uri -> uri.toString() }).distinct() else emptyList(),
                        photoFolderUri = folder,
                        useCustomWallpaper = true,
                        useVideoWallpaper = false,
                        useBuiltinAerials = false,
                    )
                }
                onWallpaperChanged()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                BetaDiagnostics.failure("Wallpaper photo selection", error)
                Actions.toast(context, context.getString(R.string.wallpaper_photo_failed))
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        setPhotos(documents = it)
    }
    val photoFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        val slot = photoWidgetSlot
        photoWidgetSlot = null
        if (folder != null) {
            if (slot == null) setPhotos(folder = folder.toString(), documents = listOf(folder))
            else scope.launch {
                try {
                    val hasPhotos = withContext(Dispatchers.IO) {
                        context.wallpaperFolderMedia(folder, photo = true).isNotEmpty().also {
                            if (it) context.keepWallpaperAccess(folder)
                        }
                    }
                    if (hasPhotos) savePhotoWidget(slot, folder.toString())
                    else Actions.toast(context, context.getString(R.string.wallpaper_photos_empty))
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    Actions.toast(context, context.getString(R.string.wallpaper_photo_failed))
                }
            }
        }
    }

    fun setLocalVideos(
        files: List<android.net.Uri> = emptyList(),
        folder: android.net.Uri? = null,
        indexedFolder: String? = null,
        indexedFiles: List<String> = emptyList(),
        smbFiles: List<String> = emptyList(),
        smbFolder: String? = null,
    ) {
        if (files.isEmpty() && indexedFiles.isEmpty() && smbFiles.isEmpty() &&
            folder == null && indexedFolder == null && smbFolder == null
        ) return
        scope.launch {
            try {
                val selected = withContext(Dispatchers.IO) {
                    if (folder != null && context.wallpaperFolderMedia(folder).isEmpty()) return@withContext false
                    if (indexedFolder != null && context.indexedWallpaperFolderUris(indexedFolder, photo = false).isEmpty()) return@withContext false
                    (listOfNotNull(folder) + files).distinct().forEach(context::keepWallpaperAccess)
                    true
                }
                if (!selected) {
                    Actions.toast(context, context.getString(R.string.wallpaper_folder_no_videos))
                    return@launch
                }
                store.update {
                    it.copy(
                        videoUri = "",
                        videoUris = (files.map { file -> file.toString() } + smbFiles).distinct(),
                        videoFolderUri = smbFolder ?: indexedFolder ?: folder?.toString().orEmpty(),
                        indexedVideoFiles = indexedFiles,
                        useVideoWallpaper = true,
                        useCustomWallpaper = false,
                        useBuiltinAerials = false,
                    )
                }
                onWallpaperChanged()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                BetaDiagnostics.failure("Local wallpaper selection", error)
                Actions.toast(context, context.getString(R.string.wallpaper_video_access_failed))
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        setLocalVideos(it)
    }
    val videoFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { folder ->
        if (folder != null) setLocalVideos(folder = folder)
    }

    fun browseWithAndroid(mode: WallpaperPickerMode): Boolean = runCatching {
        when (mode) {
            WallpaperPickerMode.Photo -> photoPicker.launch(arrayOf("image/*"))
            WallpaperPickerMode.PhotoFolder -> photoFolderPicker.launch(null)
            WallpaperPickerMode.Videos -> videoPicker.launch(arrayOf("video/*"))
            WallpaperPickerMode.Folder -> videoFolderPicker.launch(null)
        }
    }.onFailure { Actions.toast(context, context.getString(R.string.toast_no_picker)) }.isSuccess

    var wallpaperPicker by remember {
        mutableStateOf<WallpaperPickerMode?>(if (initialPhotoWidgetSlot != null) WallpaperPickerMode.PhotoFolder else null)
    }
    var smbSetupFromPicker by remember { mutableStateOf<WallpaperPickerMode?>(null) }
    fun returnToWallpaperPicker() {
        wallpaperPicker = smbSetupFromPicker
        smbSetupFromPicker = null
        screen = if (photoWidgetSlot == null) SettingsScreen.Wallpaper else SettingsScreen.Widgets
    }

    Dialog(
        onDismissRequest = {
            when {
                smbSetupFromPicker != null -> {
                    BetaDiagnostics.event("Settings dismiss page=$screen destination=WallpaperPicker")
                    returnToWallpaperPicker()
                }
                screen != SettingsScreen.Main -> {
                    BetaDiagnostics.event("Settings dismiss page=$screen destination=Main")
                    screen = SettingsScreen.Main
                }
                else -> {
                    BetaDiagnostics.event("Settings dismiss page=Main destination=Home")
                    onDismiss()
                }
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        FillDialogWindow()
        val generation = LocalHomeArtworkGeneration.current
        if (BetaDiagnostics.enabled) {
            val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
            LaunchedEffect(focused, screen, generation) {
                BetaDiagnostics.event("Settings window focus=$focused page=$screen generation=$generation")
            }
        }
        // A Dialog spawns its own window that re-provides the platform density,
        // so the launcher's ScaledUi doesn't reach here — re-apply it. The
        // dialog's LocalConfiguration is the real (unscaled) device width.
        ScaledUi(uiScaleFactor(config.uiScale, androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            Surface(
                shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .width(440.dp)
                    .fillMaxHeight()
                    .then(if (BetaDiagnostics.enabled) Modifier.drawWithContent {
                        drawContent()
                        BetaDiagnostics.artworkDrawn("settings/$screen", generation, size.width.toInt(), size.height.toInt())
                    } else Modifier)
                    // Same held-button guard as MenuDialog: swallow every select
                    // event, including the first key-up, until the long-press
                    // that opened this sheet has been fully released once.
                    .onPreviewKeyEvent { e ->
                        val select = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
                        when {
                            !select -> false
                            released -> false
                            e.type == KeyEventType.KeyUp -> { released = true; true }
                            else -> true
                        }
                    },
            ) {
                val towardEnd = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
                // Enter from the sheet's outer edge and reverse when going back.
                androidx.compose.animation.AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val forward = targetState != SettingsScreen.Main
                        val dir = if (forward) towardEnd else -towardEnd
                        (androidx.compose.animation.slideInHorizontally(tween(260)) { w -> dir * w } +
                            androidx.compose.animation.fadeIn(tween(260))) togetherWith
                            (androidx.compose.animation.slideOutHorizontally(tween(260)) { w -> -dir * w } +
                                androidx.compose.animation.fadeOut(tween(260)))
                    },
                    label = "settingsScreen",
                ) { target ->
                when (target) {
                    SettingsScreen.Main -> MainScreen(
                        returnTo = settingsReturnTo,
                        scroll = mainMenuScroll,
                        onWallpaper = { openSettings(SettingsScreen.Wallpaper) },
                        onAppContentPreview = { openSettings(SettingsScreen.AppContentPreview) },
                        onDisplay = { openSettings(SettingsScreen.Display) },
                        onStatusBar = { openSettings(SettingsScreen.StatusBar) },
                        onWeather = { openSettings(SettingsScreen.Weather) },
                        onApps = { openSettings(SettingsScreen.Apps) },
                        onRecommendedApps = if (configuredCatalog != null) {
                            { openSettings(SettingsScreen.RecommendedApps) }
                        } else null,
                        onCategories = { openSettings(SettingsScreen.Categories) },
                        onIconPack = { openSettings(SettingsScreen.IconPack) },
                        onParental = { openSettings(SettingsScreen.Parental) },
                        onLauncher = { openSettings(SettingsScreen.Launcher) },
                        onRemoteButtons = { openSettings(SettingsScreen.RemoteButtons) },
                        onSmartHome = { openSettings(SettingsScreen.SmartHome) },
                        onWidgets = { openSettings(SettingsScreen.Widgets) },
                        onAndroidShortcuts = { openSettings(SettingsScreen.AndroidShortcuts) },
                        updatePrompt = updatePrompt,
                        onAbout = { openSettings(SettingsScreen.About) },
                    )
                    SettingsScreen.Wallpaper -> WallpaperScreen(
                        config = config,
                        onSelectBuiltinAerials = {
                            scope.launch {
                                store.update {
                                    it.copy(
                                        useBuiltinAerials = true,
                                        useVideoWallpaper = false,
                                        useCustomWallpaper = false,
                                    )
                                }
                            }
                        },
                        onSelectBuiltinSource = { v ->
                            scope.launch { store.update { it.copy(builtinSource = v) } }
                        },
                        onRestartAerials = onRestartAerials,
                        onSelectAerialQuality = { quality ->
                            scope.launch { store.update { it.copy(aerialQuality = quality) } }
                        },
                        onSetSpeed = { v ->
                            scope.launch { store.update { it.copy(videoSpeed = v) } }
                        },
                        onPreset = { i ->
                            scope.launch {
                                store.update {
                                    it.copy(
                                        wallpaper = i,
                                        useCustomWallpaper = false,
                                        useVideoWallpaper = false,
                                        useBuiltinAerials = false,
                                    )
                                }
                            }
                        },
                        onPickPhoto = { wallpaperPicker = WallpaperPickerMode.Photo },
                        onPickPhotoFolder = { wallpaperPicker = WallpaperPickerMode.PhotoFolder },
                        onPickVideo = { wallpaperPicker = WallpaperPickerMode.Videos },
                        onPickVideoFolder = { wallpaperPicker = WallpaperPickerMode.Folder },
                    )
                    SettingsScreen.AppContentPreview -> AppContentPreviewScreen(
                        config = config,
                        store = store,
                        onTogglePreview = {
                            when {
                                config.appContentPreviewEnabled -> setAppContentPreview(false)
                                TopShelf.hasPermission(context) -> setAppContentPreview(true)
                                else -> tvListingsPermission.launch(READ_TV_LISTINGS)
                            }
                        },
                        onToggleTrailers = {
                            scope.launch { store.update { it.copy(appContentPreviewTrailers = !it.appContentPreviewTrailers) } }
                        },
                        onToggleMuted = {
                            scope.launch { store.update { it.copy(appContentPreviewMuted = !it.appContentPreviewMuted) } }
                        },
                    )
                    SettingsScreen.Display -> DisplayScreen(
                        config = config,
                        store = store,
                        onBack = { screen = SettingsScreen.Main },
                    )
                    SettingsScreen.StatusBar -> StatusBarScreen(
                        config = config,
                        hasTvInputs = hasTvInputs,
                        apps = apps,
                        store = store,
                        onPlaySearchedMood = onPlaySearchedMood,
                        onBack = { screen = SettingsScreen.Main },
                    )
                    SettingsScreen.Weather -> WeatherScreen(
                        apps = apps,
                        config = config,
                        store = store,
                        weatherStatus = weatherStatus,
                        weatherLocationName = weatherLocationName,
                        canRetry = canRetryWeather,
                        onRetry = onRetryWeather,
                        onBack = { screen = SettingsScreen.Main },
                    )
                    SettingsScreen.IconPack -> IconPackScreen(
                        config = config,
                        apps = apps,
                        packs = iconPacks,
                        store = store,
                    )
                    SettingsScreen.Parental -> ParentalSettings(parentalState, parental)
                    SettingsScreen.RecommendedApps -> configuredCatalog?.let { (url, catalog) ->
                        androidx.compose.runtime.key(url) { RecommendedAppsScreen(url, catalog) }
                    }
                    SettingsScreen.Apps -> AppsScreen(
                        apps = apps,
                        config = config,
                        onBack = { screen = SettingsScreen.Main },
                        onLaunch = onLaunchApp,
                        onAppInfo = onAppInfo,
                        onUninstall = onUninstallApp,
                        uninstallFocus = uninstallFocus,
                        onToggleHide = { pkg ->
                            scope.launch {
                                store.update { c ->
                                    c.copy(hidden = if (pkg in c.hidden) c.hidden - pkg else c.hidden + pkg)
                                }
                            }
                        },
                    )
                    SettingsScreen.Categories -> CategoriesScreen(config = config, store = store)
                    SettingsScreen.SmartHome -> SmartHomeSettings(config.homeAssistant, store, onHomeCredentialsChanged)
                    SettingsScreen.Widgets -> WidgetsSettings(
                        config.widgets, apps, store, config.vpnApp, homeAssistant, config.homeAssistant.favorites,
                        config.homeAssistant.includeRoomName, smartHomeWidgetCapacity,
                        initialSlot = initialWidgetSlot,
                        onOpenSmartHomeSettings = { openSettings(SettingsScreen.SmartHome) },
                    ) { slot ->
                        photoWidgetSlot = slot
                        wallpaperPicker = WallpaperPickerMode.PhotoFolder
                    }
                    SettingsScreen.AndroidShortcuts -> AndroidShortcutsScreen()
                    SettingsScreen.About -> AboutScreen(
                        updateChannel = config.updateChannel.takeIf { BuildConfig.GITHUB_UPDATES },
                        onSelectChannel = { channel -> scope.launch { store.update { it.copy(updateChannel = channel) } } },
                    )
                    SettingsScreen.RemoteButtons -> RemoteButtonSettingsScreen(
                        config.remoteButtons, apps, store, config.moodSearchQuery, hasTvInputs,
                        onStartAccessibilitySetup = onStartRemoteAccessibilitySetup,
                    )
                    SettingsScreen.Launcher -> LauncherSettingsSubscreen(
                        config = config,
                        store = store,
                        onBack = { screen = SettingsScreen.Main },
                        onRerunWizard = onRerunWizard,
                        onHomeSetupComplete = onHomeSetupComplete,
                        smbProfile = smbProfile,
                        onBackFromSmb = if (smbSetupFromPicker != null) ::returnToWallpaperPicker else null,
                        onSmbChanged = { profile ->
                            store.update { it.copy(smbSetup = profile?.setup) }
                            smbProfile = profile
                            if (isSmbWallpaper(config.videoFolderUri) || config.videoUris.any(::isSmbWallpaper) ||
                                isSmbWallpaper(config.photoFolderUri) || config.photoFiles.any(::isSmbWallpaper)
                            ) {
                                onWallpaperChanged()
                            }
                        },
                    )
                }
                }
            }
        }
        }
    }
    wallpaperPicker?.let { mode ->
        val pickFolder = mode.folder
        WallpaperFilePicker(
            mode = mode,
            deviceMediaEnabled = BuildConfig.GITHUB_UPDATES,
            smbProfile = smbProfile?.takeIf { it.verified },
            selectedFiles = if (mode.photo) config.photoFiles
                else config.indexedVideoFiles + config.videoUris.filter(::isSmbWallpaper),
            onSelect = { sources ->
                val smb = isSmbWallpaper(sources.first())
                when {
                    mode.photo && pickFolder -> {
                        val slot = photoWidgetSlot
                        photoWidgetSlot = null
                        if (slot == null) setPhotos(folder = sources.single())
                        else scope.launch { savePhotoWidget(slot, sources.single()) }
                    }
                    mode.photo -> setPhotos(files = sources)
                    pickFolder && smb -> setLocalVideos(smbFolder = sources.single())
                    pickFolder -> setLocalVideos(indexedFolder = sources.single())
                    smb -> setLocalVideos(smbFiles = sources)
                    else -> setLocalVideos(indexedFiles = sources)
                }
                wallpaperPicker = null
            },
            onAndroidBrowse = if (!BuildConfig.GITHUB_UPDATES) {
                { if (browseWithAndroid(mode)) wallpaperPicker = null }
            } else null,
            onConfigureSmb = {
                smbSetupFromPicker = mode
                wallpaperPicker = null
                screen = SettingsScreen.Launcher
            },
            onDismiss = {
                wallpaperPicker = null
                photoWidgetSlot = null
            },
        )
    }
}

/* ------------------------------ main menu ------------------------------ */

@Composable
private fun MainScreen(
    returnTo: SettingsScreen,
    scroll: androidx.compose.foundation.ScrollState,
    onWallpaper: () -> Unit,
    onAppContentPreview: () -> Unit,
    onDisplay: () -> Unit,
    onStatusBar: () -> Unit,
    onWeather: () -> Unit,
    onApps: () -> Unit,
    onRecommendedApps: (() -> Unit)?,
    onCategories: () -> Unit,
    onIconPack: () -> Unit,
    onParental: () -> Unit,
    onLauncher: () -> Unit,
    onRemoteButtons: () -> Unit,
    onSmartHome: () -> Unit,
    onWidgets: () -> Unit,
    onAndroidShortcuts: () -> Unit,
    updatePrompt: AppUpdatePrompt?,
    onAbout: () -> Unit,
) {
    val context = LocalContext.current
    val focus = initialFocus()
    val target = if (returnTo == SettingsScreen.RecommendedApps && onRecommendedApps == null) {
        SettingsScreen.Apps
    } else returnTo
    fun focusFor(row: SettingsScreen) = if (row == target) Modifier.focusRequester(focus) else Modifier
    SettingsPage(scroll) {
        SettingsTitle(stringResource(R.string.settings_title))

        // ---- Content: what shows on the home screen ----
        SettingsSectionLabel(stringResource(R.string.group_content).uppercase())
        SettingsItem(
            onClick = onApps,
            modifier = focusFor(SettingsScreen.Apps),
            headlineContent = { Text(stringResource(R.string.item_app)) },
            supportingContent = { Text(stringResource(R.string.item_app_sub)) },
            leadingContent = { Icon(AppIcons.Apps, contentDescription = null) },
        )
        if (onRecommendedApps != null) {
            SettingsItem(
                onClick = onRecommendedApps,
                modifier = focusFor(SettingsScreen.RecommendedApps),
                headlineContent = { Text(stringResource(R.string.recommended_title)) },
                leadingContent = { Icon(AppIcons.Download, contentDescription = null) },
            )
        }
        SettingsItem(
            onClick = onCategories,
            modifier = focusFor(SettingsScreen.Categories),
            headlineContent = { Text(stringResource(R.string.item_sections)) },
            leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
        )
        SettingsItem(
            onClick = onIconPack,
            modifier = focusFor(SettingsScreen.IconPack),
            headlineContent = { Text(stringResource(R.string.item_icon_pack)) },
            supportingContent = { Text(stringResource(R.string.item_icon_pack_sub)) },
            leadingContent = { Icon(AppIcons.Palette, contentDescription = null) },
        )

        SettingsItem(
            onClick = onParental,
            modifier = focusFor(SettingsScreen.Parental),
            headlineContent = { Text(stringResource(R.string.parental_controls)) },
            leadingContent = { Icon(AppIcons.Lock, contentDescription = null) },
        )

        // ---- Appearance: how it looks ----
        SettingsSectionLabel(stringResource(R.string.group_appearance).uppercase())
        SettingsItem(
            onClick = onDisplay,
            modifier = focusFor(SettingsScreen.Display),
            headlineContent = { Text(stringResource(R.string.item_display)) },
            supportingContent = { Text(stringResource(R.string.item_display_sub)) },
            leadingContent = { Icon(AppIcons.Display, contentDescription = null) },
        )
        SettingsItem(
            onClick = onWallpaper,
            modifier = focusFor(SettingsScreen.Wallpaper),
            headlineContent = { Text(stringResource(R.string.item_wallpaper)) },
            supportingContent = { Text(stringResource(R.string.item_wallpaper_sub)) },
            leadingContent = { Icon(AppIcons.Image, contentDescription = null) },
        )
        SettingsItem(
            onClick = onAppContentPreview,
            modifier = focusFor(SettingsScreen.AppContentPreview),
            headlineContent = { Text(stringResource(R.string.app_content_preview)) },
            supportingContent = { Text(stringResource(R.string.app_content_preview_desc)) },
            leadingContent = { Icon(AppIcons.ContentPreview, contentDescription = null) },
        )
        SettingsItem(
            onClick = onStatusBar,
            modifier = focusFor(SettingsScreen.StatusBar),
            headlineContent = { Text(stringResource(R.string.item_statusbar)) },
            supportingContent = { Text(stringResource(R.string.item_statusbar_sub)) },
            leadingContent = { Icon(AppIcons.Wifi, contentDescription = null) },
        )
        SettingsItem(
            onClick = onWeather,
            modifier = focusFor(SettingsScreen.Weather),
            headlineContent = { Text(stringResource(R.string.item_weather)) },
            supportingContent = { Text(stringResource(R.string.weather_find_city_sub)) },
            leadingContent = { Icon(AppIcons.WeatherPartlyCloudy, contentDescription = null) },
        )
        SettingsItem(
            onClick = onSmartHome,
            modifier = focusFor(SettingsScreen.SmartHome),
            headlineContent = { Text(stringResource(R.string.smart_home)) },
            leadingContent = { Icon(AppIcons.Home, null) },
        )

        // ---- System ----
        SettingsSectionLabel(stringResource(R.string.group_system).uppercase())
        SettingsItem(
            onClick = onLauncher,
            modifier = focusFor(SettingsScreen.Launcher),
            headlineContent = { Text(stringResource(R.string.item_launcher_settings)) },
            supportingContent = { Text(stringResource(R.string.item_launcher_settings_sub)) },
            leadingContent = {
                Icon(painterResource(R.drawable.brand_silhouette), contentDescription = null, modifier = Modifier.size(24.dp))
            },
        )
        SettingsItem(
            onClick = onRemoteButtons,
            modifier = focusFor(SettingsScreen.RemoteButtons),
            headlineContent = { Text(stringResource(R.string.remote_buttons)) },
            supportingContent = { Text(stringResource(R.string.remote_buttons_description)) },
            leadingContent = { Icon(AppIcons.Dpad, null) },
        )
        SettingsItem(
            onClick = onWidgets,
            modifier = focusFor(SettingsScreen.Widgets),
            headlineContent = { Text(stringResource(R.string.widgets)) },
            leadingContent = { Icon(AppIcons.Apps, null) },
        )
        SettingsItem(
            onClick = onAndroidShortcuts,
            modifier = focusFor(SettingsScreen.AndroidShortcuts),
            headlineContent = {
                Text(stringResource(if (Actions.isFireTv(context)) R.string.fire_tv_shortcuts else R.string.android_shortcuts))
            },
            leadingContent = { Icon(AppIcons.Shortcut, contentDescription = null) },
        )
        SettingsItem(
            onClick = { Actions.openSystemSettings(context) },
            headlineContent = {
                Text(stringResource(if (Actions.isFireTv(context)) R.string.item_fire_tv_settings else R.string.item_android_settings))
            },
            leadingContent = { Icon(AppIcons.Gear, contentDescription = null) },
        )
        if (updatePrompt != null) {
            val status = updatePrompt.checkStatus
            SettingsItem(
                onClick = updatePrompt::checkNow,
                headlineContent = { Text(stringResource(R.string.update_check_now)) },
                supportingContent = status?.let { state ->
                    { Text(stringResource(state.message)) }
                },
                leadingContent = { Icon(AppIcons.Bell, contentDescription = null) },
            )
        }
        SettingsItem(
            onClick = onAbout,
            modifier = focusFor(SettingsScreen.About),
            headlineContent = { Text(stringResource(R.string.item_about)) },
            leadingContent = { Icon(AppIcons.Info, contentDescription = null) },
        )
    }
}

/* ------------------------------ about ------------------------------ */

@Composable
private fun AboutScreen(
    updateChannel: UpdateChannel?,
    onSelectChannel: (UpdateChannel) -> Unit,
) {
    val context = LocalContext.current
    var submittingLog by remember { mutableStateOf(false) }
    SettingsPage {
        SettingsTitle(stringResource(R.string.item_about))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(start = 8.dp, top = 4.dp),
        ) {
            BrandLogo(Modifier.size(44.dp))
            Column {
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "v" + (runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrDefault("?")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            stringResource(R.string.about_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 12.dp),
        )

        if (updateChannel != null) {
            val focus = initialFocus()
            SelectorRow(
                modifier = Modifier.focusRequester(focus),
                label = stringResource(R.string.update_channel),
                value = stringResource(updateChannel.label()),
                steps = UpdateChannel.entries.size,
                current = updateChannel.ordinal,
                onSelect = { onSelectChannel(UpdateChannel.entries[it]) },
            )
        }

        if (updateChannel == UpdateChannel.Beta) {
            SettingsItem(
                onClick = {
                    val cloud = TelegramCloudBackup.get(context)
                    if (cloud.isConfigured()) submittingLog = true
                    else Actions.toast(context, cloud.unavailableMessage())
                },
                headlineContent = { Text(stringResource(R.string.submit_log)) },
                leadingContent = { Icon(AppIcons.Save, contentDescription = null) },
            )
        }

        SettingsSectionLabel(stringResource(R.string.about_foss).uppercase())
        Text(
            stringResource(R.string.about_license),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
        // Source code
        Text(
            stringResource(R.string.about_source) + "  ·  " + stringResource(R.string.github_url),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp),
        )

        Text(
            stringResource(R.string.about_thirdparty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 14.dp, bottom = 8.dp),
        )
        Image(
            painter = painterResource(R.drawable.tmdb_attribution),
            contentDescription = "TMDB",
            modifier = Modifier.padding(start = 8.dp).width(72.dp).height(24.dp),
        )
        Text(
            stringResource(R.string.tmdb_attribution),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
    if (submittingLog) SubmitDiagnostics { submittingLog = false }
}

private fun UpdateChannel.label() = when (this) {
    UpdateChannel.Stable -> R.string.update_channel_stable
    UpdateChannel.Beta -> R.string.update_channel_beta
}

/* ------------------------------ display ------------------------------ */

@Composable
private fun DisplayScreen(
    config: LauncherConfig,
    store: ConfigStore,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    fun update(transform: (LauncherConfig) -> LauncherConfig) {
        scope.launch { store.update(transform) }
    }
    SettingsPage {
        SettingsTitle(stringResource(R.string.item_display))
        DisplayControls(config, Modifier.focusRequester(initialFocus()), ::update)
    }
}

@Composable
internal fun DisplayControls(
    config: LauncherConfig,
    layoutModifier: Modifier,
    update: ((LauncherConfig) -> LauncherConfig) -> Unit,
) {
    SettingsSectionLabel(stringResource(R.string.section_layout).uppercase())
    val layoutIndex = config.layout.coerceIn(HomeLayoutLabels.indices)
    SelectorRow(
        modifier = layoutModifier,
        label = stringResource(R.string.view_mode),
        value = stringResource(HomeLayoutLabels[layoutIndex]),
        description = when (config.layout) {
            LAYOUT_GRID -> stringResource(R.string.mode_grid_desc)
            LAYOUT_DOCK -> stringResource(R.string.mode_dock_desc)
            LAYOUT_FIXED_DOCK -> stringResource(R.string.mode_fixed_dock_desc)
            else -> stringResource(R.string.mode_carousel_desc)
        },
        steps = HomeLayoutLabels.size,
        current = layoutIndex,
        onSelect = { v -> update { it.copy(layout = v) } },
    )
    if (config.layout == LAYOUT_FIXED_DOCK) {
        SelectorRow(
            label = stringResource(R.string.fixed_dock_shows_apps),
            value = stringResource(if (config.fixedDockShowsApps) R.string.option_yes else R.string.option_no),
            steps = 2,
            current = if (config.fixedDockShowsApps) 1 else 0,
            onSelect = { index -> update { it.copy(fixedDockShowsApps = index == 1) } },
        )
    }
    if (config.layout == LAYOUT_FIXED_DOCK && !config.fixedDockShowsApps) {
        val current = fixedDockOverflowIndex(config.fixedDockOverflowPercent)
        val locale = LocalConfiguration.current.locales[0]
        val formatter = remember(locale) { java.text.NumberFormat.getPercentInstance(locale) }
        SelectorRow(
            label = stringResource(R.string.fixed_dock_overflow),
            value = formatter.format(FIXED_DOCK_OVERFLOW_LEVELS[current] / 100.0),
            steps = FIXED_DOCK_OVERFLOW_LEVELS.size,
            current = current,
            onSelect = { index -> update { it.copy(fixedDockOverflowPercent = FIXED_DOCK_OVERFLOW_LEVELS[index]) } },
        )
    }
    DimmingSelector(config.scrimMode) { mode -> update { it.copy(scrimMode = mode) } }
    val glassStyle = resolveGlassStyle(config.glassStyle)
    SelectorRow(
        label = stringResource(R.string.glass_style),
        value = stringResource(
            if (glassStyle == GLASS_STYLE_LIQUID) R.string.glass_liquid else R.string.glass_transparent,
        ),
        description = stringResource(R.string.glass_liquid_hint),
        steps = 2,
        current = glassStyle,
        onSelect = { style -> update { it.copy(glassStyle = style) } },
    )
    GlassTintSelector(config.glassTintPercent) { percent -> update { it.copy(glassTintPercent = percent) } }
    val accentIndex = config.accent.coerceIn(ACCENTS.indices)
    val accent = ACCENTS[accentIndex]
    SelectorRow(
        label = stringResource(R.string.accent_color),
        value = stringResource(accent.label),
        steps = ACCENTS.size,
        current = accentIndex,
        onSelect = { index -> update { it.copy(accent = index) } },
        swatch = accent.color,
    )
    val ringWidthLabels = listOf(R.string.size_s, R.string.size_medium, R.string.size_l)
    val ringWidthIndex = config.focusRingWidth.coerceIn(ringWidthLabels.indices)
    SelectorRow(
        label = stringResource(R.string.focus_ring_width),
        value = stringResource(ringWidthLabels[ringWidthIndex]),
        steps = ringWidthLabels.size,
        current = ringWidthIndex,
        onSelect = { index -> update { it.copy(focusRingWidth = index) } },
    )
    SettingsSectionLabel(stringResource(R.string.section_elements).uppercase())
    AppLabelsSetting(config.showAppLabels) { update { it.copy(showAppLabels = !it.showAppLabels) } }
    // Section names are only drawn in carousel/grid — hide the toggle in dock.
    if (!config.layout.isDockLayout()) {
        SettingsItem(
            onClick = { update { it.copy(showCategoryNames = !it.showCategoryNames) } },
            headlineContent = { Text(stringResource(R.string.section_names_label)) },
            trailingContent = { CheckMark(checked = config.showCategoryNames) },
        )
    }
    SettingsSectionLabel(stringResource(R.string.section_size).uppercase())
    run {
        val labels = listOf(stringResource(R.string.scale_auto), "75%", "90%", "100%", "115%", "130%")
        val idx = config.uiScale.coerceIn(0, labels.size - 1)
        SelectorRow(
            label = stringResource(R.string.ui_scale),
            value = labels[idx],
            description = if (idx == 0) stringResource(R.string.ui_scale_auto_sub) else null,
            steps = labels.size,
            current = idx,
            onSelect = { v -> update { it.copy(uiScale = v) } },
        )
    }
    SelectorRow(
        label = stringResource(R.string.roundness),
        value = listOf(stringResource(R.string.size_xs), stringResource(R.string.size_s), stringResource(R.string.size_n), stringResource(R.string.size_l), stringResource(R.string.size_xl))[config.cornerRadius.coerceIn(0, 4)],
        steps = 5,
        current = config.cornerRadius.coerceIn(0, 4),
        onSelect = { v -> update { it.copy(cornerRadius = v) } },
    )
    val iconSizes = listOf(
        ICON_SCALE_EXTRA_SMALL to R.string.icon_size_extra_small,
        0 to R.string.icon_size_compact,
        1 to R.string.size_s,
        2 to R.string.size_n,
        3 to R.string.size_l,
        4 to R.string.size_xl,
    )
    val iconSizeIndex = iconSizes.indexOfFirst { it.first == config.iconScale }
        .takeIf { it >= 0 } ?: (config.iconScale.coerceIn(0, 4) + 1)
    SelectorRow(
        label = stringResource(R.string.icon_size),
        value = stringResource(iconSizes[iconSizeIndex].second),
        steps = iconSizes.size,
        current = iconSizeIndex,
        onSelect = { index -> update { it.copy(iconScale = iconSizes[index].first) } },
    )
    SelectorRow(
        label = stringResource(R.string.spacing),
        value = listOf(stringResource(R.string.size_xs), stringResource(R.string.size_s), stringResource(R.string.size_n), stringResource(R.string.size_l), stringResource(R.string.size_xl))[config.spacing.coerceIn(0, 4)],
        steps = 5,
        current = config.spacing.coerceIn(0, 4),
        onSelect = { v -> update { it.copy(spacing = v) } },
    )
}

/**
 * D-pad selector row: Left/Right changes the value directly, OK cycles.
 */
@Composable
internal fun SelectorRow(
    label: String,
    value: String,
    steps: Int,
    current: Int,
    onSelect: (Int) -> Unit,
    description: String? = null,
    modifier: Modifier = Modifier,
    swatch: Color? = null,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val towardEnd = if (rtl) -1 else 1
    SettingsItem(
        onClick = { onSelect((current + 1) % steps) },
        headlineContent = { Text(label) },
        supportingContent = { if (description != null) Text(description) },
        trailingContent = {
            Row(
                Modifier.widthIn(max = 156.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SettingsRowGap),
            ) {
                Text(if (rtl) "►" else "◄")
                if (swatch != null) {
                    Box(
                        Modifier.size(14.dp)
                            .background(swatch, CircleShape)
                            .border(1.dp, LocalContentColor.current.copy(alpha = 0.55f), CircleShape),
                    )
                }
                Text(value, Modifier.weight(1f, fill = false), textAlign = TextAlign.Center)
                Text(if (rtl) "◄" else "►")
            }
        },
        modifier = modifier.onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionLeft -> { onSelect((current - towardEnd + steps) % steps); true }
                Key.DirectionRight -> { onSelect((current + towardEnd + steps) % steps); true }
                else -> false
            }
        },
    )
}

@Composable
private fun DimmingSelector(
    mode: Int,
    onSelect: (Int) -> Unit,
) {
    val options = listOf(R.string.dim_top_bottom, R.string.dim_top, R.string.dim_bottom, R.string.dim_full, R.string.dim_off)
    val current = mode.coerceIn(options.indices)
    SelectorRow(
        label = stringResource(R.string.dim_label),
        value = stringResource(options[current]),
        steps = options.size,
        current = current,
        onSelect = onSelect,
    )
}

@Composable
internal fun GlassTintSelector(percent: Int, onSelect: (Int) -> Unit) {
    val step = glassTintStep(percent)
    val locale = LocalConfiguration.current.locales[0]
    val formatter = remember(locale) { java.text.NumberFormat.getPercentInstance(locale) }
    SelectorRow(
        label = stringResource(R.string.glass_tint),
        value = formatter.format(step * GLASS_TINT_STEP_PERCENT / 100.0),
        steps = GLASS_TINT_STEPS,
        current = step,
        onSelect = { onSelect(it * GLASS_TINT_STEP_PERCENT) },
    )
}

/* --------------- app list: icon + name launches, ⓘ = app info --------------- */

@Composable
private fun AppsScreen(
    apps: List<AppEntry>,
    config: LauncherConfig,
    onBack: () -> Unit,
    onLaunch: (String) -> Unit,
    onAppInfo: (String) -> Unit,
    onUninstall: (String) -> Unit,
    uninstallFocus: UninstallFocus?,
    onToggleHide: (String) -> Unit,
) {
    val catNames = remember(config.categories) { config.categories.associate { it.id to it.name } }

    Column(Modifier.fillMaxSize().padding(SettingsPageInset)) {
        SettingsTitle(stringResource(R.string.item_app))
        Text(
            stringResource(R.string.app_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp, start = 8.dp),
        )
        val f = initialFocus()
        val list = rememberLazyListState()
        val windowFocused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
        LaunchedEffect(uninstallFocus, apps, windowFocused) {
            if (!windowFocused) return@LaunchedEffect
            val target = uninstallFocus ?: return@LaunchedEffect
            val index = apps.indexOfFirst { it.pkg == target.position.packageName }
            if (index >= 0) {
                list.scrollToItem(index)
                target.request()
            }
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            verticalArrangement = Arrangement.spacedBy(SettingsRowGap),
        ) {
            items(apps.size, key = { apps[it].pkg }) { i ->
                val app = apps[i]
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SettingsControlGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        SettingsItem(
                            onClick = { onLaunch(app.pkg) },
                            modifier = (if (i == 0) Modifier.focusRequester(f) else Modifier)
                                .then(uninstallFocus?.modifierFor(app.pkg) ?: Modifier),
                            headlineContent = { Text(app.label) },
                            supportingContent = {
                                val names = AppRepository.sectionsOf(app, config)
                                    .mapNotNull { catNames[it] }
                                val suffix = if (app.pkg in config.hidden) " · " + stringResource(R.string.hidden_tag) else ""
                                Text(names.joinToString(" · ").ifEmpty { stringResource(R.string.no_section) } + suffix)
                            },
                            leadingContent = { AppThumb(app) },
                        )
                    }
                    val isHidden = app.pkg in config.hidden
                    SettingsIconButton(
                        if (isHidden) AppIcons.Hide else AppIcons.Show,
                        stringResource(if (isHidden) R.string.menu_unhide else R.string.menu_hide),
                    ) { onToggleHide(app.pkg) }
                    SettingsIconButton(AppIcons.Info, stringResource(R.string.menu_app_info)) { onAppInfo(app.pkg) }
                    SettingsIconButton(AppIcons.Delete, stringResource(R.string.menu_uninstall)) { onUninstall(app.pkg) }
                }
            }
        }
    }
}

/** Small leading artwork for list rows: banner if the app ships one, else icon. */
@Composable
private fun AppThumb(app: AppEntry) {
    when {
        app.banner != null -> Image(
            bitmap = app.banner,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 52.dp, height = 30.dp)
                .clip(RoundedCornerShape(5.dp)),
        )
        app.icon != null -> Image(
            bitmap = app.icon,
            contentDescription = null,
            modifier = Modifier.size(30.dp),
        )
        else -> Box(
            Modifier
                .size(width = 52.dp, height = 30.dp)
                .background(Color.White.copy(alpha = 0.1f), RoundedCornerShape(5.dp))
        )
    }
}

/* ------------------------------ launcher settings ------------------------------ */

private enum class LauncherPane { Menu, Home, Language, RecommendedApps, Smb, Save, Load }

@Composable
private fun LauncherSettingsSubscreen(
    config: LauncherConfig,
    store: ConfigStore,
    onBack: () -> Unit,
    onRerunWizard: () -> Unit,
    onHomeSetupComplete: () -> Unit,
    smbProfile: SmbProfile?,
    onSmbChanged: suspend (SmbProfile?) -> Unit,
    onBackFromSmb: (() -> Unit)?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cloud = remember { TelegramCloudBackup.get(context.applicationContext) }
    val session by cloud.session.collectAsStateWithLifecycle(CloudSession.Empty)
    var pane by remember { mutableStateOf(if (onBackFromSmb == null) LauncherPane.Menu else LauncherPane.Smb) }
    var launcherReturnTo by remember { mutableStateOf(LauncherPane.Home) }
    val launcherMenuScroll = rememberScrollState()
    fun openPane(target: LauncherPane) {
        launcherReturnTo = target
        pane = target
        BetaDiagnostics.event("Launcher settings page=$target")
    }
    var pendingCloud by remember { mutableStateOf<LauncherPane?>(null) }
    var confirmWizardRerun by remember { mutableStateOf(false) }
    var showAuth by remember { mutableStateOf(false) }
    LaunchedEffect(cloud) { cloud.warmup() }

    if (pane != LauncherPane.Menu) {
        BackHandler {
            if (pane == LauncherPane.Smb && onBackFromSmb != null) onBackFromSmb()
            else pane = LauncherPane.Menu
        }
    }

    val savePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val text = ConfigBackup.encode(store.portableBackup())
                    val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("No output stream")
                    output.bufferedWriter().use { it.write(text) }
                }.isSuccess
            }
            BetaDiagnostics.event("Document backup save successful=$saved")
            Actions.toast(context, context.getString(if (saved) R.string.toast_config_saved else R.string.toast_config_save_failed))
        }
    }
    fun saveLocal() {
        scope.launch {
            val ok = runCatching { store.exportTo(ConfigStore.defaultLocalFile()) }.isSuccess
            if (ok) Actions.toast(context, context.getString(R.string.toast_config_saved_local))
            else runCatching { savePicker.launch(ConfigStore.LOCAL_FILE) }
                .onFailure { Actions.toast(context, context.getString(R.string.toast_config_save_failed)) }
        }
    }

    fun applyLoaded(loaded: BackupDocument?) {
        scope.launch {
            if (loaded != null) {
                val saved = runCatching { store.restore(loaded) }.isSuccess
                BetaDiagnostics.event("Settings backup applied successful=$saved")
                Actions.toast(context, context.getString(
                    if (saved) R.string.toast_config_loaded else R.string.toast_config_bad,
                ))
            } else {
                BetaDiagnostics.event("Settings backup rejected: missing or invalid document")
                Actions.toast(context, context.getString(R.string.toast_config_bad))
            }
        }
    }

    fun saveCloud() {
        scope.launch {
            val result = runCatching { cloud.saveConfig(store.portableBackup()) }
            when (val error = result.exceptionOrNull()) {
                is NeedTelegramLogin, is CloudNotConfigured -> {
                    if (!cloud.isConfigured()) {
                        Actions.toast(context, cloud.unavailableMessage())
                    } else {
                        pendingCloud = LauncherPane.Save
                        showAuth = true
                    }
                }
                null -> {
                    HomeDiagnostics.record(context, "Telegram Cloud Save confirmed")
                    android.util.Log.i("CouchyTelegram", "Cloud Save confirmed")
                    Actions.toast(context, context.getString(R.string.toast_config_saved_cloud))
                }
                else -> {
                    if (error is kotlinx.coroutines.CancellationException &&
                        error !is kotlinx.coroutines.TimeoutCancellationException
                    ) throw error
                    val requestFailure = error as? TelegramRequestFailure
                    val detail = requestFailure?.diagnostic ?: error.javaClass.simpleName
                    HomeDiagnostics.record(context, "Telegram Cloud Save failed: $detail")
                    android.util.Log.w("CouchyTelegram", detail)
                    val message = context.getString(R.string.toast_cloud_save_fail)
                    val code = requestFailure?.code?.takeIf { it != 0 }
                    val request = if (code != null) "${requestFailure.method} $code" else null
                    val explanation = listOfNotNull(request, requestFailure?.reason).joinToString(" · ")
                    Actions.toast(context, if (explanation.isBlank()) message else "$message\n$explanation")
                }
            }
        }
    }

    fun loadCloud() {
        scope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { cloud.loadConfig() } }
            val error = result.exceptionOrNull()
            if (error != null) BetaDiagnostics.failure("Telegram backup lookup", error)
            else BetaDiagnostics.event("Telegram backup lookup found=${result.getOrNull() != null}")
            when (val e = result.exceptionOrNull()) {
                is NeedTelegramLogin, is CloudNotConfigured -> {
                    if (!cloud.isConfigured()) {
                        Actions.toast(context, cloud.unavailableMessage())
                    } else {
                        pendingCloud = LauncherPane.Load
                        showAuth = true
                    }
                }
                null -> {
                    val loaded = result.getOrNull()
                    if (loaded == null) {
                        Actions.toast(context, context.getString(R.string.toast_cloud_load_missing))
                    } else {
                        applyLoaded(loaded)
                    }
                }
                else -> {
                    Actions.toast(context, context.getString(R.string.toast_cloud_load_fail))
                    android.util.Log.w("Couchy", "cloud load failed", e)
                }
            }
        }
    }

    fun onCloudChosen(which: LauncherPane) {
        if (!cloud.isConfigured()) {
            Actions.toast(context, cloud.unavailableMessage())
            return
        }
        if (session.signedIn) {
            if (which == LauncherPane.Save) saveCloud() else loadCloud()
        } else {
            pendingCloud = which
            showAuth = true
        }
    }

    val loadPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            ConfigBackup.readDocument(input)
                        }
                    }.getOrNull()
                }
                applyLoaded(loaded)
            }
        }
    }

    when (pane) {
        LauncherPane.Home -> HomeLauncherScreen(onHomeSetupComplete)
        LauncherPane.RecommendedApps -> RecommendedAppsSettings(config, store)
        LauncherPane.Smb -> SmbSettings(config.smbSetup, smbProfile, onChanged = onSmbChanged)
        LauncherPane.Language -> LanguageScreen(
            config = config, store = store, onBack = { pane = LauncherPane.Menu },
        )
        LauncherPane.Save ->         BackupTargetScreen(
            title = stringResource(R.string.item_save_config),
            localLabel = stringResource(R.string.item_save_local),
            localSub = stringResource(R.string.item_save_local_sub),
            localIcon = AppIcons.Save,
            cloudLabel = stringResource(R.string.item_save_cloud),
            cloudSub = stringResource(R.string.item_save_cloud_sub),
            session = session,
            onLocal = { saveLocal() },
            onCloud = { onCloudChosen(LauncherPane.Save) },
            onDisconnect = { scope.launch { cloud.signOut() } },
        )
        LauncherPane.Load ->         BackupTargetScreen(
            title = stringResource(R.string.item_load_config),
            localLabel = stringResource(R.string.item_load_local),
            localSub = stringResource(R.string.item_load_local_sub),
            localIcon = AppIcons.Folder,
            cloudLabel = stringResource(R.string.item_load_cloud),
            cloudSub = stringResource(R.string.item_load_cloud_sub),
            session = session,
            onLocal = {
                runCatching { loadPicker.launch(arrayOf("application/json", "*/*")) }
                    .onFailure { Actions.toast(context, context.getString(R.string.toast_no_picker)) }
            },
            onCloud = { onCloudChosen(LauncherPane.Load) },
            onDisconnect = { scope.launch { cloud.signOut() } },
        )
        LauncherPane.Menu -> SettingsPage(launcherMenuScroll) {
            SettingsTitle(stringResource(R.string.item_launcher_settings))
            val focus = initialFocus()
            fun focusFor(row: LauncherPane) = if (row == launcherReturnTo) Modifier.focusRequester(focus) else Modifier
            SettingsItem(
                onClick = { openPane(LauncherPane.Home) },
                modifier = focusFor(LauncherPane.Home),
                headlineContent = { Text(stringResource(R.string.home_launcher_title)) },
                supportingContent = { Text(stringResource(R.string.home_launcher_settings_sub)) },
                leadingContent = { Icon(AppIcons.Apps, contentDescription = null) },
            )
            SettingsItem(
                onClick = { openPane(LauncherPane.Language) },
                modifier = focusFor(LauncherPane.Language),
                headlineContent = { Text(stringResource(R.string.item_language)) },
                supportingContent = { Text(stringResource(R.string.item_language_sub)) },
                leadingContent = { Icon(AppIcons.Language, contentDescription = null) },
            )
            if (BuildConfig.GITHUB_UPDATES && !BuildConfig.DEBUG) {
                SettingsItem(
                    onClick = { openPane(LauncherPane.RecommendedApps) },
                    modifier = focusFor(LauncherPane.RecommendedApps),
                    headlineContent = { Text(stringResource(R.string.recommended_settings)) },
                    supportingContent = { Text(stringResource(R.string.recommended_settings_sub)) },
                    leadingContent = { Icon(AppIcons.Download, contentDescription = null) },
                )
            }
            SettingsItem(
                onClick = { openPane(LauncherPane.Smb) },
                modifier = focusFor(LauncherPane.Smb),
                headlineContent = { Text(stringResource(R.string.smb_setup)) },
                supportingContent = { Text(config.smbSetup?.name ?: stringResource(R.string.smb_setup_description)) },
                leadingContent = { Icon(AppIcons.Wifi, contentDescription = null) },
            )
            SettingsItem(
                onClick = { openPane(LauncherPane.Save) },
                modifier = focusFor(LauncherPane.Save),
                headlineContent = { Text(stringResource(R.string.item_save_config)) },
                supportingContent = { Text(stringResource(R.string.item_save_config_sub)) },
                leadingContent = { Icon(AppIcons.Save, contentDescription = null) },
            )
            SettingsItem(
                onClick = { openPane(LauncherPane.Load) },
                modifier = focusFor(LauncherPane.Load),
                headlineContent = { Text(stringResource(R.string.item_load_config)) },
                supportingContent = { Text(stringResource(R.string.item_load_config_sub)) },
                leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
            )
            SettingsItem(
                onClick = { confirmWizardRerun = true },
                headlineContent = { Text(stringResource(R.string.rerun_wizard)) },
                supportingContent = { Text(stringResource(R.string.rerun_wizard_sub)) },
                leadingContent = { Icon(AppIcons.Play, contentDescription = null) },
            )
        }
    }

    if (confirmWizardRerun) {
        val dismiss = { confirmWizardRerun = false }
        Dialog(onDismissRequest = dismiss) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(Modifier.width(400.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        stringResource(R.string.rerun_wizard_confirm),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val cancelFocus = initialFocus()
                    Column(verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                        SettingsButton(
                            onClick = dismiss,
                            modifier = Modifier.fillMaxWidth().focusRequester(cancelFocus),
                        ) { Text(stringResource(R.string.cancel)) }
                        SettingsButton(
                            onClick = {
                                dismiss()
                                onRerunWizard()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(stringResource(R.string.rerun_wizard)) }
                    }
                }
            }
        }
    }

    if (showAuth) {
        TelegramAuthDialog(
            backup = cloud,
            onSuccess = {
                showAuth = false
                val next = pendingCloud
                pendingCloud = null
                when (next) {
                    LauncherPane.Save -> saveCloud()
                    LauncherPane.Load -> loadCloud()
                    else -> {}
                }
            },
            onDismiss = {
                showAuth = false
                pendingCloud = null
            },
        )
    }
}

@Composable
private fun BackupTargetScreen(
    title: String,
    localLabel: String,
    localSub: String,
    localIcon: androidx.compose.ui.graphics.vector.ImageVector,
    cloudLabel: String,
    cloudSub: String,
    session: CloudSession,
    onLocal: () -> Unit,
    onCloud: () -> Unit,
    onDisconnect: () -> Unit,
) {
    SettingsPage {
        SettingsTitle(title)
        val f = initialFocus()
        SettingsItem(
            onClick = onLocal,
            modifier = Modifier.focusRequester(f),
            headlineContent = { Text(localLabel) },
            supportingContent = { Text(localSub) },
            leadingContent = { Icon(localIcon, contentDescription = null) },
        )
        val cloudHint = if (session.signedIn && session.accountLabel.isNotBlank()) {
            stringResource(R.string.cloud_signed_in, session.accountLabel)
        } else {
            stringResource(R.string.cloud_sign_in_hint)
        }
        SettingsItem(
            onClick = onCloud,
            headlineContent = { Text(cloudLabel) },
            supportingContent = { Text("$cloudSub\n$cloudHint") },
            leadingContent = { Icon(AppIcons.Cloud, contentDescription = null) },
        )
        if (session.signedIn) {
            SettingsItem(
                onClick = onDisconnect,
                headlineContent = { Text(stringResource(R.string.cloud_disconnect)) },
                supportingContent = { Text(stringResource(R.string.cloud_disconnect_sub)) },
                leadingContent = { Icon(AppIcons.Logout, contentDescription = null) },
            )
        }
    }
}

/* ------------------------------ language ------------------------------ */

@Composable
private fun LanguageScreen(
    config: LauncherConfig,
    store: ConfigStore,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(SettingsPageInset)) {
        SettingsTitle(stringResource(R.string.item_language))
        val current = config.language.takeIf { it in LANGUAGES }.orEmpty()
        val focus = initialFocus()
        LazyColumn(
            state = rememberLazyListState(initialFirstVisibleItemIndex = LANGUAGES.indexOf(current)),
            verticalArrangement = Arrangement.spacedBy(SettingsRowGap),
        ) {
            items(LANGUAGES, key = { it }) { code ->
                SettingsItem(
                    onClick = {
                        if (code != current) scope.launch { store.update { it.copy(language = code) } }
                    },
                    modifier = if (code == current) Modifier.focusRequester(focus) else Modifier,
                    headlineContent = { Text(languageName(code)) },
                    leadingContent = { LanguageFlag(code) },
                    trailingContent = { CheckMark(checked = code == current) },
                )
            }
        }
    }
}

/* ------------------------------ status bar ------------------------------ */

@Composable
private fun StatusBarScreen(
    config: LauncherConfig,
    hasTvInputs: Boolean,
    apps: List<AppEntry>,
    store: ConfigStore,
    onBack: () -> Unit,
    onPlaySearchedMood: (List<String>) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var pickVpn by remember { mutableStateOf(false) }
    var searchMood by remember { mutableStateOf(false) }
    val vpnLabel = apps.firstOrNull { it.pkg == config.vpnApp }?.label ?: stringResource(R.string.vpn_system)

    SettingsPage {
        SettingsTitle(stringResource(R.string.item_statusbar))
        val f = initialFocus()
        SettingsItem(
            onClick = { scope.launch { store.update { it.copy(showStatusBar = !it.showStatusBar) } } },
            modifier = Modifier.focusRequester(f),
            headlineContent = { Text(stringResource(R.string.show_statusbar)) },
            supportingContent = { Text(stringResource(R.string.show_statusbar_sub)) },
            trailingContent = { CheckMark(checked = config.showStatusBar) },
        )
        SettingsItem(
            onClick = { scope.launch { store.update { it.copy(statusBarGlass = !it.statusBarGlass) } } },
            headlineContent = { Text(stringResource(R.string.statusbar_glass)) },
            supportingContent = { Text(stringResource(R.string.statusbar_glass_sub)) },
            trailingContent = { CheckMark(checked = config.statusBarGlass) },
        )
        SettingsItem(
            onClick = { scope.launch { store.update { it.copy(h24 = !it.h24) } } },
            headlineContent = { Text(stringResource(R.string.clock_24h)) },
            trailingContent = { CheckMark(checked = config.h24) },
        )
        run {
            val idx = config.dateFormat.coerceIn(0, DATE_FORMATS.size - 1)
            SelectorRow(
                label = stringResource(R.string.date_label),
                // Live preview of today's date in the selected format
                value = if (idx == 0) stringResource(R.string.off)
                else java.text.SimpleDateFormat(DATE_FORMATS[idx], java.util.Locale.getDefault())
                    .format(java.util.Date()),
                steps = DATE_FORMATS.size,
                current = idx,
                onSelect = { v -> scope.launch { store.update { it.copy(dateFormat = v) } } },
            )
        }
        if (hasTvInputs) {
            SettingsItem(
                onClick = { scope.launch { store.update { it.copy(showTvInputs = !it.showTvInputs) } } },
                headlineContent = { Text(stringResource(R.string.show_tv_inputs)) },
                leadingContent = { Icon(AppIcons.TvInputs, contentDescription = null) },
                trailingContent = { CheckMark(checked = config.showTvInputs) },
            )
        }
        SettingsItem(
            onClick = { scope.launch { store.update { it.copy(showVpnButton = !it.showVpnButton) } } },
            headlineContent = { Text(stringResource(R.string.show_vpn_button)) },
            leadingContent = { Icon(AppIcons.Vpn, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.showVpnButton) },
        )
        // Grayed out (and not focusable) while the VPN button is hidden
        SettingsItem(
            enabled = config.showVpnButton,
            onClick = { pickVpn = true },
            headlineContent = { Text(stringResource(R.string.vpn_opens)) },
            supportingContent = { Text(vpnLabel) },
            leadingContent = { Icon(AppIcons.Vpn, contentDescription = null) },
        )
        SettingsItem(
            onClick = { scope.launch { store.update { it.copy(showMoodButton = !it.showMoodButton) } } },
            headlineContent = { Text(stringResource(R.string.show_mood_button)) },
            leadingContent = { Icon(AppIcons.Mood, null) },
            trailingContent = { CheckMark(checked = config.showMoodButton) },
        )
        val choices = listOf<Mood?>(null) + Mood.entries
        val mood = Mood.fromId(config.moodSelection)
        SelectorRow(
            label = stringResource(R.string.mood_selector),
            value = stringResource(mood?.label ?: R.string.mood_choose_on_launch),
            steps = choices.size,
            current = choices.indexOf(mood),
            onSelect = { index ->
                scope.launch { store.update { it.copy(moodSelection = choices[index]?.id.orEmpty()) } }
            },
        )
        SettingsItem(
            onClick = { scope.launch { store.update { it.copy(moodMuted = !it.moodMuted) } } },
            headlineContent = { Text(stringResource(R.string.mood_muted)) },
            leadingContent = { Icon(AppIcons.Audio, null) },
            trailingContent = { CheckMark(checked = config.moodMuted) },
        )
        SettingsItem(
            onClick = { searchMood = true },
            headlineContent = { Text(stringResource(R.string.mood_search)) },
            supportingContent = { Text(stringResource(R.string.mood_search_description)) },
            leadingContent = { Icon(AppIcons.Search, null) },
        )
    }

    if (searchMood) {
        MoodSearchDialog(
            initialQuery = config.moodSearchQuery,
            onSaveQuery = { query -> store.update { it.copy(moodSearchQuery = query) } },
            onResults = { videos ->
                searchMood = false
                onPlaySearchedMood(videos)
            },
            onDismiss = { searchMood = false },
        )
    }

    if (pickVpn) {
        Dialog(onDismissRequest = { pickVpn = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.width(380.dp).height(480.dp),
            ) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Text(
                        stringResource(R.string.vpn_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
                    )
                    VpnDestinationList(apps, config.vpnApp) { destination ->
                        scope.launch { store.update { it.copy(vpnApp = destination) } }
                        pickVpn = false
                    }
                }
            }
        }
    }
}

@Composable
internal fun VpnDestinationList(apps: List<AppEntry>, selected: String, onSelect: (String) -> Unit) {
    val focus = initialFocus()
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
        item {
            SettingsItem(
                onClick = { onSelect("") },
                headlineContent = { Text(stringResource(R.string.vpn_system)) },
                trailingContent = { CheckMark(checked = selected.isEmpty()) },
                modifier = Modifier.focusRequester(focus),
            )
        }
        items(apps.size, key = { apps[it].pkg }) { index ->
            val app = apps[index]
            SettingsItem(
                onClick = { onSelect(app.pkg) },
                headlineContent = { Text(app.label) },
                leadingContent = { AppThumb(app) },
                trailingContent = { CheckMark(checked = selected == app.pkg) },
            )
        }
    }
}

/* ------------------------------ weather ------------------------------ */

@Composable
private fun WeatherScreen(
    config: LauncherConfig,
    apps: List<AppEntry>,
    store: ConfigStore,
    weatherStatus: Int?,
    weatherLocationName: String?,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var editField by remember { mutableStateOf<String?>(null) } // "lat" | "lon" | "zip" | "country"
    var pickWeatherApp by remember { mutableStateOf(false) }
    var findCity by remember { mutableStateOf(false) }
    var savingCity by remember { mutableStateOf(false) }

    SettingsPage {
        SettingsTitle(stringResource(R.string.item_weather))
        Text(
            stringResource(R.string.weather_find_city_sub),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp, start = 8.dp),
        )
        val f = initialFocus()
        SettingsItem(
            onClick = { scope.launch { store.update { it.copy(weatherEnabled = !it.weatherEnabled) } } },
            modifier = Modifier.focusRequester(f),
            headlineContent = { Text(stringResource(R.string.weather_enable)) },
            trailingContent = { CheckMark(checked = config.weatherEnabled) },
        )
        if (!config.weatherEnabled) return@SettingsPage
        if (weatherStatus != null) {
            Text(
                stringResource(weatherStatus),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
        }
        if (canRetry && weatherStatus != null) {
            SettingsItem(
                onClick = onRetry,
                headlineContent = { Text(stringResource(R.string.weather_retry)) },
            )
        }

        SettingsItem(
            onClick = { findCity = true },
            headlineContent = { Text(stringResource(R.string.weather_find_city)) },
            supportingContent = {
                val detail = if (config.weatherLocationSource == WEATHER_SRC_LATLONG && config.weatherCityLabel.isNotBlank())
                    config.weatherCityLabel
                else stringResource(R.string.weather_find_city_sub)
                Text(detail)
            },
        )

        val sourceNames = listOf(
            stringResource(R.string.weather_src_geoip),
            stringResource(R.string.weather_src_latlong),
            stringResource(R.string.weather_src_zip),
        )
        val srcIdx = config.weatherLocationSource.coerceIn(0, sourceNames.size - 1)
        SelectorRow(
            label = stringResource(R.string.weather_source),
            value = sourceNames[srcIdx],
            steps = sourceNames.size,
            current = srcIdx,
            onSelect = { v -> scope.launch { store.update { it.copy(weatherLocationSource = v) } } },
        )
        if (srcIdx == WEATHER_SRC_GEOIP) {
            if (weatherLocationName != null) {
                Text(
                    stringResource(R.string.weather_ip_city, weatherLocationName),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                )
            }
            // Full-width note, not squeezed into the row's supporting-text column
            // next to the ◄ ► stepper — that wrapped this sentence into confetti.
            Text(
                stringResource(R.string.weather_geoip_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
            )
            if (!config.weatherGeoJsEnabled) {
                SettingsItem(
                    onClick = { scope.launch { store.update { it.copy(weatherGeoJsEnabled = true) } } },
                    headlineContent = { Text(stringResource(R.string.weather_ip_enable)) },
                )
            }
        }

        when (srcIdx) {
            WEATHER_SRC_LATLONG -> {
                SettingsItem(
                    onClick = { editField = "lat" },
                    headlineContent = { Text(stringResource(R.string.weather_lat)) },
                    supportingContent = { Text(config.weatherLat.toString()) },
                )
                SettingsItem(
                    onClick = { editField = "lon" },
                    headlineContent = { Text(stringResource(R.string.weather_lon)) },
                    supportingContent = { Text(config.weatherLon.toString()) },
                )
            }
            WEATHER_SRC_ZIP -> {
                SettingsItem(
                    onClick = { editField = "zip" },
                    headlineContent = { Text(stringResource(R.string.weather_zip)) },
                    supportingContent = { Text(config.weatherZip.ifEmpty { stringResource(R.string.weather_not_set) }) },
                )
                SettingsItem(
                    onClick = { editField = "country" },
                    headlineContent = { Text(stringResource(R.string.weather_country)) },
                    supportingContent = {
                        Text(config.weatherCountry.ifEmpty { "US" })
                    },
                )
            }
        }

        val unitNames = listOf(stringResource(R.string.weather_celsius), stringResource(R.string.weather_fahrenheit))
        val unitIdx = config.weatherUnit.coerceIn(0, 1)
        SelectorRow(
            label = stringResource(R.string.weather_unit),
            value = unitNames[unitIdx],
            steps = 2,
            current = unitIdx,
            onSelect = { v -> scope.launch { store.update { it.copy(weatherUnit = v) } } },
        )

        val displayNames = listOf(
            stringResource(R.string.weather_display_icon),
            stringResource(R.string.weather_display_temp),
            stringResource(R.string.weather_display_lowhigh),
        )
        val displayIdx = config.weatherDisplay.coerceIn(0, displayNames.size - 1)
        SelectorRow(
            label = stringResource(R.string.weather_display),
            value = displayNames[displayIdx],
            steps = displayNames.size,
            current = displayIdx,
            onSelect = { v -> scope.launch { store.update { it.copy(weatherDisplay = v) } } },
        )

        val forecastViews = listOf(
            stringResource(R.string.weather_forecast_both),
            stringResource(R.string.weather_forecast_hours_only),
            stringResource(R.string.weather_forecast_days_only),
        )
        val view = config.weatherForecastView.coerceIn(0, forecastViews.lastIndex)
        SelectorRow(
            label = stringResource(R.string.weather_forecast_view),
            value = forecastViews[view],
            steps = forecastViews.size,
            current = view,
            onSelect = { v -> scope.launch { store.update { it.copy(weatherForecastView = v) } } },
        )

        val iconStyles = listOf(
            stringResource(R.string.weather_icons_mono),
            stringResource(R.string.weather_icons_color),
            stringResource(R.string.weather_icons_animated),
        )
        val iconStyle = config.weatherForecastIconStyle.coerceIn(0, iconStyles.lastIndex)
        SelectorRow(
            label = stringResource(R.string.weather_forecast_icons),
            value = iconStyles[iconStyle],
            steps = iconStyles.size,
            current = iconStyle,
            onSelect = { v -> scope.launch { store.update { it.copy(weatherForecastIconStyle = v) } } },
        )

        val clickNames = listOf(
            stringResource(R.string.weather_click_settings),
            stringResource(R.string.weather_click_forecast),
            stringResource(R.string.weather_click_app),
        )
        val clickIdx = config.weatherClickAction.coerceIn(0, clickNames.size - 1)
        SelectorRow(
            label = stringResource(R.string.weather_click_action),
            value = clickNames[clickIdx],
            steps = clickNames.size,
            current = clickIdx,
            description = stringResource(R.string.weather_click_sub),
            onSelect = { v -> scope.launch { store.update { it.copy(weatherClickAction = v) } } },
        )
        if (clickIdx == WEATHER_CLICK_APP) {
            val appLabel = apps.firstOrNull { it.pkg == config.weatherApp }?.label
                ?: stringResource(R.string.weather_not_set)
            SettingsItem(
                onClick = { pickWeatherApp = true },
                headlineContent = { Text(stringResource(R.string.weather_app_opens)) },
                supportingContent = { Text(appLabel) },
            )
        }
    }

    if (findCity) {
        WeatherCityPicker(
            onDismiss = { findCity = false },
            onSelect = { city ->
                if (!savingCity) scope.launch {
                    savingCity = true
                    runCatching {
                        store.update {
                            it.withWeatherLocation(city.toLocation())
                        }
                    }.onSuccess { findCity = false }
                        .onFailure { error ->
                            if (error is kotlinx.coroutines.CancellationException) throw error
                            Actions.toast(context, context.getString(R.string.toast_config_save_failed))
                        }
                    savingCity = false
                }
            },
        )
    }

    if (pickWeatherApp) {
        Dialog(onDismissRequest = { pickWeatherApp = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.width(380.dp).height(480.dp),
            ) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Text(
                        stringResource(R.string.weather_app_opens),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
                    )
                    val fw = initialFocus()
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                        items(apps.size, key = { apps[it].pkg }) { i ->
                            val app = apps[i]
                            SettingsItem(
                                onClick = {
                                    scope.launch { store.update { it.copy(weatherApp = app.pkg) } }
                                    pickWeatherApp = false
                                },
                                headlineContent = { Text(app.label) },
                                leadingContent = { AppThumb(app) },
                                trailingContent = { CheckMark(checked = config.weatherApp == app.pkg) },
                                modifier = if (i == 0) Modifier.focusRequester(fw) else Modifier,
                            )
                        }
                    }
                }
            }
        }
    }

    editField?.let { field ->
        val (title, initial) = when (field) {
            "lat" -> stringResource(R.string.weather_lat) to config.weatherLat.toString()
            "lon" -> stringResource(R.string.weather_lon) to config.weatherLon.toString()
            "zip" -> stringResource(R.string.weather_zip) to config.weatherZip
            else -> stringResource(R.string.weather_country) to config.weatherCountry
        }
        TextEntryDialog(
            title = title,
            initial = initial,
            onSave = { value ->
                val clean = value.trim()
                val number = clean.toDoubleOrNull()
                val valid = when (field) {
                    "lat" -> number != null && number.isFinite() && number in -90.0..90.0
                    "lon" -> number != null && number.isFinite() && number in -180.0..180.0
                    "zip" -> clean.isNotEmpty() && clean.length <= 32 && clean.none { it.isISOControl() }
                    else -> clean.matches(Regex("[A-Za-z]{2}"))
                }
                if (valid) {
                    scope.launch {
                        store.update {
                            when (field) {
                                "lat" -> it.copy(weatherLat = number!!, weatherCityLabel = "")
                                "lon" -> it.copy(weatherLon = number!!, weatherCityLabel = "")
                                "zip" -> it.copy(weatherZip = clean)
                                else -> it.copy(weatherCountry = clean.uppercase(java.util.Locale.ROOT))
                            }
                        }
                    }
                    editField = null
                } else Actions.toast(context, context.getString(R.string.weather_invalid_input))
            },
            onDismiss = { editField = null },
        )
    }
}

/* ------------------------------ sections ------------------------------ */

@Composable
private fun CategoriesScreen(
    config: LauncherConfig,
    store: ConfigStore,
) {
    val scope = rememberCoroutineScope()
    var renameFor by remember { mutableStateOf<CategoryCfg?>(null) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var choosingIcon by remember { mutableStateOf(false) }

    fun changeSectionIcon(id: String, name: String?, enabled: Boolean) {
        scope.launch {
            store.update { cfg ->
                cfg.copy(categories = cfg.categories.map { section ->
                    if (section.id == id) section.copy(iconName = name, iconEnabled = enabled) else section
                })
            }
        }
    }

    SettingsPage {
        SettingsTitle(stringResource(R.string.item_sections))
        val f = initialFocus()
        val allSection = config.categories.firstOrNull { it.id == AppRepository.ALL_APPS_ID }
        val allName = stringResource(R.string.cat_all_apps)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SettingsControlGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                SettingsItem(
                    onClick = {
                        scope.launch {
                            store.update { cfg ->
                                val rest = cfg.categories.filter { it.id != AppRepository.ALL_APPS_ID }
                                cfg.copy(categories = if (allSection != null) rest else
                                    rest + CategoryCfg(AppRepository.ALL_APPS_ID, allName))
                            }
                        }
                    },
                    modifier = Modifier.focusRequester(f),
                    headlineContent = { Text(allName) },
                    supportingContent = { Text(stringResource(R.string.all_apps_sub)) },
                    leadingContent = {
                        if (allSection?.visibleIcon == null) Icon(AppIcons.Apps, contentDescription = null)
                        else SectionIcon(allSection.visibleIcon, Modifier.size(24.dp), tint = LocalContentColor.current)
                    },
                    trailingContent = { CheckMark(checked = allSection != null) },
                )
            }
            if (allSection != null) {
                SettingsIconButton(AppIcons.Pencil, stringResource(R.string.edit_section)) {
                    editingId = allSection.id
                }
            }
        }
        config.categories.forEachIndexed { i, cat ->
            if (cat.id == AppRepository.ALL_APPS_ID) return@forEachIndexed
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SettingsControlGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    SettingsItem(
                        onClick = { editingId = cat.id },
                        headlineContent = { Text(cat.name) },
                        leadingContent = {
                            if (cat.visibleIcon == null) Icon(AppIcons.Folder, contentDescription = null)
                            else SectionIcon(cat.visibleIcon, Modifier.size(24.dp), tint = LocalContentColor.current)
                        },
                    )
                }
                SettingsIconButton(AppIcons.Up, stringResource(R.string.cd_move_up)) {
                    if (i > 0) scope.launch {
                        store.update { cfg ->
                            val l = cfg.categories.toMutableList()
                            val tmp = l[i - 1]; l[i - 1] = l[i]; l[i] = tmp
                            cfg.copy(categories = l)
                        }
                    }
                }
                SettingsIconButton(AppIcons.Down, stringResource(R.string.cd_move_down)) {
                    if (i < config.categories.size - 1) scope.launch {
                        store.update { cfg ->
                            val l = cfg.categories.toMutableList()
                            val tmp = l[i + 1]; l[i + 1] = l[i]; l[i] = tmp
                            cfg.copy(categories = l)
                        }
                    }
                }
                if (config.categories.size > 1) {
                    SettingsIconButton(AppIcons.Delete, stringResource(R.string.cd_delete_section)) {
                        scope.launch {
                            store.update { cfg ->
                                cfg.copy(categories = cfg.categories.filter { it.id != cat.id })
                            }
                        }
                    }
                }
            }
        }
        val newSectionName = stringResource(R.string.new_section)
        SettingsItem(
            onClick = {
                scope.launch {
                    store.update {
                        it.copy(
                            categories = it.categories +
                                CategoryCfg("c${System.currentTimeMillis()}", newSectionName)
                        )
                    }
                }
            },
            headlineContent = { Text(stringResource(R.string.add_section)) },
            leadingContent = { Icon(AppIcons.Add, contentDescription = null) },
        )
    }

    config.categories.firstOrNull { it.id == editingId }?.let { section ->
        if (choosingIcon) {
            LibraryIconPickDialog(
                onPick = { icon ->
                    changeSectionIcon(section.id, icon.name, enabled = true)
                    choosingIcon = false
                },
                onDismiss = { choosingIcon = false },
            )
        } else if (renameFor == null) {
            SectionEditDialog(
                section = section,
                onRename = if (section.id == AppRepository.ALL_APPS_ID) null else ({ renameFor = section }),
                onToggleIcon = {
                    if (section.visibleIcon != null) changeSectionIcon(section.id, section.iconName, enabled = false)
                    else choosingIcon = true
                },
                onChooseIcon = { choosingIcon = true },
                onDismiss = { editingId = null },
            )
        }
    }

    renameFor?.let { cat ->
        TextEntryDialog(
            title = stringResource(R.string.rename_section),
            initial = cat.name,
            onSave = { newName ->
                scope.launch {
                    store.update { cfg ->
                        cfg.copy(categories = cfg.categories.map {
                            if (it.id == cat.id) it.copy(name = newName, useDefaultName = false) else it
                        })
                    }
                }
                renameFor = null
            },
            onDismiss = { renameFor = null },
        )
    }
}

@Composable
private fun SectionEditDialog(
    section: CategoryCfg,
    onRename: (() -> Unit)?,
    onToggleIcon: () -> Unit,
    onChooseIcon: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.width(410.dp).padding(SettingsPageInset), verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                Text(section.name, style = MaterialTheme.typography.titleMedium)
                val focus = initialFocus()
                if (onRename != null) {
                    SettingsItem(
                        onClick = onRename,
                        modifier = Modifier.focusRequester(focus),
                        headlineContent = { Text(stringResource(R.string.rename_section)) },
                        leadingContent = { Icon(AppIcons.Pencil, contentDescription = null) },
                    )
                }
                SettingsItem(
                    onClick = onToggleIcon,
                    modifier = if (onRename == null) Modifier.focusRequester(focus) else Modifier,
                    headlineContent = { Text(stringResource(R.string.section_icon)) },
                    trailingContent = { CheckMark(section.visibleIcon != null) },
                )
                if (section.visibleIcon != null) {
                    SettingsItem(
                        onClick = onChooseIcon,
                        headlineContent = { Text(stringResource(R.string.section_choose_icon)) },
                        leadingContent = { SectionIcon(section.visibleIcon, Modifier.size(24.dp), tint = LocalContentColor.current) },
                    )
                }
                SettingsButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
            }
        }
    }
}

@Composable
private fun RecommendedAppsSettings(config: LauncherConfig, store: ConfigStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editUrl by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val focus = initialFocus()

    SettingsPage {
        SettingsTitle(stringResource(R.string.recommended_settings))
        SettingsItem(
            onClick = { error = null; editUrl = true },
            modifier = Modifier.focusRequester(focus),
            leadingContent = { Icon(AppIcons.Link, contentDescription = null) },
            headlineContent = { Text(stringResource(R.string.recommended_catalog_prompt)) },
            supportingContent = {
                Text(stringResource(R.string.recommended_catalog_description))
                if (config.recommendedAppsUrl.isNotBlank()) {
                    Text(
                        config.recommendedAppsUrl,
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
        )
        if (config.recommendedAppsUrl.isNotBlank()) {
            SettingsItem(
                onClick = {
                    if (config.recommendedAppsEnabled) {
                        scope.launch { store.update { it.copy(recommendedAppsEnabled = false) } }
                    } else {
                        error = null
                        editUrl = true
                    }
                },
                headlineContent = { Text(stringResource(R.string.recommended_settings)) },
                trailingContent = { CheckMark(config.recommendedAppsEnabled) },
            )
        }
    }

    if (editUrl) {
        TextEntryDialog(
            title = stringResource(R.string.recommended_catalog_prompt),
            initial = config.recommendedAppsUrl,
            onSave = { url ->
                if (!checking) {
                    checking = true
                    error = null
                    scope.launch {
                        try {
                            val catalogUrl = requireNotNull(normalizeRecommendedCatalogUrl(url))
                            RecommendedApps(context, catalogUrl).refresh()
                            store.update { it.copy(recommendedAppsEnabled = true, recommendedAppsUrl = catalogUrl) }
                            editUrl = false
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            error = R.string.recommended_catalog_invalid
                        } finally {
                            checking = false
                        }
                    }
                }
            },
            onDismiss = { if (!checking) editUrl = false },
            busy = checking,
            status = if (checking) R.string.recommended_loading else error,
            urlInput = true,
            showUrlPlaceholder = false,
            positionAboveKeyboard = true,
        )
    }
}

/** The ONLY place with a text field, so D-pad browsing never lands in an editor. */
@Composable
internal fun TextEntryDialog(
    title: String,
    initial: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    submitLabel: Int = R.string.save,
    allowEmpty: Boolean = false,
    busy: Boolean = false,
    status: Int? = null,
    urlInput: Boolean = false,
    showUrlPlaceholder: Boolean = true,
    positionAboveKeyboard: Boolean = false,
    secretInput: Boolean = false,
    trimInput: Boolean = true,
) {
    var name by remember { mutableStateOf(initial) }
    val keyboard = LocalSoftwareKeyboardController.current
    val saveFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }
    val canSave = !busy && (allowEmpty || name.isNotBlank())
    fun submit() {
        val input = if (trimInput) name.trim() else name
        if (!busy && (allowEmpty || input.isNotEmpty())) onSave(input)
    }
    Dialog(onDismissRequest = onDismiss) {
        if (positionAboveKeyboard) PositionDialogAboveKeyboard()
        Surface(
            shape = RoundedCornerShape(16.dp),
            colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(Modifier.width(340.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                val f = initialFocus()
                var editorFocused by remember { mutableStateOf(false) }
                if (urlInput || secretInput) LaunchedEffect(Unit) {
                    f.requestFocus()
                    withFrameNanos {}
                    keyboard?.show()
                }
                Box(
                    Modifier.fillMaxWidth()
                        .settingsFieldFrame(editorFocused)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        readOnly = busy,
                        textStyle = TextStyle(
                            color = Color.White,
                            fontSize = 15.sp,
                            textDirection = if (urlInput || secretInput) TextDirection.Ltr else TextDirection.Unspecified,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            imeAction = ImeAction.Done,
                            keyboardType = when {
                                secretInput -> KeyboardType.Password
                                urlInput -> KeyboardType.Uri
                                else -> KeyboardType.Text
                            },
                        ),
                        visualTransformation = if (secretInput) {
                            androidx.compose.ui.text.input.PasswordVisualTransformation()
                        } else androidx.compose.ui.text.input.VisualTransformation.None,
                        keyboardActions = KeyboardActions(
                            onDone = { submit() }
                        ),
                        decorationBox = { editor ->
                            Box {
                                if (urlInput && showUrlPlaceholder && name.isEmpty()) {
                                    Text(
                                    "https://",
                                    color = Color(0xFFC3CBD8),
                                    style = TextStyle(fontSize = 15.sp, textDirection = TextDirection.Ltr),
                                )
                                }
                                editor()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().focusRequester(f)
                            .onFocusChanged { editorFocused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                if ((positionAboveKeyboard || urlInput || secretInput) &&
                                    event.key == Key.DirectionDown && event.type == KeyEventType.KeyDown
                                ) {
                                    (if (canSave) saveFocus else cancelFocus).requestFocus()
                                    true
                                } else false
                            },
                    )
                }
                if (status != null) Text(stringResource(status))
                Row(horizontalArrangement = Arrangement.spacedBy(SettingsControlGap)) {
                    SettingsButton(onClick = ::submit, enabled = !urlInput || canSave, modifier = Modifier.focusRequester(saveFocus)) {
                        Text(stringResource(submitLabel))
                    }
                    SettingsButton(onClick = onDismiss, modifier = Modifier.focusRequester(cancelFocus)) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        }
    }
}

/* ------------------------------ icon pack ------------------------------ */

@Composable
private fun IconPackScreen(
    config: LauncherConfig,
    apps: List<AppEntry>,
    packs: List<IconPackInfo>,
    store: ConfigStore,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val matchCounts by produceState(initialValue = emptyMap<String, Int>(), packs, apps) {
        value = withContext(Dispatchers.IO) {
            packs.associate { pack ->
                val map = runCatching { IconPack.appFilterMap(context, pack.pkg) }.getOrNull().orEmpty()
                pack.pkg to apps.count { it.pkg in map }
            }
        }
    }

    SettingsPage {
        SettingsTitle(stringResource(R.string.item_icon_pack))
        Text(
            stringResource(R.string.icon_pack_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp, start = 8.dp),
        )
        val f = initialFocus()
        SettingsItem(
            onClick = { scope.launch { store.update { it.copy(iconPackPkg = "") } } },
            modifier = Modifier.focusRequester(f),
            headlineContent = { Text(stringResource(R.string.icon_pack_none)) },
            trailingContent = { CheckMark(checked = config.iconPackPkg.isEmpty()) },
        )
        packs.forEach { pack ->
            SettingsItem(
                onClick = { scope.launch { store.update { it.copy(iconPackPkg = pack.pkg) } } },
                headlineContent = { Text(pack.label) },
                supportingContent = {
                    Text(stringResource(R.string.icon_pack_match_count, matchCounts[pack.pkg] ?: 0, apps.size))
                },
                leadingContent = {
                    if (pack.icon != null) {
                        Image(bitmap = pack.icon, contentDescription = null, modifier = Modifier.size(30.dp))
                    }
                },
                trailingContent = { CheckMark(checked = config.iconPackPkg == pack.pkg) },
            )
        }
        if (BuildConfig.GITHUB_UPDATES && !BuildConfig.DEBUG) {
            val repository = remember(context) { RecommendedApps(context, BUILTIN_ICON_PACK_CATALOG) }
            val catalogEntries = remember { BUILTIN_ICON_PACKS.keys.toList() }
            val actions = rememberRecommendedDownloadActions(repository, catalogEntries)
            SettingsSectionLabel(stringResource(R.string.icon_pack_available))
            BUILTIN_ICON_PACKS.forEach { (entry, icon) ->
                RecommendedAppRow(entry, repository, actions, localIcon = icon)
            }
        } else if (packs.isEmpty()) {
            Text(
                stringResource(R.string.icon_pack_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, start = 8.dp),
            )
        }
    }
}

/* ------------------------------ wallpaper ------------------------------ */

/**
 * ONE row per background mode, checkmark = active. Selecting any mode turns
 * the others off. Two groups: Static (color, photo) and Video (aerials, video).
 */
@Composable
private fun WallpaperScreen(
    config: LauncherConfig,
    onSelectBuiltinAerials: () -> Unit,
    onSelectBuiltinSource: (Int) -> Unit,
    onSelectAerialQuality: (Int) -> Unit,
    onRestartAerials: () -> Unit,
    onSetSpeed: (Int) -> Unit,
    onPreset: (Int) -> Unit,
    onPickPhoto: () -> Unit,
    onPickPhotoFolder: () -> Unit,
    onPickVideo: () -> Unit,
    onPickVideoFolder: () -> Unit,
) {
    SettingsPage {
        SettingsTitle(stringResource(R.string.item_wallpaper))
        val f = initialFocus()
        val staticActive = !config.useBuiltinAerials &&
            !config.useVideoWallpaper && !config.useCustomWallpaper

        /* ---------------- STATIC: color gradient + your own photo ---------------- */
        SettingsSectionLabel(stringResource(R.string.wp_section_static).uppercase())

        // Color gradient mode — checkmark like every other mode; the picker
        // below appears once it's active (mirrors the aerial collection row).
        val presetIdx = config.wallpaper.coerceIn(0, WALLPAPERS.size - 1)
        SettingsItem(
            modifier = Modifier.focusRequester(f),
            onClick = { onPreset(presetIdx) },
            headlineContent = { Text(stringResource(R.string.color_gradient)) },
            leadingContent = { Icon(AppIcons.Palette, contentDescription = null) },
            trailingContent = { CheckMark(checked = staticActive) },
        )
        if (staticActive) {
            val presetNames = listOf(
                stringResource(R.string.wp_midnight),
                stringResource(R.string.wp_aurora),
                stringResource(R.string.wp_sunset),
                stringResource(R.string.wp_deep),
                stringResource(R.string.wp_charcoal),
            )
            SelectorRow(
                label = stringResource(R.string.preset_label),
                value = presetNames[presetIdx],
                steps = WALLPAPERS.size,
                current = presetIdx,
                onSelect = { v -> onPreset(v) },
            )
        }

        // A photo of your own
        SettingsItem(
            onClick = onPickPhoto,
            headlineContent = { Text(stringResource(R.string.pick_photo)) },
            supportingContent = { Text(stringResource(R.string.pick_photo_sub)) },
            leadingContent = { Icon(AppIcons.Image, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.useCustomWallpaper && config.photoFolderUri.isEmpty()) },
        )
        SettingsItem(
            onClick = onPickPhotoFolder,
            headlineContent = { Text(stringResource(R.string.pick_video_folder)) },
            supportingContent = { Text(stringResource(R.string.pick_photo_folder_sub)) },
            leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.useCustomWallpaper && config.photoFolderUri.isNotEmpty()) },
        )

        /* ---------------- VIDEO: built-in aerials + your own video ---------------- */
        SettingsSectionLabel(stringResource(R.string.wp_section_video).uppercase())

        // Built-in aerial videos
        SettingsItem(
            onClick = onSelectBuiltinAerials,
            headlineContent = { Text(stringResource(R.string.builtin_aerials)) },
            supportingContent = { Text(stringResource(R.string.builtin_aerials_sub)) },
            leadingContent = { Icon(AppIcons.Play, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.useBuiltinAerials) },
        )
        if (config.useBuiltinAerials) {
            val reduced = config.aerialQuality == BuiltinAerials.QUALITY_720P
            val quality = if (reduced) BuiltinAerials.QUALITY_720P else BuiltinAerials.QUALITY_1080P
            val labels = listOf("1080p", "720p")
            SelectorRow(
                label = stringResource(R.string.aerial_quality),
                value = labels[quality],
                steps = labels.size,
                current = quality,
                onSelect = onSelectAerialQuality,
                description = if (reduced) stringResource(R.string.aerial_quality_amazon) else null,
            )
            if (!reduced) {
                val sourceNames = listOf(
                    stringResource(R.string.aerial_src_all),
                    stringResource(R.string.aerial_src_apple),
                    stringResource(R.string.aerial_src_amazon),
                    stringResource(R.string.aerial_src_community, 1),
                    stringResource(R.string.aerial_src_community, 2),
                )
                val idx = config.builtinSource.coerceIn(0, sourceNames.lastIndex)
                val context = LocalContext.current
                val collectionSizes by produceState<List<Int>>(emptyList(), context) {
                    value = withContext(Dispatchers.IO) { BuiltinAerials.collectionSizes(context) }
                }
                val sourceName = sourceNames[idx]
                val count = collectionSizes.getOrNull(idx)
                SelectorRow(
                    label = stringResource(R.string.aerial_src_label),
                    value = if (count == null) sourceName
                        else stringResource(R.string.aerial_src_count_format, sourceName, count),
                    steps = sourceNames.size,
                    current = idx,
                    onSelect = { v -> onSelectBuiltinSource(v) },
                )
            }
            SettingsItem(
                onClick = onRestartAerials,
                headlineContent = { Text(stringResource(R.string.aerial_restart_playback)) },
                leadingContent = { Icon(AppIcons.Refresh, contentDescription = null) },
            )
        }

        SettingsItem(
            onClick = onPickVideo,
            headlineContent = { Text(stringResource(R.string.pick_video)) },
            supportingContent = { Text(stringResource(R.string.pick_video_sub)) },
            leadingContent = { Icon(AppIcons.Image, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.useVideoWallpaper && config.videoFolderUri.isEmpty()) },
        )
        SettingsItem(
            onClick = onPickVideoFolder,
            headlineContent = { Text(stringResource(R.string.pick_video_folder)) },
            supportingContent = { Text(stringResource(R.string.pick_video_folder_sub)) },
            leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.useVideoWallpaper && config.videoFolderUri.isNotEmpty()) },
        )

        // Playback speed — applies to aerials and your own video.
        run {
            val labels = listOf("0.25×", "0.5×", "0.75×", "1×")
            val idx = config.videoSpeed.coerceIn(0, labels.size - 1)
            SelectorRow(
                label = stringResource(R.string.speed_label),
                value = labels[idx],
                steps = labels.size,
                current = idx,
                onSelect = { v -> onSetSpeed(v) },
            )
        }
    }
}

@Composable
private fun AppContentPreviewScreen(
    config: LauncherConfig,
    store: ConfigStore,
    onTogglePreview: () -> Unit,
    onToggleTrailers: () -> Unit,
    onToggleMuted: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var clearingCache by remember { mutableStateOf(false) }
    var choosingSubtitleLanguage by remember { mutableStateOf(false) }
    var showPhoneSetup by remember { mutableStateOf(false) }
    var editingCredential by remember { mutableStateOf(false) }
    var savingCredential by remember { mutableStateOf(false) }
    var credentialError by remember { mutableStateOf<Int?>(null) }
    SettingsPage {
        SettingsTitle(stringResource(R.string.app_content_preview))
        val first = initialFocus()
        SettingsItem(
            onClick = onTogglePreview,
            modifier = Modifier.focusRequester(first),
            headlineContent = { Text(stringResource(R.string.app_content_preview_toggle)) },
            supportingContent = { Text(stringResource(R.string.app_content_preview_desc)) },
            leadingContent = { Icon(AppIcons.Display, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.appContentPreviewEnabled) },
        )
        if (config.appContentPreviewEnabled) {
            val delayIndex = appPreviewFullScreenDelayIndex(config.appContentPreviewFullScreenDelaySeconds)
            val seconds = APP_PREVIEW_FULL_SCREEN_DELAYS[delayIndex]
            val locale = LocalConfiguration.current.locales[0]
            val timeFormat = remember(locale) {
                android.icu.text.MeasureFormat.getInstance(locale, android.icu.text.MeasureFormat.FormatWidth.NARROW)
            }
            SelectorRow(
                label = stringResource(R.string.app_preview_full_screen_auto_switch),
                value = if (seconds == 0) stringResource(R.string.app_preview_auto_switch_disabled)
                    else timeFormat.format(android.icu.util.Measure(seconds, android.icu.util.MeasureUnit.SECOND)),
                steps = APP_PREVIEW_FULL_SCREEN_DELAYS.size,
                current = delayIndex,
                onSelect = { index ->
                    scope.launch { store.update { it.copy(appContentPreviewFullScreenDelaySeconds = APP_PREVIEW_FULL_SCREEN_DELAYS[index]) } }
                },
            )
        }
        SettingsItem(
            enabled = config.appContentPreviewEnabled,
            onClick = onToggleTrailers,
            headlineContent = { Text(stringResource(R.string.app_content_preview_trailers)) },
            leadingContent = { Icon(AppIcons.Play, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.appContentPreviewTrailers) },
        )
        SettingsItem(
            enabled = config.appContentPreviewEnabled,
            onClick = onToggleMuted,
            headlineContent = { Text(stringResource(R.string.app_content_preview_mute)) },
            supportingContent = { Text(stringResource(R.string.app_content_preview_mute_desc)) },
            leadingContent = { Icon(AppIcons.Audio, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.appContentPreviewMuted) },
        )
        SettingsItem(
            enabled = config.appContentPreviewEnabled,
            onClick = {
                scope.launch { store.update { it.copy(appContentPreviewSubtitles = !it.appContentPreviewSubtitles) } }
            },
            headlineContent = { Text(stringResource(R.string.trailer_include_subtitles)) },
            supportingContent = { Text(stringResource(R.string.trailer_include_subtitles_desc)) },
            leadingContent = { Icon(AppIcons.Display, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.appContentPreviewSubtitles) },
        )
        SettingsItem(
            enabled = config.appContentPreviewEnabled,
            onClick = { choosingSubtitleLanguage = true },
            headlineContent = { Text(stringResource(R.string.trailer_subtitles_language)) },
            leadingContent = { Icon(AppIcons.Language, contentDescription = null) },
            trailingContent = { Text(languageName(config.appContentPreviewSubtitleLanguage)) },
        )
        SettingsItem(
            enabled = config.appContentPreviewEnabled,
            onClick = {
                scope.launch { store.update { it.copy(appContentPreviewFallback = !it.appContentPreviewFallback) } }
            },
            headlineContent = { Text(stringResource(R.string.trailer_fallback)) },
            supportingContent = { Text(stringResource(R.string.trailer_fallback_desc)) },
            leadingContent = { Icon(AppIcons.Link, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.appContentPreviewFallback) },
        )
        SettingsItem(
            onClick = { credentialError = null; editingCredential = true },
            headlineContent = { Text(stringResource(R.string.trailer_fallback_credential)) },
            supportingContent = { Text(stringResource(R.string.trailer_fallback_credential_desc)) },
            leadingContent = { Icon(AppIcons.Lock, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.appContentPreviewTmdbCredential.isNotEmpty()) },
        )
        SettingsItem(
            onClick = { showPhoneSetup = true },
            headlineContent = { Text(stringResource(R.string.tmdb_phone_setup)) },
            leadingContent = { Icon(AppIcons.Link, contentDescription = null) },
        )
        SettingsItem(
            onClick = {
                if (!clearingCache) {
                    clearingCache = true
                    scope.launch {
                        try {
                            val cleared = withContext(Dispatchers.IO) { TopShelfArtwork.clearCache(context) }
                            val message = if (cleared) R.string.app_preview_cache_cleared
                                else R.string.app_preview_cache_clear_failed
                            Actions.toast(context, context.getString(message))
                        } finally {
                            clearingCache = false
                        }
                    }
                }
            },
            headlineContent = { Text(stringResource(R.string.app_preview_clear_cache)) },
            leadingContent = { Icon(AppIcons.Delete, contentDescription = null) },
        )
    }
    if (choosingSubtitleLanguage) {
        LanguageDropdown(
            selected = config.appContentPreviewSubtitleLanguage,
            onChoose = { code ->
                choosingSubtitleLanguage = false
                scope.launch { store.update { it.copy(appContentPreviewSubtitleLanguage = code) } }
            },
            onDismiss = { choosingSubtitleLanguage = false },
            titleRes = R.string.trailer_subtitles_language,
        )
    }
    if (showPhoneSetup) {
        TmdbPhoneSetupDialog(
            onOpenCredential = {
                showPhoneSetup = false
                credentialError = null
                editingCredential = true
            },
            onDismiss = { showPhoneSetup = false },
        )
    }
    if (editingCredential) {
        TextEntryDialog(
            title = stringResource(R.string.trailer_fallback_credential),
            initial = config.appContentPreviewTmdbCredential,
            onSave = { credential ->
                savingCredential = true
                credentialError = null
                scope.launch {
                    try {
                        if (credential.isNotEmpty() && !TrailerFallback.validate(credential)) {
                            credentialError = R.string.trailer_fallback_credential_failed
                        } else {
                            store.update {
                                it.copy(
                                    appContentPreviewTmdbCredential = credential,
                                )
                            }
                            editingCredential = false
                        }
                    } catch (_: java.io.IOException) {
                        credentialError = R.string.toast_config_save_failed
                    } finally {
                        savingCredential = false
                    }
                }
            },
            onDismiss = { if (!savingCredential) editingCredential = false },
            allowEmpty = true,
            busy = savingCredential,
            status = credentialError,
            positionAboveKeyboard = true,
            secretInput = true,
        )
    }
}


@Composable
private fun TmdbPhoneSetupDialog(onOpenCredential: () -> Unit, onDismiss: () -> Unit) {
    val url = "https://www.themoviedb.org/settings/api"
    val qr = remember { encodeQrBitmap(url, px = 256) }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
            Column(
                Modifier.width(420.dp).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(stringResource(R.string.tmdb_phone_setup), style = MaterialTheme.typography.titleMedium)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(qr, contentDescription = url, modifier = Modifier.size(136.dp))
                    Text(
                        stringResource(R.string.tmdb_phone_setup_steps),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                val first = initialFocus()
                Row(horizontalArrangement = Arrangement.spacedBy(SettingsControlGap)) {
                    SettingsButton(onClick = onOpenCredential, modifier = Modifier.focusRequester(first)) {
                        Text(stringResource(R.string.trailer_fallback_credential))
                    }
                    SettingsButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                }
            }
        }
    }
}
