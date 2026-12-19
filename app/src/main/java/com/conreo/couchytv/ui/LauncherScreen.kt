package com.conreo.couchytv.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.withResumed
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.MainActivity
import com.conreo.couchytv.R
import com.conreo.couchytv.data.OnlineWallpapers
import com.conreo.couchytv.data.UpdateWizardRequest
import com.conreo.couchytv.data.MoodVideoSearch
import com.conreo.couchytv.data.RemoteAction
import com.conreo.couchytv.data.RemoteButtonSession
import com.conreo.couchytv.data.RemoteCompanion
import com.conreo.couchytv.data.RemoteSystemAction
import com.conreo.couchytv.data.APP_PREVIEW_FULL_SCREEN_DELAYS
import com.conreo.couchytv.data.DIMMING_OFF
import com.conreo.couchytv.data.appPreviewFullScreenDelayIndex
import com.conreo.couchytv.data.reconcileInstalledApps
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.AppPlacement
import com.conreo.couchytv.data.applyDockReorder
import com.conreo.couchytv.data.applyReorder
import com.conreo.couchytv.data.applyWidgetReorder
import com.conreo.couchytv.data.appsInDockOrder
import com.conreo.couchytv.data.AppRepository
import com.conreo.couchytv.data.AerialVideoCache
import com.conreo.couchytv.data.AerialLoadErrorPolicy
import com.conreo.couchytv.data.BetaDiagnostics
import com.conreo.couchytv.data.hasLocalVideoWallpaper
import com.conreo.couchytv.data.hasWallpaperVideoAccess
import com.conreo.couchytv.data.hasWallpaperMediaAccess
import com.conreo.couchytv.data.needsIndexedPhotoAccess
import com.conreo.couchytv.data.needsIndexedVideoAccess
import com.conreo.couchytv.data.isSmbWallpaper
import com.conreo.couchytv.data.localWallpaperPhotos
import com.conreo.couchytv.data.withWallpaperPhotoFile
import com.conreo.couchytv.data.WALLPAPER_PHOTO_INTERVAL_MS
import com.conreo.couchytv.data.SmbVideoDataSource
import com.conreo.couchytv.data.localWallpaperVideos
import com.conreo.couchytv.data.BuiltinAerials
import com.conreo.couchytv.data.StoredConfig
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.IconPack
import com.conreo.couchytv.data.ICON_SCALE_EXTRA_SMALL
import com.conreo.couchytv.data.GLASS_STYLE_LIQUID
import com.conreo.couchytv.data.LAYOUT_DOCK
import com.conreo.couchytv.data.LAYOUT_FIXED_DOCK
import com.conreo.couchytv.data.isDockLayout
import com.conreo.couchytv.data.LAYOUT_GRID
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.WidgetKind
import com.conreo.couchytv.data.homeAssistantUrl
import com.conreo.couchytv.data.homeDeviceIds
import com.conreo.couchytv.data.WidgetSpec
import com.conreo.couchytv.data.HomeWidgetConfig
import com.conreo.couchytv.data.vpnPackage
import com.conreo.couchytv.data.NetStatus
import com.conreo.couchytv.data.ParentalControls
import com.conreo.couchytv.data.ParentalState
import com.conreo.couchytv.data.WEATHER_CLICK_APP
import com.conreo.couchytv.data.WEATHER_SRC_GEOIP
import com.conreo.couchytv.data.WEATHER_SRC_LATLONG
import com.conreo.couchytv.data.WEATHER_SRC_ZIP
import com.conreo.couchytv.data.WEATHER_CLICK_FORECAST
import com.conreo.couchytv.data.WeatherFailure
import com.conreo.couchytv.data.WeatherResult
import com.conreo.couchytv.data.WeatherRepository
import com.conreo.couchytv.data.networkStatusFlow
import com.conreo.couchytv.data.glassTintAlpha
import com.conreo.couchytv.data.resolveGlassStyle
import com.conreo.couchytv.data.tvInputsFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Fixed card widths retained for existing settings and backups. */
val ICON_SIZES = listOf(120.dp, 150.dp, 190.dp, 230.dp, 270.dp)

internal fun dimmingBrush(mode: Int, tintPercent: Int): Brush? {
    val alpha = glassTintAlpha(tintPercent)
    if (alpha == 0f) return null
    val tint = Color.Black.copy(alpha = alpha)
    return when (mode.coerceIn(0, DIMMING_OFF)) {
        0 -> Brush.verticalGradient(
            0f to tint,
            0.16f to Color.Transparent,
            0.82f to Color.Transparent,
            1f to tint,
        )
        1 -> Brush.verticalGradient(0f to tint, 0.20f to Color.Transparent)
        2 -> Brush.verticalGradient(0.80f to Color.Transparent, 1f to tint)
        3 -> Brush.verticalGradient(listOf(tint, tint))
        else -> null
    }
}

/** Spacing steps between cards — 5 levels. */
val GAP_SIZES = listOf(4.dp, 10.dp, 16.dp, 24.dp, 32.dp)
/** Video wallpaper playback speeds (index stored in config.videoSpeed). */
val VIDEO_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f)
/** Icon corner roundness steps (index stored in config.cornerRadius). */
val CORNER_RADII = listOf(0.dp, 4.dp, 10.dp, 18.dp, 28.dp)
/** Manual whole-UI scale steps (config.uiScale 1..5). <1 = more compact. */
val UI_SCALES = listOf(0.75f, 0.9f, 1.0f, 1.15f, 1.3f)

/** The effective UI scale: 0 = Auto (compact high-DPI TVs down to ~1200dp of
 *  width so every device reads the same, never enlarging roomy ones); 1..5 pick
 *  a fixed value from [UI_SCALES]. */
fun uiScaleFactor(index: Int, screenWidthDp: Int): Float =
    if (index <= 0) (screenWidthDp / 1200f).coerceIn(0.6f, 1.0f)
    else UI_SCALES[(index - 1).coerceIn(0, UI_SCALES.size - 1)]

/** Global text boost (sp only, not dp): 1 = off. Raise to enlarge every label
 *  without touching icons or layout. */
const val FONT_BOOST = 1f

/** Renders [content] at [scale]× the device density — one knob shrinks/grows
 *  every dp and sp uniformly (icons, text, settings, wizard). Also rescales the
 *  Configuration so width-derived layout (dock/grid columns) stays correct. */
@Composable
fun ScaledUi(scale: Float, content: @Composable () -> Unit) {
    val base = androidx.compose.ui.platform.LocalDensity.current
    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
    val scaledCfg = remember(cfg, scale) {
        android.content.res.Configuration(cfg).apply {
            screenWidthDp = (cfg.screenWidthDp / scale).toInt()
            screenHeightDp = (cfg.screenHeightDp / scale).toInt()
            smallestScreenWidthDp = (cfg.smallestScreenWidthDp / scale).toInt()
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalDensity provides
            androidx.compose.ui.unit.Density(base.density * scale, base.fontScale * FONT_BOOST),
        androidx.compose.ui.platform.LocalConfiguration provides scaledCfg,
    ) { content() }
}
// compositionLocalOf (not static): roundness changes at runtime and must
// recompose every reader, including those inside subcompositions like the
// dock's BoxWithConstraints (its 2nd-row peek) — static wouldn't reach them.
val LocalCornerRadius = androidx.compose.runtime.compositionLocalOf { 10.dp }

/**
 * How many full-size cards fit in [available] width, and the spacing to use.
 * Icons NEVER shrink: if the requested gap doesn't fit, the gap is squeezed
 * instead so every icon keeps its exact size.
 */
fun fitRow(available: Dp, cardWidth: Dp, gap: Dp): Pair<Int, Dp> {
    val cols = (((available + gap) / (cardWidth + gap)).toInt()).coerceAtLeast(1)
    val leftover = available - cardWidth * cols
    val used = if (cols > 1 && leftover > 0.dp) {
        val spread = leftover / (cols - 1)
        if (spread < gap) spread else gap
    } else 0.dp
    return cols to used
}

internal val GroupedAppsSideInset = 44.dp
internal val DockAppsSideInset = 40.dp
internal val DockPanelPadding = 18.dp
internal const val DockBottomPeekFraction = 0.22f

private fun dockRowWidth(width: Dp): Dp = width - (DockAppsSideInset + DockPanelPadding) * 2

internal fun fitDockRow(width: Dp, cardWidth: Dp, gap: Dp): Pair<Int, Dp> =
    fitRow(dockRowWidth(width), cardWidth, gap)

internal fun iconCardWidth(iconScale: Int, layout: Int, screenWidth: Dp, gap: Dp): Dp {
    if (iconScale != ICON_SCALE_EXTRA_SMALL) return ICON_SIZES[iconScale.coerceIn(ICON_SIZES.indices)]

    val available = if (layout.isDockLayout()) dockRowWidth(screenWidth)
        else screenWidth - GroupedAppsSideInset * 2
    val columns = fitRow(available, ICON_SIZES.first(), gap).first + 1
    // Leave a fraction of a dp for repeated tile and gap rounding at fractional UI scales.
    return (((available - gap * (columns - 1)) / columns) - 0.5.dp).coerceAtLeast(1.dp)
}

/** Unwrap a (possibly wrapped) Context to its host Activity, or null. */
private fun android.content.Context.findActivity(): android.app.Activity? {
    var c: android.content.Context? = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) return c
        c = c.baseContext
    }
    return null
}

@OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
)
@Composable
fun LauncherApp(rescanTick: Int, homeIntentTick: Int, artworkGeneration: Int, screensaverActive: Boolean, launcherEntryTick: Int = 0) {
    val context = LocalContext.current
    val store = remember(context) { ConfigStore(context) }
    val scope = rememberCoroutineScope()

    // Wait for the persisted config before drawing anything, so the setup
    // wizard never flashes for users who already completed it.
    val parental = remember(context) { ParentalControls(context) }
    val parentalOrNull by produceState<ParentalState?>(null) {
        parental.state.collect { value = it }
    }
    val storedConfig by produceState<StoredConfig?>(initialValue = null, store) {
        if (store.prepareFirstLaunch()) launch { store.finishInitialWeatherUnit() }
        store.storedConfig.collect { value = it }
    }
    // Kick off the app scan on the FIRST composition — concurrent with the
    // DataStore config read, not serialized after it (scan takes no config).
    // Warm relaunches start from the in-memory cache (instant); a fresh scan
    // still runs to pick up changes. Not rendered until past the gates below.
    val windowArtworkGeneration = remember { artworkGeneration }
    var artworkLoaded by remember { mutableStateOf(false) }
    val appsOrNull by produceState(initialValue = AppRepository.memoryCache, rescanTick) {
        // A dream exit leaves the retiring window's cache alone. Only the
        // replacement window reloads artwork for its new render layers.
        val reloadArtwork = windowArtworkGeneration != 0 && !artworkLoaded
        val start = android.os.SystemClock.elapsedRealtime()
        BetaDiagnostics.event("Artwork scan started generation=$windowArtworkGeneration fresh=$reloadArtwork")
        val entries = withContext(Dispatchers.Default) {
            AppRepository.scan(context.applicationContext, reloadArtwork = reloadArtwork)
        }
        value = entries
        artworkLoaded = true
        if (BetaDiagnostics.enabled) {
            BetaDiagnostics.event("Artwork scan completed generation=$windowArtworkGeneration apps=${entries.size} " +
                "banners=${entries.count { it.banner != null }} icons=${entries.count { it.icon != null }} " +
                "elapsedMs=${android.os.SystemClock.elapsedRealtime() - start}")
        }
    }
    val parentalState = parentalOrNull ?: run {
        LoadingScreen()
        return
    }
    val (config, restoreRevision, useInitialIpLocation, pendingRestorePermissionReview) = storedConfig ?: run {
        LoadingScreen()
        return
    }

    val startupPrefs = remember(context) { context.getSharedPreferences("startup", android.content.Context.MODE_PRIVATE) }
    var startupIntroSeen by remember(startupPrefs) {
        mutableStateOf(startupPrefs.getBoolean("intro_seen", false))
    }
    if (!config.setupDone && !startupIntroSeen) {
        StartupIntro {
            startupPrefs.edit().putBoolean("intro_seen", true).apply()
            startupIntroSeen = true
        }
        return
    }

    val uiScale = uiScaleFactor(
        config.uiScale,
        androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp,
    )

    // Mirror the chosen language to SharedPreferences (which attachBaseContext
    // reads synchronously) and recreate the activity when it changes, so the new
    // locale takes effect without a restart.
    val activity = remember(context) { context.findActivity() }
    LaunchedEffect(config.language) {
        if (com.conreo.couchytv.MainActivity.currentLocalePref(context) != config.language) {
            com.conreo.couchytv.MainActivity.persistLocale(context, config.language)
            activity?.recreate()
        }
    }
    val view = LocalView.current
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val updateWizard = remember(context) { UpdateWizardRequest.isReady(context) }
    var rerunWizard by rememberSaveable { mutableStateOf(updateWizard) }
    val homeActivity = activity as? MainActivity
    val rebuildWindow = homeActivity != null && config.setupDone && !rerunWizard &&
        !screensaverActive && artworkGeneration != windowArtworkGeneration
    LaunchedEffect(rebuildWindow, artworkGeneration, lifecycleOwner) {
        if (rebuildWindow) {
            lifecycleOwner.lifecycle.withResumed {
                homeActivity?.recreateAfterScreensaver(artworkGeneration)
            }
        }
    }
    var readyForVideo by remember(artworkGeneration, screensaverActive) {
        mutableStateOf(artworkGeneration == 0 && !screensaverActive)
    }
    LaunchedEffect(artworkGeneration, screensaverActive, artworkLoaded, windowFocused, lifecycleOwner, rebuildWindow) {
        if (readyForVideo || rebuildWindow || screensaverActive || !windowFocused || !artworkLoaded) {
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            if (readyForVideo) return@repeatOnLifecycle
            val frameCommitted = awaitHomeFrame(view)
            // Android can report a newer dream while the render callback is queued.
            if (!view.hasWindowFocus() || homeActivity?.isCurrentWake(artworkGeneration) == false) {
                return@repeatOnLifecycle
            }
            readyForVideo = true
            BetaDiagnostics.event("Screensaver recovery enabled wallpaper media generation=$artworkGeneration frameCommitted=$frameCommitted")
        }
    }
    val transparentWindow = readyForVideo && (config.useBuiltinAerials ||
        config.hasLocalVideoWallpaper || config.appContentPreviewEnabled)
    // SurfaceView needs a transparent window. Keep Home opaque while rebuilding its artwork.
    LaunchedEffect(activity, transparentWindow) {
        activity?.window?.setBackgroundDrawable(
            if (transparentWindow) null
            else android.graphics.drawable.ColorDrawable(android.graphics.Color.BLACK)
        )
    }

    var savingSetup by remember { mutableStateOf(false) }
    var pressHomeAtTick by remember { mutableStateOf<Int?>(null) }
    val showSetupHomePrompt = pressHomeAtTick == homeIntentTick
    LaunchedEffect(homeIntentTick) {
        if (pressHomeAtTick != homeIntentTick) pressHomeAtTick = null
    }
    if (!config.setupDone || rerunWizard) {
        ScaledUi(uiScale) {
            LiteTvTheme(accent = ACCENTS.first().color) {
                SetupWizard(
                    config = config,
                    apps = appsOrNull.orEmpty(),
                    store = store,
                    saving = savingSetup,
                    rerun = rerunWizard,
                    languageApplied = (activity as? com.conreo.couchytv.MainActivity)?.attachedLanguage == config.language,
                    useInitialIpLocation = useInitialIpLocation,
                    pendingRestoreReview = pendingRestorePermissionReview,
                    isAppLocked = parentalState::isLocked,
                    onDone = { pressHome ->
                        if (!savingSetup) {
                            savingSetup = true
                            scope.launch {
                                try {
                                    store.update { it.copy(setupDone = true) }
                                    // Persist completion before the system delivers the Home intent.
                                    if (updateWizard) UpdateWizardRequest.complete(context)
                                    rerunWizard = false
                                    BetaDiagnostics.event("Setup completed homeConfirmation=$pressHome")
                                    if (pressHome) pressHomeAtTick = homeIntentTick
                                } catch (_: IOException) {
                                    Actions.toast(context, context.getString(R.string.toast_config_save_failed))
                                } finally {
                                    savingSetup = false
                                }
                            }
                        }
                    },
                )
            }
        }
        return
    }

    // Hold the sober loading screen until the launcher can render COMPLETE —
    // every app scanned and every icon decoded.
    val apps = appsOrNull ?: run {
        LoadingScreen()
        return
    }
    // Register the network callback off the main thread on the first frame.
    val net by remember { networkStatusFlow(context).flowOn(Dispatchers.IO) }
        .collectAsStateWithLifecycle(initialValue = NetStatus())

    // Bump on every ON_RESUME so the clock/date refresh immediately after
    // sleep — they normally only tick on minute boundaries via produceState.
    var resumeTick by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Format with the app's current locale (reflects the language override, and
    // recomposes on change) — not Locale.getDefault(), which the framework can
    // reset, leaving the date stuck in the previous language.
    val locale = androidx.core.os.ConfigurationCompat
        .getLocales(androidx.compose.ui.platform.LocalConfiguration.current)
        .get(0) ?: Locale.getDefault()
    val time by produceState(initialValue = "", config.h24, locale, resumeTick) {
        val fmt = SimpleDateFormat(if (config.h24) "HH:mm" else "h:mm a", locale)
        while (true) {
            value = fmt.format(Date())
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }
    val date by produceState(initialValue = "", config.dateFormat, locale, resumeTick) {
        val pattern = com.conreo.couchytv.data.DATE_FORMATS
            .getOrElse(config.dateFormat) { "" }
        if (pattern.isEmpty()) { value = ""; return@produceState }
        val fmt = SimpleDateFormat(pattern, locale)
        while (true) {
            value = fmt.format(Date())
            delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
        }
    }

    // Clear old data immediately when units/location change, and only poll while Home is visible.
    val weatherRequest = remember(config.weatherEnabled, config.weatherLocationSource, config.weatherGeoJsEnabled,
        config.weatherLat, config.weatherLon, config.weatherZip, config.weatherCountry, config.weatherUnit) {
        com.conreo.couchytv.data.WeatherRequest.from(config)
    }
    var weatherRetryTick by remember { mutableIntStateOf(0) }
    var weatherResult by remember(weatherRequest, resumeTick, weatherRetryTick) {
        mutableStateOf<WeatherResult?>(null)
    }
    LaunchedEffect(weatherRequest, resumeTick, weatherRetryTick, lifecycleOwner) {
        val request = weatherRequest ?: return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            while (true) {
                weatherResult = withContext(Dispatchers.IO) { WeatherRepository.fetch(context.applicationContext, request) }
                delay(30 * 60_000L)
            }
        }
    }
    val weather = weatherResult?.data
    val needsGeoJs = config.weatherEnabled && config.weatherLocationSource == WEATHER_SRC_GEOIP &&
        !config.weatherGeoJsEnabled
    val weatherStatus = when {
        !config.weatherEnabled || needsGeoJs -> null
        weatherRequest == null -> R.string.weather_location_missing
        weatherResult == null -> R.string.weather_loading
        weatherResult?.usingSavedIpLocation == true && weather != null -> R.string.weather_using_saved_ip_city
        else -> when (weatherResult?.failure) {
            WeatherFailure.IpRateLimited -> R.string.weather_ip_rate_limited
            WeatherFailure.LocationUnavailable -> R.string.weather_location_failed
            WeatherFailure.ForecastUnavailable -> R.string.weather_forecast_failed
            null -> null
        }
    }

    // Per-app rename/icon/banner overrides + icon-pack icons layered on top of
    // the raw scan — recomputed off the main thread whenever config or the
    // scan itself changes.
    var overrideVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(overrideVersion) { BetaDiagnostics.event("Custom artwork revision=$overrideVersion") }
    val displayApps by produceState(initialValue = apps, apps, config.labelOverrides, config.iconPackPkg, overrideVersion) {
        value = AppRepository.overlay(context.applicationContext, apps, config)
    }

    // New installs are auto-added to the FIRST section.
    LaunchedEffect(apps) {
        if (apps.isEmpty()) return@LaunchedEffect
        val current = apps.map { it.pkg }.toSet()
        store.update { it.reconcileInstalledApps(current) }
    }

    var menuFor by remember { mutableStateOf<AppEntry?>(null) }
    var customizeFor by remember { mutableStateOf<AppEntry?>(null) }
    var renameFor by remember { mutableStateOf<AppEntry?>(null) }
    var widgetMenuSlot by remember { mutableStateOf<Int?>(null) }
    var reorderFrom by remember { mutableStateOf<ReorderStart?>(null) }
    LaunchedEffect(reorderFrom != null) { BetaDiagnostics.event("App reorder mode active=${reorderFrom != null}") }
    var menuSectionId by remember { mutableStateOf<String?>(null) }
    var savingReorder by remember { mutableStateOf(false) }
    fun openAppMenu(app: AppEntry, section: String? = null) {
        menuSectionId = section
        menuFor = app
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSettings) {
        BetaDiagnostics.event("Settings visible=$showSettings generation=$artworkGeneration")
    }
    var settingsStartScreen by remember { mutableStateOf(SettingsScreen.Main) }
    var settingsPhotoWidgetSlot by remember { mutableStateOf<Int?>(null) }
    var settingsWidgetSlot by remember { mutableStateOf<Int?>(null) }
    var smartHomeRevision by remember { mutableIntStateOf(0) }
    val smartHome = rememberHomeAssistant(config.homeAssistant.server, smartHomeRevision)
    var showSmartHome by remember { mutableStateOf(false) }
    var showTvInputs by remember { mutableStateOf(false) }
    var pickingMood by remember { mutableStateOf(false) }
    var activeMood by remember { mutableStateOf<List<String>?>(null) }
    var remoteMoodSearch by remember { mutableStateOf<RemoteButtonSession.Launch?>(null) }
    val moodLifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
    LaunchedEffect(remoteMoodSearch, moodLifecycleState) {
        val request = remoteMoodSearch ?: return@LaunchedEffect
        if (lifecycleOwner.lifecycle.currentState != androidx.lifecycle.Lifecycle.State.RESUMED) {
            remoteMoodSearch = null
            return@LaunchedEffect
        }
        Actions.toast(context, context.getString(R.string.mood_search_loading))
        try {
            val videos = MoodVideoSearch.search(request.assignment.moodQuery)
            if (remoteMoodSearch !== request) return@LaunchedEffect
            if (videos.isEmpty()) Actions.toast(context, context.getString(R.string.mood_search_empty))
            else activeMood = videos
        } catch (_: IOException) {
            if (remoteMoodSearch === request) Actions.toast(context, context.getString(R.string.mood_search_unavailable))
        } finally {
            if (remoteMoodSearch === request) remoteMoodSearch = null
        }
    }
    val moodFocus = remember { FocusRequester() }
    LaunchedEffect(homeIntentTick, config.showMoodButton, config.showStatusBar) {
        remoteMoodSearch = null
        pickingMood = false
        activeMood = null
    }
    val moodOverlayVisible = pickingMood || activeMood != null
    val dismissMood: () -> Unit = {
        pickingMood = false
        activeMood = null
        scope.launch {
            withFrameNanos { }
            runCatching { moodFocus.requestFocus() }
        }
    }
    val tvInputState by remember(context, resumeTick) { tvInputsFlow(context).flowOn(Dispatchers.IO) }
        .collectAsStateWithLifecycle(initialValue = null)
    val tvInputs = tvInputState.orEmpty()
    val tvInputsFocus = remember { FocusRequester() }
    LaunchedEffect(showTvInputs, tvInputState) {
        if (showTvInputs && tvInputState?.isEmpty() == true) {
            showTvInputs = false
            Actions.toast(context, context.getString(R.string.remote_android_unavailable, context.getString(R.string.tv_inputs)))
        }
    }
    var smartHomeWidget by remember { mutableStateOf<WidgetSpec?>(null) }
    var homeWidgetRefresh by remember { mutableIntStateOf(0) }
    var openedSmartHomeFromTray by remember { mutableStateOf(false) }
    val smartHomeFocus = remember { FocusRequester() }
    LaunchedEffect(smartHome) {
        if (smartHome == null) showSmartHome = false
    }
    var pendingRemoteAccessibilitySetup by remember { mutableStateOf(false) }
    fun openSettings(
        screen: SettingsScreen = SettingsScreen.Main,
        photoWidgetSlot: Int? = null,
        widgetSlot: Int? = null,
    ) {
        remoteMoodSearch = null
        pendingRemoteAccessibilitySetup = false
        settingsStartScreen = screen
        settingsPhotoWidgetSlot = photoWidgetSlot
        settingsWidgetSlot = widgetSlot
        showSettings = true
    }
    fun openSmartHome(fromTray: Boolean, widget: WidgetSpec? = null) {
        when {
            smartHome == null -> openSettings(SettingsScreen.SmartHome)
            widget?.camera?.matches(smartHome) == false -> openSettings(SettingsScreen.Widgets)
            widget?.kind == WidgetKind.SmartHome && widget.homeDeviceIds(smartHome.server, config.homeAssistant.favorites).isEmpty() ->
                openSettings(SettingsScreen.Widgets)
            else -> {
                openedSmartHomeFromTray = fromTray
                smartHomeWidget = widget
                showSmartHome = true
            }
        }
    }
    // Only true when Settings was opened by a still-held long-press (the
    // weather chip): the eventual key-up of that hold must not fall through
    // to whatever is focused first once the sheet appears (see SettingsSheet).
    var settingsSuppressRelease by remember { mutableStateOf(false) }
    var showForecast by remember { mutableStateOf(false) }
    var wallpaperVersion by remember { mutableIntStateOf(0) }
    var aerialRestart by remember { mutableIntStateOf(0) }

    var pinPrompt by remember { mutableStateOf<PinPrompt?>(null) }
    var closingApp by remember { mutableStateOf(false) }
    var closeFailure by remember { mutableStateOf<Pair<String, Int>?>(null) }

    fun protectedAction(pkg: String, action: () -> Unit) {
        if (parentalState.isLocked(pkg)) {
            BetaDiagnostics.event("App action requires parental authorization")
            pinPrompt = PinPrompt(R.string.parental_open_app, verify = parental::verify, onAccepted = action)
        } else action()
    }

    fun launchApp(pkg: String) = protectedAction(pkg) { Actions.launchApp(context, pkg) }
    fun appInfo(pkg: String) = protectedAction(pkg) { Actions.openAppInfo(context, pkg) }

    fun closeApp(pkg: String) {
        if (closingApp) return
        closingApp = true
        scope.launch {
            val result = try {
                Actions.closeAndClearCache(context, pkg).also { BetaDiagnostics.event("Close and clear cache result=$it") }
            } finally {
                closingApp = false
            }
            val message = when (result) {
                Actions.CloseResult.Complete -> R.string.close_cache_complete
                Actions.CloseResult.Stopped -> R.string.close_cache_partial
                Actions.CloseResult.AdbUnavailable -> R.string.adb_enable_required
                Actions.CloseResult.Unavailable -> R.string.close_cache_unavailable
            }
            if (result == Actions.CloseResult.Complete) Actions.toast(context, context.getString(message))
            else closeFailure = pkg to message
        }
    }

    fun openWeatherSettings(suppressRelease: Boolean = false) {
        settingsSuppressRelease = suppressRelease
        openSettings(SettingsScreen.Weather)
    }

    fun openWidget(slot: Int, widget: WidgetSpec) {
        when (widget.kind) {
            WidgetKind.WeatherNow, WidgetKind.WeatherHourly, WidgetKind.WeatherDaily ->
                if (weather != null) showForecast = true else openWeatherSettings()
            WidgetKind.Network -> Actions.openNetworkSettings(context)
            WidgetKind.Vpn -> {
                val destination = widget.vpnPackage(config.vpnApp)
                if (destination.isNotEmpty() && displayApps.any { it.pkg == destination }) launchApp(destination)
                else Actions.openVpnSettings(context)
            }
            WidgetKind.SmartHome, WidgetKind.HomeCamera, WidgetKind.HomeScene -> openSmartHome(false, widget)
            WidgetKind.TopShelf -> if (displayApps.any { it.pkg == widget.target }) launchApp(widget.target)
                else openSettings(SettingsScreen.Widgets)
            WidgetKind.Photos -> openSettings(SettingsScreen.Widgets, photoWidgetSlot = slot)
        }
    }

    fun onWeatherClick() {
        when (config.weatherClickAction) {
            WEATHER_CLICK_FORECAST ->
                if (weather != null) showForecast = true else openWeatherSettings()
            WEATHER_CLICK_APP ->
                if (config.weatherApp.isNotEmpty()) launchApp(config.weatherApp) else openWeatherSettings()
            else -> openWeatherSettings()
        }
    }

    fun openMood() {
        remoteMoodSearch = null
        activeMood = Mood.fromId(config.moodSelection)?.videos
        pickingMood = activeMood == null
    }

    val remoteLaunch by RemoteButtonSession.launch.collectAsStateWithLifecycle(
        minActiveState = androidx.lifecycle.Lifecycle.State.RESUMED,
    )
    LaunchedEffect(remoteLaunch) {
        val pending = remoteLaunch ?: return@LaunchedEffect
        if (!RemoteButtonSession.launch.compareAndSet(pending, null)) return@LaunchedEffect
        val assignment = pending.assignment
        if (android.os.SystemClock.elapsedRealtime() - pending.at > 10_000 ||
            !config.remoteButtons.enabled ||
            config.remoteButtons.mappings.firstOrNull { it.button == pending.button }?.assignment(pending.type) != assignment ||
            pendingRestorePermissionReview != null
        ) return@LaunchedEffect
        showSettings = false
        showForecast = false
        showSmartHome = false
        showTvInputs = false
        remoteMoodSearch = null
        pickingMood = false
        activeMood = null
        when (assignment.action) {
            RemoteAction.App -> {
                if (apps.any { it.pkg == assignment.app }) launchApp(assignment.app)
                else Actions.toast(context, context.getString(R.string.remote_app_missing))
            }
            RemoteAction.Mood -> {
                val preset = Mood.fromId(assignment.moodId)
                when {
                    preset != null -> activeMood = preset.videos
                    assignment.moodQuery.isNotEmpty() -> remoteMoodSearch = pending
                    else -> openMood()
                }
            }
            RemoteAction.Weather -> if (weather != null) onWeatherClick() else openWeatherSettings()
            RemoteAction.SmartHome -> openSmartHome(false)
            RemoteAction.Settings -> openSettings()
            RemoteAction.AndroidSettings -> Actions.openSystemSettings(context)
            RemoteAction.AndroidActions -> { showTvInputs = assignment.systemAction == RemoteSystemAction.TvInputs }
        }
    }


    // Icon picker for the per-app "Customize" menu — same OpenDocument pattern
    // SettingsSheet uses for the wallpaper photo picker. Only one slot (banner)
    // is written to — see the comment by IconSourceMenu's usage below.
    var bannerTargetPkg by remember { mutableStateOf<String?>(null) }
    // "Change icon" also offers another installed app's icon, or a pack icon,
    // as poor substitutes for a file browser aren't reliably present on TV OSes.
    var iconSourceFor by remember { mutableStateOf<AppEntry?>(null) }
    var appIconPickFor by remember { mutableStateOf<AppEntry?>(null) }
    var packIconPickFor by remember { mutableStateOf<AppEntry?>(null) }
    var libraryIconPickFor by remember { mutableStateOf<AppEntry?>(null) }
    val homeIdle = !showSetupHomePrompt && !showSettings && !showForecast && reorderFrom == null &&
        menuFor == null && widgetMenuSlot == null && customizeFor == null && renameFor == null &&
        pinPrompt == null && closeFailure == null && iconSourceFor == null && appIconPickFor == null &&
        packIconPickFor == null && libraryIconPickFor == null
    var pendingRemoteAccessCheck by remember(launcherEntryTick) { mutableStateOf(true) }
    val remoteMappingEnabled = config.remoteButtons.enabled
    val remoteAccessGranted = if (pendingRemoteAccessCheck && remoteMappingEnabled) {
        rememberRemoteAccessibilityEnabled(context)
    } else false
    var showRemoteAccessReview by remember(launcherEntryTick) { mutableStateOf(false) }
    fun finishRemoteAccessReview() {
        pendingRemoteAccessCheck = false
        showRemoteAccessReview = false
    }
    LaunchedEffect(pendingRemoteAccessCheck, homeIdle, windowFocused, moodLifecycleState, remoteAccessGranted,
        remoteMappingEnabled, pendingRestorePermissionReview, screensaverActive, moodOverlayVisible, showSmartHome, showTvInputs) {
        if (!pendingRemoteAccessCheck) return@LaunchedEffect
        if (pendingRestorePermissionReview != null || !remoteMappingEnabled) {
            finishRemoteAccessReview()
        } else if (homeIdle && windowFocused && moodLifecycleState == androidx.lifecycle.Lifecycle.State.RESUMED &&
            !screensaverActive && !moodOverlayVisible && !showSmartHome && !showTvInputs
        ) {
            if (remoteAccessGranted) finishRemoteAccessReview()
            else showRemoteAccessReview = true
        }
    }
    val updatePrompt = rememberAppUpdatePrompt(
        channel = config.updateChannel,
        homeIdle = homeIdle && !pendingRemoteAccessCheck,
    )
    val iconPacks by produceState(initialValue = emptyList<com.conreo.couchytv.data.IconPackInfo>(), apps, resumeTick) {
        value = withContext(Dispatchers.IO) { IconPack.installedIconPacks(context.applicationContext) }
        BetaDiagnostics.event("Icon pack scan count=${value.size}")
    }
    val bannerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val pkg = bannerTargetPkg; bannerTargetPkg = null
        if (uri != null && pkg != null) {
            scope.launch {
                if (AppRepository.saveOverrideBanner(context.applicationContext, pkg, uri)) overrideVersion++
                else Actions.toast(context, context.getString(R.string.icon_save_failed))
            }
        }
    }

    // Drop empty sections: an empty row is dead space AND a focus trap that
    // stops D-pad navigation from reaching the section below it.
    val sectionRows = remember(displayApps, config) { AppRepository.categorize(displayApps, config) }
    val categorized = remember(sectionRows) { sectionRows.filter { it.second.isNotEmpty() } }
    // The dock's flat app list (all sections concatenated, de-duped). Hoisted &
    // remembered so its identity stays stable across recompositions — otherwise a
    // fresh list on every clock tick blocks DockArea from strong-skipping.
    val dockApps = remember(categorized, config.dockOrder) {
        appsInDockOrder(categorized, config.dockOrder)
    }
    val homeAppOrder = remember(categorized, dockApps, config.layout) {
        if (config.layout.isDockLayout()) dockApps.map { AppFocusPosition(it.pkg) }
        else categorized.flatMap { (section, entries) -> entries.map { AppFocusPosition(it.pkg, section.id) } }
    }
    val settingsAppOrder = remember(displayApps) { displayApps.map { AppFocusPosition(it.pkg) } }
    var pendingUninstall by rememberSaveable(stateSaver = pendingUninstallSaver) {
        mutableStateOf<PendingUninstall?>(null)
    }
    val uninstallLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val pending = pendingUninstall ?: return@rememberLauncherForActivityResult
        if (Actions.isInstalled(context, pending.removed.packageName)) pendingUninstall = null
        else (activity as? com.conreo.couchytv.MainActivity)?.refreshInstalledApps()
    }
    fun uninstallApp(pkg: String, fromSettings: Boolean = false) = protectedAction(pkg) {
        val order = if (fromSettings) settingsAppOrder else homeAppOrder
        val sectionId = if (fromSettings || config.layout.isDockLayout()) "" else menuSectionId.orEmpty()
        val position = order.firstOrNull {
            it.packageName == pkg && it.sectionId == sectionId
        } ?: order.firstOrNull { it.packageName == pkg } ?: AppFocusPosition(pkg)
        pendingUninstall = PendingUninstall(position, order, fromSettings)
        try {
            uninstallLauncher.launch(Actions.uninstallIntent(pkg))
        } catch (_: android.content.ActivityNotFoundException) {
            pendingUninstall = null
            Actions.toast(context, context.getString(R.string.toast_cannot_open))
        } catch (_: SecurityException) {
            pendingUninstall = null
            Actions.toast(context, context.getString(R.string.toast_cannot_open))
        }
    }
    val removed = pendingUninstall?.takeIf { pending ->
        apps.none { it.pkg == pending.removed.packageName } &&
            displayApps.none { it.pkg == pending.removed.packageName }
    }
    val nextUninstallPosition = removed?.nextPosition(
        if (removed.fromSettings) settingsAppOrder else homeAppOrder,
    )
    val uninstallFocus = remember(removed, nextUninstallPosition) {
        nextUninstallPosition?.let { position ->
            UninstallFocus(position) { if (pendingUninstall == removed) pendingUninstall = null }
        }
    }
    LaunchedEffect(removed, uninstallFocus) {
        if (removed != null && uninstallFocus == null) pendingUninstall = null
    }
    val homeUninstallFocus = uninstallFocus.takeIf { removed?.fromSettings == false && windowFocused && !showSettings }

    val accent = ACCENTS[config.accent.coerceIn(ACCENTS.indices)].color

    // ----- display dimensions: size + spacing drive everything, columns
    // are always derived from available width (never a fixed count) -----
    val gap: Dp = GAP_SIZES[config.spacing.coerceIn(0, GAP_SIZES.size - 1)]

    val fixedDockAppsButton = config.layout == LAYOUT_FIXED_DOCK && config.fixedDockShowsApps
    var dockExpanded by remember(config.layout, fixedDockAppsButton) { mutableStateOf(false) }
    var fixedDockPage by remember(config.layout, fixedDockAppsButton) { mutableIntStateOf(0) }

    // Decode one slide off the main thread. Keep the last visible slide while the next one loads.
    val indexedPhotoAccess = remember(config.needsIndexedPhotoAccess, resumeTick) {
        config.needsIndexedPhotoAccess && context.hasWallpaperMediaAccess(photo = true)
    }
    val wallpaperPair by key(config.useCustomWallpaper, config.photoFiles, config.photoFolderUri,
        config.smbSetup, indexedPhotoAccess, wallpaperVersion, restoreRevision, lifecycleOwner,
    ) {
        produceState<Pair<ImageBitmap?, ImageBitmap?>>(null to null) {
            if (!config.useCustomWallpaper) return@produceState
            lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                if (config.photoFiles.isEmpty() && config.photoFolderUri.isEmpty()) {
                    // Existing installs may still have a single imported photo.
                    value = withContext(Dispatchers.IO) {
                        runCatching { decodeWallpaperPhoto(File(context.filesDir, "wallpaper.jpg")) }
                            .getOrDefault(null to null)
                    }
                    return@repeatOnLifecycle
                }
                var last: String? = null
                while (true) {
                    val photos = try {
                        withContext(Dispatchers.IO) { config.localWallpaperPhotos(context).distinct().shuffled() }
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        BetaDiagnostics.failure("Wallpaper photo playlist", error)
                        emptyList()
                    }
                    val ordered = if (photos.size > 1 && photos.first() == last) photos.drop(1) + photos.first()
                        else photos
                    var displayed = false
                    for (photo in ordered) {
                        val next = try {
                            withContext(Dispatchers.IO) {
                                val maxEdge = if (OnlineWallpapers.isSource(photo)) {
                                    context.resources.displayMetrics.widthPixels.coerceIn(1920, 3840)
                                } else 1280
                                context.withWallpaperPhotoFile(photo, config.smbSetup) { file ->
                                    decodeWallpaperPhoto(file, maxEdge)
                                }
                            }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            BetaDiagnostics.failure("Wallpaper photo", error)
                            continue
                        }
                        if (next.first == null) continue
                        value = next
                        BetaDiagnostics.event("Photo wallpaper displayed")
                        last = photo
                        displayed = true
                        if (photos.size == 1 && config.photoFolderUri.isEmpty()) return@repeatOnLifecycle
                        delay(WALLPAPER_PHOTO_INTERVAL_MS)
                    }
                    if (!displayed) delay(WALLPAPER_PHOTO_INTERVAL_MS)
                }
            }
        }
    }
    val (wallpaperSharp, wallpaperBlurred) = wallpaperPair
    val presetBrush = remember(config.wallpaper) {
        WALLPAPERS[config.wallpaper.coerceIn(0, WALLPAPERS.size - 1)].brush()
    }

    val indexedVideoAccess = remember(config.needsIndexedVideoAccess, resumeTick) {
        config.needsIndexedVideoAccess && context.hasWallpaperVideoAccess()
    }
    // Keep one shuffled queue for either source. The player preloads the next clip.
    val videoPlaylist by key(
        config.useBuiltinAerials, config.builtinSource, config.aerialQuality, config.useVideoWallpaper,
        config.videoUri, config.videoUris, config.videoFolderUri, config.indexedVideoFiles, indexedVideoAccess,
        config.smbSetup, wallpaperVersion, restoreRevision, aerialRestart,
    ) {
        produceState<List<String>>(initialValue = emptyList()) {
            value = withContext(Dispatchers.IO) {
                when {
                    config.useBuiltinAerials -> {
                        AerialVideoCache.warm(context.applicationContext)
                        BuiltinAerials.load(context, config.builtinSource, config.aerialQuality).shuffled()
                    }
                    config.hasLocalVideoWallpaper -> try {
                        config.localWallpaperVideos(context).shuffled()
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        BetaDiagnostics.failure("Local wallpaper playlist", error)
                        emptyList()
                    }
                    else -> emptyList()
                }
            }
            BetaDiagnostics.event("Video wallpaper queue size=${value.size} aerial=${config.useBuiltinAerials}")
        }
    }
    val videoAvailable = !config.useBuiltinAerials || net.connected
    var videoPosition by remember(videoPlaylist) { mutableIntStateOf(0) }
    val wallpaperVideo = videoPlaylist.takeIf { it.isNotEmpty() }?.let { it[videoPosition.mod(it.size)] }
    val nextWallpaperVideo = videoPlaylist.takeIf { it.size > 1 }?.let { it[(videoPosition + 1).mod(it.size)] }
    var videoError by remember(videoPlaylist, videoAvailable, wallpaperVersion, restoreRevision, aerialRestart) {
        mutableStateOf(false)
    }
    var failureStreak by remember(videoPlaylist, videoAvailable, wallpaperVersion, restoreRevision, aerialRestart) {
        mutableIntStateOf(0)
    }
    var coolingDown by remember(videoPlaylist, videoAvailable, wallpaperVersion, restoreRevision, aerialRestart) {
        mutableStateOf(false)
    }
    fun advanceWallpaperVideo() {
        videoPosition = (videoPosition + 1).mod(videoPlaylist.size.coerceAtLeast(1))
    }
    fun recordVideoFailure() {
        if (videoError || coolingDown) return
        failureStreak++
        BetaDiagnostics.event("Video wallpaper recovery triggered failures=$failureStreak aerial=${config.useBuiltinAerials}")
        val retryLimit = if (config.useBuiltinAerials) 6 else videoPlaylist.size
        if (failureStreak >= retryLimit || videoPlaylist.size < 2) {
            coolingDown = true
        } else {
            videoError = true
        }
    }
    LaunchedEffect(coolingDown, videoPlaylist, videoAvailable, restoreRevision) {
        if (!coolingDown || !videoAvailable) return@LaunchedEffect
        delay(30_000L)
        advanceWallpaperVideo()
        failureStreak = 0
        coolingDown = false
    }
    LaunchedEffect(videoError, videoPlaylist, videoAvailable, restoreRevision) {
        if (!videoError || !videoAvailable || videoPlaylist.isEmpty()) return@LaunchedEffect
        delay(200L)
        advanceWallpaperVideo()
        videoError = false
    }

    var previewFocus by remember { mutableStateOf<AppPreviewFocus?>(null) }
    val reportPreviewFocus = remember {
        { target: AppPreviewFocus, focused: Boolean ->
            if (focused) previewFocus = target
            else if (previewFocus === target) previewFocus = null
        }
    }
    val autoSwitchSeconds = APP_PREVIEW_FULL_SCREEN_DELAYS[
        appPreviewFullScreenDelayIndex(config.appContentPreviewFullScreenDelaySeconds)
    ]
    val previewActivity = remember { MutableStateFlow(0) }
    val previewAllowed = readyForVideo && config.appContentPreviewEnabled && !showSettings && !showSmartHome &&
        !showTvInputs && !moodOverlayVisible && reorderFrom == null && windowFocused
    var immersiveApp by remember { mutableStateOf<AppPreviewFocus?>(null) }
    var focusAfterPreview by remember { mutableStateOf<AppPreviewFocus?>(null) }
    var immersiveTray by remember { mutableStateOf(false) }
    var dockHasFocus by remember { mutableStateOf(false) }
    val trayFocus = remember { FocusRequester() }
    val dockGroup = remember { FocusRequester() }
    val layoutDirection = LocalLayoutDirection.current
    val immersivePreview = immersiveApp != null && previewAllowed
    val previewPackage = if (previewAllowed) {
        (immersiveApp ?: focusAfterPreview ?: previewFocus)?.packageName?.takeUnless(parentalState::isLocked)
    } else null
    LaunchedEffect(immersivePreview) {
        if (!immersivePreview) {
            immersiveApp = null
            immersiveTray = false
        }
    }
    LaunchedEffect(immersivePreview, immersiveTray) {
        if (immersivePreview && immersiveTray) {
            withFrameNanos { }
            trayFocus.requestFocus()
        }
    }
    val playsWallpaperVideo = readyForVideo && !moodOverlayVisible && wallpaperVideo != null && videoAvailable && !coolingDown
    val tmdbCredential = config.appContentPreviewTmdbCredential.takeIf(String::isNotEmpty)
    val deck = rememberAppContentPreview(
        previewPackage, config.appContentPreviewTrailers, tmdbCredential, config.appContentPreviewFallback,
    )
    val autoSwitchTarget = previewFocus?.takeIf {
        !immersivePreview && focusAfterPreview == null && it.packageName == previewPackage &&
            !showForecast && menuFor == null && widgetMenuSlot == null && customizeFor == null &&
            renameFor == null && pinPrompt == null
    }
    LaunchedEffect(autoSwitchTarget, autoSwitchSeconds, deck, homeIntentTick) {
        if (autoSwitchSeconds == 0 || autoSwitchTarget == null || deck == null) return@LaunchedEffect
        previewActivity.collectLatest {
            delay(autoSwitchSeconds * 1_000L)
            // A focused app qualifies only once it has artwork to show.
            snapshotFlow { deck.slide != null }.first { it }
            immersiveApp = autoSwitchTarget
        }
    }
    fun exitFullScreenPreview() {
        deck?.stopManualTrailer()
        focusAfterPreview = immersiveApp
        immersiveTray = false
        immersiveApp = null
    }
    LaunchedEffect(focusAfterPreview) {
        val target = focusAfterPreview ?: return@LaunchedEffect
        try {
            repeat(6) {
                withFrameNanos {}
                if (previewFocus === target) return@LaunchedEffect
                runCatching { target.requester.requestFocus() }
            }
        } finally {
            focusAfterPreview = null
        }
    }
    val currentPreview = deck?.slide
    val preview = if (immersivePreview && immersiveTray) {
        currentPreview?.let { AppPreviewSlide(it.artwork) }
    } else currentPreview
    val previewArtwork = preview?.artwork
    var trailerReady by remember(preview?.finished) { mutableStateOf(false) }
    val trailerVisible = trailerReady
    val showPreviewDots = immersivePreview && !immersiveTray && !trailerVisible
    val subtitleLanguage = if (config.appContentPreviewSubtitles) {
        val selected = config.appContentPreviewSubtitleLanguage.ifEmpty {
            android.content.res.Resources.getSystem().configuration.locales[0].toLanguageTag()
        }
        java.util.Locale.forLanguageTag(selected).toLanguageTag()
    } else null
    val dockSlide by animateFloatAsState(
        targetValue = if (immersivePreview) 1f else 0f,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "previewDockSlide",
    )
    val videoBackdropVisible = previewArtwork == null && playsWallpaperVideo
    val wallpaperScrim = remember(config.scrimMode, config.glassTintPercent) {
        dimmingBrush(config.scrimMode, config.glassTintPercent)
    }
    val overlayAlpha = animateFloatAsState(
        targetValue = if (dockExpanded || reorderFrom != null) 1f else 0f,
        animationSpec = tween(1000),
        label = "dockOverlay",
    )
    val backdropPhoto = previewArtwork ?: wallpaperSharp.takeUnless { videoBackdropVisible }
    val liquidGlass = resolveGlassStyle(config.glassStyle) == GLASS_STYLE_LIQUID
    val glassBackdrop = remember(
        backdropPhoto, presetBrush, wallpaperScrim, videoBackdropVisible, trailerVisible,
        liquidGlass, config.glassTintPercent, previewArtwork != null,
    ) {
        LauncherBackdrop(
            backdropPhoto, presetBrush, wallpaperScrim, videoBackdropVisible || trailerVisible,
            liquidGlass, config.glassTintPercent, overlayAlpha, fitPhoto = previewArtwork != null,
        )
    }
    val widgetLiquidGlass = config.widgets.background.usesLiquidGlass(liquidGlass)
    val hasWidgetLens = widgetLiquidGlass && config.widgets.hasWidgets
    val hasStatusLens = liquidGlass && config.statusBarGlass
    val hasDockLens = liquidGlass && config.layout.isDockLayout()
    val videoGlassActive = videoBackdropVisible && reorderFrom == null && windowFocused &&
        (hasStatusLens || (hasDockLens && !dockExpanded) || (hasWidgetLens && !immersivePreview))

    if (BetaDiagnostics.enabled) {
        val wallpaperKind = when {
            trailerVisible -> "trailer"
            previewArtwork != null -> "preview"
            videoBackdropVisible -> if (config.useBuiltinAerials) "aerial" else "local-video"
            wallpaperSharp != null -> "photo"
            else -> "gradient"
        }
        LaunchedEffect(artworkGeneration, wallpaperKind, dockExpanded, liquidGlass, videoGlassActive) {
            BetaDiagnostics.event("Home render generation=$artworkGeneration wallpaper=$wallpaperKind " +
                "dockExpanded=$dockExpanded liquidGlass=$liquidGlass videoGlass=$videoGlassActive")
        }
    }

    val corner: Dp = CORNER_RADII[config.cornerRadius.coerceIn(0, CORNER_RADII.size - 1)]
    Box(Modifier.fillMaxSize()) {
    ScaledUi(uiScale) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalHomeArtworkGeneration provides artworkGeneration,
        LocalCornerRadius provides corner,
        LocalLauncherBackdrop provides glassBackdrop,
        LocalAppContentPreviewFocus provides reportPreviewFocus,
    ) {
    LiteTvTheme(accent = accent) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .pointerInput(autoSwitchSeconds) {
                    if (autoSwitchSeconds == 0) return@pointerInput
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            previewActivity.value++
                        }
                    }
                }
                .onPreviewKeyEvent { event ->
                    if (autoSwitchSeconds > 0) previewActivity.value++
                    if (reorderFrom == null && event.type == KeyEventType.KeyDown && event.key == Key.Menu) {
                        settingsSuppressRelease = false
                        openSettings()
                        return@onPreviewKeyEvent true
                    }
                    if (immersivePreview) {
                        if (immersiveTray && event.key != Key.DirectionDown) return@onPreviewKeyEvent false
                        if (event.type == KeyEventType.KeyDown) {
                            when (event.key) {
                                Key.DirectionUp -> if (event.nativeKeyEvent.repeatCount == 0) {
                                    deck?.stopManualTrailer()
                                    immersiveTray = true
                                }
                                Key.DirectionDown -> if (event.nativeKeyEvent.repeatCount == 0) exitFullScreenPreview()
                                Key.DirectionLeft, Key.DirectionRight -> {
                                    val forward = (event.key == Key.DirectionRight) == (layoutDirection == LayoutDirection.Ltr)
                                    deck?.move(if (forward) 1 else -1)
                                }
                                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> if (event.nativeKeyEvent.repeatCount == 0) {
                                    deck?.playCurrentTrailer()
                                }
                                else -> return@onPreviewKeyEvent false
                            }
                        }
                        return@onPreviewKeyEvent event.key in listOf(
                            Key.DirectionUp, Key.DirectionDown, Key.DirectionLeft, Key.DirectionRight,
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter,
                        )
                    }
                    if (event.type == KeyEventType.KeyDown && event.key == Key.DirectionUp &&
                        event.nativeKeyEvent.repeatCount == 0 && config.layout.isDockLayout() &&
                        fixedDockPage == 0 && dockHasFocus && !dockExpanded && preview != null
                    ) {
                        immersiveApp = previewFocus
                        return@onPreviewKeyEvent true
                    }
                    false
                }
        ) {
            val widgetHeight = maxHeight * .42f
            val smartHomeGrid = config.widgets.smartHomeWidgetGrid(maxWidth)
            val cardWidth = iconCardWidth(config.iconScale, config.layout, maxWidth, gap)
            // Wallpaper + readability scrim.
            val videoSpeed = VIDEO_SPEEDS[config.videoSpeed.coerceIn(0, VIDEO_SPEEDS.size - 1)]
            if (preview != null) {
                key(previewPackage) {
                    AppContentPreviewWallpaper(
                        slide = preview,
                        muteAutoplay = config.appContentPreviewMuted,
                        coverBrush = presetBrush,
                        subtitleLanguage = subtitleLanguage,
                    ) {
                        trailerReady = true
                    }
                }
            } else if (wallpaperVideo != null && playsWallpaperVideo) {
                VideoWallpaper(
                    uri = wallpaperVideo,
                    nextUri = nextWallpaperVideo,
                    speed = videoSpeed,
                    loop = nextWallpaperVideo == null && !config.useBuiltinAerials,
                    coverBrush = presetBrush,
                    glassActive = videoGlassActive,
                    useGpuGlass = config.useBuiltinAerials && (hasStatusLens || hasDockLens || hasWidgetLens),
                    remoteCache = config.useBuiltinAerials,
                    canStartPlayback = { homeActivity?.isCurrentWake(windowArtworkGeneration) != false },
                    onAdvanced = ::advanceWallpaperVideo,
                    onEnded = {
                        if (videoPlaylist.size > 1) advanceWallpaperVideo()
                        else if (config.useBuiltinAerials) wallpaperVersion++
                    },
                    onReady = { firstFrameMs ->
                        failureStreak = 0
                        BetaDiagnostics.event("Video wallpaper first frame elapsedMs=$firstFrameMs aerial=${config.useBuiltinAerials}")
                        if (config.useBuiltinAerials) {
                            android.util.Log.d("Couchy", "Aerial ready in ${firstFrameMs}ms; cache=${AerialVideoCache.bytesUsed()}")
                        }
                    },
                    onError = ::recordVideoFailure,
                )
            } else if (wallpaperSharp != null) {
                Image(
                    bitmap = wallpaperSharp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(presetBrush))
            }
            // Dock-expanded overlay: cheap pseudo-blur (tiny bitmap upscaled)
            // + dim, crossfaded. Works identically on every Android version.
            val dim = overlayAlpha.value
            if (dim > 0.01f && !trailerVisible) {
                if (wallpaperBlurred != null && previewArtwork == null) {
                    Image(
                        bitmap = wallpaperBlurred,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = dim },
                    )
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = dim }
                        .background(Color.Black.copy(alpha = 0.45f))
                )
            }
            if (!trailerVisible) wallpaperScrim?.let { Box(Modifier.fillMaxSize().background(it)) }

            // Launch entrance: after the boot logo, wait a beat, then the glass
            // panels slide in (status bar from the top, dock from the bottom) and
            // the icons fade in after.
            var introShown by remember { mutableStateOf(windowArtworkGeneration != 0) }
            LaunchedEffect(Unit) {
                if (!introShown) {
                    delay(450)
                    introShown = true
                }
            }
            val introTop by animateFloatAsState(
                targetValue = if (introShown) 1f else 0f,
                animationSpec = tween(340, easing = FastOutSlowInEasing),
                label = "introTop",
            )

            val renderWidgets: @Composable (HomeWidgetConfig, WidgetReorderDisplay?, (Int, WidgetSpec) -> Unit) -> Unit =
                { widgets, reorder, onSelect ->
                    HomeWidgets(
                        widgets, widgetHeight, smartHomeGrid, net, weather,
                        config.weatherCityLabel.ifBlank { weatherResult?.ipLocationLabel.orEmpty() },
                        config.h24, displayApps, smartHome, config.homeAssistant.favorites,
                        config.homeAssistant.includeRoomName, homeWidgetRefresh, parentalState::isLocked,
                        liquidGlass = widgetLiquidGlass,
                        smbSetup = config.smbSetup,
                        tmdbCredential = tmdbCredential,
                        reorder = reorder,
                        onLongSelect = if (reorder == null) ({ slot -> widgetMenuSlot = slot }) else null,
                        onSelect = onSelect,
                    )
                }
            val reorderStart = reorderFrom
            if (reorderStart != null) {
                val dockMode = config.layout.isDockLayout()
                AppReorderScreen(
                    initialRows = sectionRows,
                    dockApps = dockApps.takeIf { dockMode },
                    start = reorderStart,
                    config = config,
                    accent = accent,
                    cardWidth = cardWidth,
                    gap = gap,
                    saving = savingReorder,
                    widgetContent = { widgets, reorder, pick ->
                        renderWidgets(widgets, reorder) { slot, _ -> pick(slot) }
                    },
                ) { original, reordered, originalWidgets, reorderedWidgets ->
                    when {
                        original == reordered && originalWidgets == reorderedWidgets -> reorderFrom = null
                        !savingReorder -> {
                            savingReorder = true
                            scope.launch {
                                try {
                                    store.update {
                                        val appsReordered = when {
                                            original == reordered -> it
                                            dockMode -> it.applyDockReorder(original.single().second, reordered.single().second)
                                            else -> it.applyReorder(original, reordered)
                                        }
                                        appsReordered.copy(
                                            widgets = appsReordered.widgets.applyWidgetReorder(originalWidgets, reorderedWidgets),
                                        )
                                    }
                                    reorderFrom = null
                                } catch (_: java.io.IOException) {
                                    Actions.toast(context, context.getString(R.string.toast_config_save_failed))
                                } finally {
                                    savingReorder = false
                                }
                            }
                        }
                    }
                }
            } else Column(Modifier.fillMaxSize()) {
                // The status bar sits ABOVE the content, so Up from the top row
                // reaches it — and its height IS the content's top inset (the top
                // padding is a function of the bar's height, nothing hardcoded).
                // When hidden it collapses to an invisible 4dp strip that is still
                // focusable: Up from the top row slides it back into view.
                var statusBarFocused by remember { mutableStateOf(false) }
                val firstAppFocus = remember { FocusRequester() }
                var firstAppFocused by remember { mutableStateOf(false) }
                val firstAppModifier = Modifier.focusRequester(firstAppFocus)
                    .onFocusChanged { firstAppFocused = it.isFocused }
                val sectionsList = rememberLazyListState()
                val firstCarousel = key(categorized.firstOrNull()?.first?.id) { rememberLazyListState() }
                var resetHomeFocus by remember { mutableStateOf(false) }
                val isDock = config.layout.isDockLayout()
                LaunchedEffect(homeUninstallFocus, isDock) {
                    val target = homeUninstallFocus ?: return@LaunchedEffect
                    if (!isDock) {
                        val section = categorized.indexOfFirst { it.first.id == target.position.sectionId }
                        if (section >= 0 && sectionsList.layoutInfo.visibleItemsInfo.none { it.index == section }) {
                            sectionsList.scrollToItem(section)
                        }
                    }
                }
                BackHandler(enabled = immersivePreview || trailerVisible || (isDock && dockExpanded) ||
                    (!firstAppFocused && categorized.isNotEmpty())) {
                    if (trailerVisible || immersivePreview) currentPreview?.finished?.complete(true)
                    if (immersivePreview) {
                        exitFullScreenPreview()
                        return@BackHandler
                    }
                    if (isDock && dockExpanded) dockExpanded = false
                    else if (!firstAppFocused) {
                        fixedDockPage = 0
                        resetHomeFocus = true
                    }
                }
                LaunchedEffect(resetHomeFocus) {
                    if (!resetHomeFocus) return@LaunchedEffect
                    try {
                        if (!isDock) {
                            sectionsList.scrollToItem(0)
                            if (config.layout != LAYOUT_GRID) firstCarousel.scrollToItem(0)
                        }
                        // Let the first tile attach before focusing it.
                        repeat(4) {
                            withFrameNanos {}
                            if (runCatching { firstAppFocus.requestFocus() }.isSuccess) return@LaunchedEffect
                        }
                    } finally {
                        resetHomeFocus = false
                    }
                }
                val statusBarHeight by animateDpAsState(
                    targetValue = if (immersivePreview || trailerVisible || config.showStatusBar || statusBarFocused || updatePrompt?.available != null) 80.dp else 4.dp,
                    label = "statusBarHeight",
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(statusBarHeight)
                        .drawWithContent { if (!trailerVisible) drawContent() }
                        .clipToBounds()
                        .onFocusChanged { statusBarFocused = it.hasFocus }
                        .focusGroup()
                        // Entrance: slide down from the top + fade in.
                        .graphicsLayer {
                            translationY = (introTop - 1f) * size.height
                            alpha = introTop
                        }
                ) {
                    StatusBar(
                        net = net,
                        time = time,
                        date = date,
                        showVpn = config.showVpnButton,
                        glass = config.statusBarGlass,
                        weather = weather,
                        weatherPlaceholder = if (needsGeoJs) R.string.weather_ip_enable
                        else if (weatherStatus == null) null
                        else if (weatherResult == null && weatherRequest != null) R.string.weather_loading_short
                        else R.string.weather_unavailable_short,
                        weatherDisplay = config.weatherDisplay,
                        onVpnClick = {
                            if (config.vpnApp.isNotEmpty()) launchApp(config.vpnApp)
                            else Actions.openVpnSettings(context)
                        },
                        onNetworkClick = { Actions.openNetworkSettings(context) },
                        onSettingsClick = { settingsSuppressRelease = false; openSettings() },
                        onWeatherClick = { if (weather != null) onWeatherClick() else openWeatherSettings() },
                        onWeatherLongClick = { openWeatherSettings(suppressRelease = true) },
                        onUpdateClick = updatePrompt?.takeIf { it.available != null }?.let { it::checkFromBell },
                        settingsFocus = trayFocus,
                        smartHomeFocus = smartHomeFocus,
                        tvInputsFocus = tvInputsFocus,
                        onTvInputsClick = if (config.showTvInputs && tvInputs.isNotEmpty()) ({ showTvInputs = true }) else null,
                        onSmartHomeClick = if (config.homeAssistant.enabled && smartHome != null) ({ openSmartHome(true) }) else null,
                        moodFocus = moodFocus,
                        onMoodClick = if (config.showMoodButton) ::openMood else null,
                    )
                }
                val showWidgets = config.widgets.hasWidgets && introShown && !immersivePreview && !trailerVisible
                val widgetContent: @Composable () -> Unit = {
                    renderWidgets(config.widgets, null) { slot, widget ->
                        openWidget(slot, widget)
                    }
                }
                if (showWidgets && (!isDock || dockExpanded || config.widgets.belowTray)) widgetContent()
                val dockModifier = Modifier.weight(1f).fillMaxWidth()
                    .focusRequester(dockGroup)
                    // A later Fixed dock page has no first app tile to fall back to.
                    .then(
                        if (config.layout == LAYOUT_FIXED_DOCK && !fixedDockAppsButton) Modifier.focusRestorer()
                        else Modifier.focusRestorer { firstAppFocus }
                    )
                    .onFocusChanged { dockHasFocus = it.hasFocus }
                    .focusGroup()
                    .graphicsLayer { translationY = dockSlide * size.height }
                    .drawWithContent { if (!trailerVisible) drawContent() }
                when {
                    config.layout == LAYOUT_FIXED_DOCK && !fixedDockAppsButton -> FixedDockArea(
                        modifier = dockModifier,
                        apps = dockApps,
                        config = config,
                        accent = accent,
                        cardWidth = cardWidth,
                        gap = gap,
                        intro = introShown,
                        page = fixedDockPage,
                        onPage = { fixedDockPage = it },
                        firstAppModifier = firstAppModifier,
                        uninstallFocus = homeUninstallFocus,
                        widgets = widgetContent.takeIf { showWidgets && !config.widgets.belowTray },
                        onLaunch = { app -> launchApp(app.pkg) },
                        onMenu = { app -> openAppMenu(app) },
                    )
                    isDock -> DockArea(
                        modifier = dockModifier,
                        apps = dockApps,
                        config = config,
                        accent = accent,
                        cardWidth = cardWidth,
                        gap = gap,
                        intro = introShown,
                        expanded = dockExpanded,
                        showAppsButton = fixedDockAppsButton,
                        dockFocus = firstAppFocus,
                        firstAppModifier = firstAppModifier,
                        uninstallFocus = homeUninstallFocus,
                        widgets = widgetContent.takeIf { showWidgets && !dockExpanded && !config.widgets.belowTray },
                        onExpandChange = { dockExpanded = it },
                        onLaunch = { app -> launchApp(app.pkg) },
                        onMenu = { app -> openAppMenu(app) },
                    )
                    else -> {
                        // Magnetic vertical scroll: the focused row is pinned to a
                        // fixed pivot just below the status bar, so the row above
                        // slides off leaving ~15% of its card peeking (like the
                        // dock's row-1 peek) and the target row drops into place and
                        // snaps. Same peek at the bottom. The pivot leaves room for
                        // the section label + a 15%-card sliver above the focused row.
                        val density = androidx.compose.ui.platform.LocalDensity.current
                        val cardHeightPx = with(density) { (cardWidth * 9f / 16f).toPx() }
                        val peekPx = cardHeightPx * 0.15f
                        val labelPx = with(density) {
                            if (config.showCategoryNames || categorized.any { it.first.visibleIcon != null }) 34.dp.toPx() else 0f
                        }
                        val pivotPx = peekPx + labelPx
                        val vPivot = remember(pivotPx) {
                            object : androidx.compose.foundation.gestures.BringIntoViewSpec {
                                override fun calculateScrollDistance(
                                    offset: Float,
                                    size: Float,
                                    containerSize: Float,
                                ): Float = offset - pivotPx
                            }
                        }
                        // Rows crossing the top edge fade out (and back in on the way
                        // down) instead of being hard-clipped by an invisible wall.
                        // Kept to the peek sliver so the focused section's label,
                        // which sits just below it, stays fully readable.
                        val fadePx = peekPx
                        // Hoisted out of drawWithContent: rebuilt inside the draw
                        // lambda it re-allocated a Brush (+ shader) every frame.
                        val fadeBrush = remember(fadePx) {
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black),
                                startY = 0f,
                                endY = fadePx,
                            )
                        }
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides vPivot
                        ) {
                            LazyColumn(
                                state = sectionsList,
                                modifier = Modifier
                                    .fillMaxSize()
                                    // Restore the last-focused card when focus returns
                                    // (e.g. coming back down from the status bar).
                                    .then(if (resetHomeFocus) Modifier else Modifier.focusRestorer())
                                    .graphicsLayer {
                                        translationY = dockSlide * size.height
                                        compositingStrategy = CompositingStrategy.Offscreen
                                    }
                                    .drawWithContent {
                                        if (!trailerVisible) {
                                            drawContent()
                                            drawRect(brush = fadeBrush, blendMode = BlendMode.DstIn)
                                        }
                                    },
                                contentPadding = PaddingValues(
                                    top = with(density) { pivotPx.toDp() },
                                    bottom = with(density) { peekPx.toDp() } + 16.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(gap),
                            ) {
                        items(categorized.size, key = { categorized[it].first.id }) { rowIndex ->
                            val (cat, catApps) = categorized[rowIndex]
                            val isGrid = config.layout == LAYOUT_GRID
                            // One-shot launch entrance (tied to introShown, so it never
                            // replays on scroll/navigation): carousel rows slide in from
                            // alternating sides and decelerate; the grid blooms per-icon
                            // (inside GridSection). The label fades in after either.
                            val rowEnter by animateFloatAsState(
                                targetValue = if (introShown) 1f else 0f,
                                animationSpec = tween(500, easing = LinearOutSlowInEasing),
                                label = "rowEnter",
                            )
                            val labelAlpha by animateFloatAsState(
                                targetValue = if (introShown) 1f else 0f,
                                animationSpec = tween(280, delayMillis = 320),
                                label = "labelFade",
                            )
                            val slideDir = if (rowIndex % 2 == 0) 1f else -1f
                            Column(
                                modifier = if (!isGrid) Modifier.graphicsLayer {
                                    translationX = (1f - rowEnter) * slideDir * size.width
                                    alpha = rowEnter
                                } else Modifier
                            ) {
                                if (config.showCategoryNames || cat.visibleIcon != null) {
                                    SectionHeading(
                                        cat, config.showCategoryNames,
                                        Modifier.graphicsLayer { alpha = labelAlpha }
                                            .padding(start = 44.dp, bottom = 10.dp),
                                    )
                                }
                                if (isGrid) {
                                    GridSection(
                                        catApps, config, accent,
                                        cardWidth, gap, introShown,
                                        firstAppModifier = if (rowIndex == 0) firstAppModifier else Modifier,
                                        uninstallFocus = homeUninstallFocus.takeIf { it?.position?.sectionId == cat.id },
                                        onLaunch = { app -> launchApp(app.pkg) },
                                        onMenu = { app -> openAppMenu(app, cat.id) },
                                    )
                                } else {
                                    CarouselSection(
                                        catApps, config, accent,
                                        cardWidth, gap,
                                        state = if (rowIndex == 0) firstCarousel else rememberLazyListState(),
                                        firstAppModifier = if (rowIndex == 0) firstAppModifier else Modifier,
                                        uninstallFocus = homeUninstallFocus.takeIf { it?.position?.sectionId == cat.id },
                                        onLaunch = { app -> launchApp(app.pkg) },
                                        onMenu = { app -> openAppMenu(app, cat.id) },
                                    )
                                }
                            }
                        }
                            }
                        }
                    }
                }
            }

            if (immersivePreview && !immersiveTray && !trailerVisible && deck != null &&
                (preview?.manualTrailerAvailable == true || deck.manualTrailerStatus != ManualTrailerStatus.Idle)
            ) {
                Box(
                    modifier = Modifier.align(Alignment.TopStart)
                        .padding(start = 40.dp, top = 18.dp)
                        .launcherGlass(LocalCornerRadius.current, GlassPanel.PreviewHint)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (deck.manualTrailerStatus == ManualTrailerStatus.Loading) {
                        val loading = stringResource(R.string.trailer_loading)
                        ProgressRing(
                            progress = null,
                            modifier = Modifier.semantics {
                                contentDescription = loading
                                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                            },
                            color = Color.White,
                        )
                    } else {
                        Text(
                            text = stringResource(
                                if (deck.manualTrailerStatus == ManualTrailerStatus.Unavailable) R.string.trailer_not_found
                                else R.string.trailer_press_ok,
                            ),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium.copy(shadow = Shadow(Color.Black, blurRadius = 5f)),
                        )
                    }
                }
            }

            if (showPreviewDots && deck != null && deck.count > 0) {
                PreviewPageDots(deck.index, deck.count, Modifier.align(Alignment.BottomCenter))
            }

            // ----- dialogs -----
            widgetMenuSlot?.let { slot ->
                config.widgets.slots[slot]?.let { widget ->
                    fun closeMenu() { widgetMenuSlot = null }
                    MenuDialog(
                        title = widget.camera?.name ?: stringResource(widget.kind.label),
                        entries = listOf(
                            MenuEntry(stringResource(R.string.menu_open), AppIcons.Play) {
                                closeMenu()
                                openWidget(slot, widget)
                            },
                            MenuEntry(stringResource(R.string.menu_reorder), AppIcons.Move) {
                                closeMenu()
                                reorderFrom = ReorderStart.Widget(slot)
                            },
                            MenuEntry(stringResource(R.string.menu_customize), AppIcons.Pencil) {
                                closeMenu()
                                openSettings(SettingsScreen.Widgets, widgetSlot = slot)
                            },
                            MenuEntry(stringResource(R.string.widget_remove), AppIcons.Delete) {
                                closeMenu()
                                scope.launch {
                                    try {
                                        store.update { current ->
                                            val widgets = current.widgets
                                            if (widgets.slots[slot] != widget) current
                                            else current.copy(widgets = widgets.copy(slots = widgets.slots - slot))
                                        }
                                    } catch (_: java.io.IOException) {
                                        Actions.toast(context, context.getString(R.string.toast_config_save_failed))
                                    }
                                }
                            },
                        ),
                        onDismiss = ::closeMenu,
                        openedByHold = true,
                    )
                }
            }
            menuFor?.let { app ->
                AppContextMenu(
                    app = app,
                    isHidden = app.pkg in config.hidden,
                    onDismiss = { menuFor = null },
                    onOpen = { menuFor = null; launchApp(app.pkg) },
                    onMove = {
                        menuFor = null
                        val section = menuSectionId ?: categorized.firstOrNull { (_, apps) ->
                            apps.any { it.pkg == app.pkg }
                        }?.first?.id
                        if (section != null) reorderFrom = ReorderStart.App(AppPlacement(section, app.pkg))
                    },
                    onToggleHide = {
                        menuFor = null
                        scope.launch {
                            store.update {
                                it.copy(
                                    hidden = if (app.pkg in it.hidden) it.hidden - app.pkg
                                    else it.hidden + app.pkg
                                )
                            }
                        }
                    },
                    onCustomize = { menuFor = null; customizeFor = app },
                    onAppInfo = { menuFor = null; appInfo(app.pkg) },
                    onClose = { menuFor = null; closeApp(app.pkg) },
                    onUninstall = { menuFor = null; uninstallApp(app.pkg) },
                )
            }

            customizeFor?.let { app ->
                AppCustomizeMenu(
                    app = app,
                    onRename = { customizeFor = null; renameFor = app },
                    onPickIcon = {
                        customizeFor = null
                        iconSourceFor = app
                    },
                    onReset = {
                        customizeFor = null
                        scope.launch {
                            withContext(Dispatchers.IO) { AppRepository.clearOverrideImages(context.applicationContext, app.pkg) }
                            store.update { it.copy(labelOverrides = it.labelOverrides - app.pkg) }
                            overrideVersion++
                        }
                    },
                    lockAction = if (parentalState.enabled) {
                        {
                            customizeFor = null
                            val lock = !parentalState.isLocked(app.pkg)
                            val title = if (lock) R.string.parental_lock_app else R.string.parental_unlock_app
                            pinPrompt = PinPrompt(title, verify = { parental.lock(it, app.pkg, lock) })
                        }
                    } else null,
                    isLocked = parentalState.isLocked(app.pkg),
                    onDismiss = { customizeFor = null },
                )
            }

            // All icon sources land on the BANNER slot — this is a TV launcher,
            // banners are the primary tile art, and a bare app icon stretched
            // into a 16:9 tile looks wrong, so it's always the banner (an app's
            // own banner verbatim, or an icon composited onto the same card
            // IconPack.compositeOnCard uses for pack logos) that gets saved.
            iconSourceFor?.let { app ->
                IconSourceMenu(
                    app = app,
                    hasPacks = iconPacks.isNotEmpty(),
                    onPhoto = {
                        iconSourceFor = null
                        bannerTargetPkg = app.pkg
                        runCatching { bannerPicker.launch(arrayOf("image/*")) }
                            .onFailure { Actions.toast(context, context.getString(R.string.toast_no_picker)) }
                    },
                    onFromApp = { iconSourceFor = null; appIconPickFor = app },
                    onFromPack = { iconSourceFor = null; packIconPickFor = app },
                    onFromLibrary = { iconSourceFor = null; libraryIconPickFor = app },
                    onDismiss = { iconSourceFor = null },
                )
            }

            appIconPickFor?.let { app ->
                AppIconPickDialog(
                    apps = apps.filter { it.pkg != app.pkg },
                    onPick = { picked ->
                        appIconPickFor = null
                        val bitmap = picked.banner?.asAndroidBitmap()
                            ?: picked.icon?.asAndroidBitmap()?.let { IconPack.compositeOnCard(it) }
                        if (bitmap != null) {
                            scope.launch {
                                if (AppRepository.saveOverrideBannerBitmap(context.applicationContext, app.pkg, bitmap)) overrideVersion++
                                else Actions.toast(context, context.getString(R.string.icon_save_failed))
                            }
                        }
                    },
                    onDismiss = { appIconPickFor = null },
                )
            }

            packIconPickFor?.let { app ->
                PackIconPickDialog(
                    packs = iconPacks,
                    apps = apps,
                    onPick = { packPkg, drawableName ->
                        packIconPickFor = null
                        scope.launch {
                            val bitmap = withContext(Dispatchers.IO) {
                                IconPack.loadPackBanner(context.applicationContext, packPkg, drawableName)
                            }
                            if (bitmap != null && AppRepository.saveOverrideBannerBitmap(context.applicationContext, app.pkg, bitmap)) overrideVersion++
                            else Actions.toast(context, context.getString(R.string.icon_save_failed))
                        }
                    },
                    onDismiss = { packIconPickFor = null },
                )
            }

            libraryIconPickFor?.let { app ->
                LibraryIconPickDialog(
                    onPick = { icon ->
                        libraryIconPickFor = null
                        scope.launch {
                            val bitmap = withContext(Dispatchers.Default) {
                                val glyph = icon.render(192)
                                try { IconPack.compositeOnCard(glyph) }
                                finally { glyph.recycle() }
                            }
                            try {
                                if (AppRepository.saveOverrideBannerBitmap(context.applicationContext, app.pkg, bitmap)) overrideVersion++
                                else Actions.toast(context, context.getString(R.string.icon_save_failed))
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    },
                    onDismiss = { libraryIconPickFor = null },
                )
            }

            renameFor?.let { app ->
                TextEntryDialog(
                    title = stringResource(R.string.menu_rename),
                    initial = app.label,
                    onSave = { newLabel ->
                        scope.launch {
                            store.update { it.copy(labelOverrides = it.labelOverrides + (app.pkg to newLabel.take(256))) }
                        }
                        renameFor = null
                    },
                    onDismiss = { renameFor = null },
                )
            }

            if (showSettings) {
                SettingsSheet(
                    config = config,
                    restoreRevision = restoreRevision,
                    pendingRestorePermissionReview = pendingRestorePermissionReview,
                    smartHomeWidgetCapacity = smartHomeGrid.capacity,
                    hasTvInputs = tvInputs.isNotEmpty(),
                    onStartRemoteAccessibilitySetup = if (pendingRemoteAccessibilitySetup) ({
                        pendingRemoteAccessibilitySetup = false
                    }) else null,
                    apps = displayApps,
                    iconPacks = iconPacks,
                    store = store,
                    parental = parental,
                    parentalState = parentalState,
                    onLaunchApp = ::launchApp,
                    onAppInfo = ::appInfo,
                    onUninstallApp = { uninstallApp(it, fromSettings = true) },
                    uninstallFocus = uninstallFocus.takeIf { removed?.fromSettings == true },
                    onDismiss = {
                        showSettings = false
                        settingsSuppressRelease = false
                    },
                    onPlaySearchedMood = { videos ->
                        showSettings = false
                        settingsSuppressRelease = false
                        activeMood = videos
                    },
                    onWallpaperChanged = { wallpaperVersion++ },
                    onRestartAerials = {
                        aerialHttpClient.connectionPool.evictAll()
                        aerialRestart++
                    },
                    onRerunWizard = {
                        showSettings = false
                        rerunWizard = true
                    },
                    onHomeSetupComplete = {
                        showSettings = false
                        pressHomeAtTick = homeIntentTick
                    },
                    updatePrompt = updatePrompt,
                    initialScreen = settingsStartScreen,
                    initialPhotoWidgetSlot = settingsPhotoWidgetSlot,
                    initialWidgetSlot = settingsWidgetSlot,
                    homeAssistant = smartHome,
                    onHomeCredentialsChanged = { smartHomeRevision++ },
                    weatherStatus = weatherStatus,
                    weatherLocationName = weatherResult?.ipLocationLabel,
                    canRetryWeather = weatherRequest != null && weatherResult != null &&
                        (weatherRequest.source != WEATHER_SRC_GEOIP ||
                            weatherResult?.failure == WeatherFailure.ForecastUnavailable),
                    onRetryWeather = { weatherRetryTick++ },
                    suppressInitialRelease = settingsSuppressRelease,
                )
            }

            HomeCameraWorkflowMonitor(smartHome, config.homeAssistant.cameraWorkflow, config.homeAssistant.favorites)

            BackHandler(enabled = remoteMoodSearch != null) { remoteMoodSearch = null }
            if (pickingMood) MoodPicker(
                initialQuery = config.moodSearchQuery,
                onSelect = { mood ->
                    pickingMood = false
                    activeMood = mood.videos
                },
                onSearchResults = { videos ->
                    pickingMood = false
                    activeMood = videos
                },
                onDismiss = dismissMood,
            )
            activeMood?.let { MoodPlayback(it, config.moodMuted, dismissMood) }

            if (showTvInputs && tvInputs.isNotEmpty()) {
                TvInputsDialog(tvInputs) {
                    showTvInputs = false
                    if (config.showTvInputs && config.showStatusBar) scope.launch {
                        withFrameNanos { }
                        runCatching { tvInputsFocus.requestFocus() }
                    }
                }
            }

            if (showSmartHome && smartHome != null) {
                val dismiss: () -> Unit = {
                    showSmartHome = false
                    if (openedSmartHomeFromTray) scope.launch {
                        withFrameNanos { }
                        runCatching { smartHomeFocus.requestFocus() }
                    }
                }
                val camera = smartHomeWidget?.camera
                if (camera != null) {
                    HomeCameraWidgetPlayback(smartHome, camera.entityId, camera.name, dismiss)
                } else {
                    val favorites = config.homeAssistant.favorites
                    val devices = smartHomeWidget?.homeDeviceIds(smartHome.server, favorites, smartHomeGrid.capacity)
                        ?: favorites
                    HomeDevicesDialog(
                        smartHome, devices, commandScope = scope, includeRoomName = config.homeAssistant.includeRoomName,
                        groupByRoom = config.homeAssistant.groupOverlayByRoom,
                        onDeviceChanged = { homeWidgetRefresh++ }, onDismiss = dismiss,
                    )
                }
            }

            closeFailure?.let { (pkg, message) ->
                MenuDialog(
                    title = stringResource(message),
                    entries = buildList {
                        if (message == R.string.adb_enable_required) {
                            add(MenuEntry(stringResource(R.string.home_open_debugging), AppIcons.Gear) {
                                closeFailure = null
                                Actions.openDebuggingSettings(context)
                            })
                        }
                        add(MenuEntry(stringResource(R.string.menu_app_info), AppIcons.Info) {
                            closeFailure = null
                            appInfo(pkg)
                        })
                        add(MenuEntry(stringResource(R.string.cancel), AppIcons.Stop) { closeFailure = null })
                    },
                    onDismiss = { closeFailure = null },
                )
            }
            pinPrompt?.let { PinDialog(it) { pinPrompt = null } }
            if (showRemoteAccessReview) {
                val companionInstalled = remember(context, resumeTick) { RemoteCompanion.isInstalled(context) }
                MenuDialog(
                    title = stringResource(R.string.remote_access_title),
                    description = stringResource(
                        if (companionInstalled) R.string.remote_access_required else R.string.remote_companion_required,
                    ),
                    entries = listOf(
                        MenuEntry(stringResource(
                            if (companionInstalled) R.string.remote_open_accessibility else R.string.remote_buttons,
                        ), AppIcons.Dpad) {
                            finishRemoteAccessReview()
                            openSettings(SettingsScreen.RemoteButtons)
                            pendingRemoteAccessibilitySetup = true
                        },
                        MenuEntry(stringResource(R.string.update_later), AppIcons.Stop, ::finishRemoteAccessReview),
                    ),
                    onDismiss = ::finishRemoteAccessReview,
                )
            }
            if (!showRemoteAccessReview) updatePrompt?.let {
                AppUpdateDialog(it, onCompanionUpdated = { pendingRemoteAccessCheck = true })
            }
            if (showSetupHomePrompt) PressHomeDialog(waitForHome = true) {}
            if (pendingRestorePermissionReview != null &&
                (activity as? com.conreo.couchytv.MainActivity)?.attachedLanguage == config.language
            ) {
                key(pendingRestorePermissionReview) {
                    RestorePermissionReview(
                        config = config,
                        onSmbChanged = { profile ->
                            store.update { it.copy(smbSetup = profile?.setup) }
                            if (profile == null || profile.verified) wallpaperVersion++
                        },
                        onHomeAssistantPaired = { server ->
                            store.update { current ->
                                if (homeAssistantUrl(current.homeAssistant.server) != server) current
                                else current.copy(homeAssistant = current.homeAssistant.copy(wasPaired = true))
                            }
                            smartHomeRevision++
                        },
                        onFinished = { store.finishRestorePermissionReview(pendingRestorePermissionReview) },
                    )
                }
            }

            if (showForecast) {
                weather?.let {
                    val forecastLocation = weatherResult?.forecastLocation
                    val coordinateFormat = java.text.NumberFormat.getNumberInstance(context.resources.configuration.locales[0]).apply {
                        maximumFractionDigits = 3
                        isGroupingUsed = false
                    }
                    val location = config.weatherCityLabel.takeIf {
                        config.weatherLocationSource == WEATHER_SRC_LATLONG && it.isNotBlank()
                    } ?: forecastLocation?.let { point ->
                        point.label.ifBlank {
                            if (config.weatherLocationSource == WEATHER_SRC_ZIP) {
                                "${config.weatherZip}, ${config.weatherCountry.ifBlank { "US" }}"
                            } else {
                                "${coordinateFormat.format(point.latitude)}°, ${coordinateFormat.format(point.longitude)}°"
                            }
                        }
                    }
                    WeatherForecastDialog(
                        weather = it,
                        location = location,
                        view = config.weatherForecastView,
                        iconStyle = config.weatherForecastIconStyle,
                        h24 = config.h24,
                        stale = weatherResult?.failure == WeatherFailure.ForecastUnavailable,
                        onDismiss = { showForecast = false },
                    )
                }
            }
        }
    }
    }
    }
    // Fondu: the couch boot logo fades out over the freshly-drawn launcher.
    // Wait for a real drawn frame (not just first composition) so the fade
    // begins once the heavy first frame is actually on screen — the breathing
    // logo covers that hitch instead of fading out through it.
    var booted by remember { mutableStateOf(windowArtworkGeneration != 0) }
    LaunchedEffect(Unit) {
        if (!booted) {
            repeat(2) { withFrameNanos {} }
            booted = true
        }
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = !booted,
        enter = androidx.compose.animation.EnterTransition.None,
        exit = androidx.compose.animation.fadeOut(tween(500)),
        modifier = Modifier.fillMaxSize(),
    ) { LoadingScreen() }
    }
}

/** Wait until hardware rendering has submitted an actual Home frame before attaching video. */
private suspend fun awaitHomeFrame(view: android.view.View): Boolean {
    val observer = view.viewTreeObserver
    if (android.os.Build.VERSION.SDK_INT >= 29 && view.isAttachedToWindow &&
        view.isHardwareAccelerated && observer.isAlive
    ) {
        suspendCancellableCoroutine<Unit> { continuation ->
            val committed = Runnable { continuation.resume(Unit) }
            observer.registerFrameCommitCallback(committed)
            continuation.invokeOnCancellation {
                view.post { if (observer.isAlive) observer.unregisterFrameCommitCallback(committed) }
            }
            view.postInvalidateOnAnimation()
        }
        return true
    }
    // Android 9 and software rendering cannot report a hardware frame commit.
    repeat(2) { withFrameNanos {} }
    return false
}

/* --------------------- carousel: fixed selection --------------------- */

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun CarouselSection(
    catApps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    cardWidth: Dp,
    gap: Dp,
    state: LazyListState,
    firstAppModifier: Modifier,
    uninstallFocus: UninstallFocus?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    LaunchedEffect(uninstallFocus, catApps) {
        val target = uninstallFocus ?: return@LaunchedEffect
        val index = catApps.indexOfFirst { it.pkg == target.position.packageName }
        if (index >= 0) {
            state.scrollToItem(index)
            target.request()
        }
    }

    // Pivot scrolling done RIGHT: instead of letting the default
    // bring-into-view scroll minimally and then re-pinning by hand (two
    // fighting animations = the janky feel), we replace the scroll spec so
    // the ONLY scroll that ever happens places the focused card at the
    // fixed pivot (the 44dp start padding) in one smooth motion.
    val padPx = with(androidx.compose.ui.platform.LocalDensity.current) { GroupedAppsSideInset.toPx() }
    val pivotSpec = remember(padPx) {
        object : androidx.compose.foundation.gestures.BringIntoViewSpec {
            override fun calculateScrollDistance(
                offset: Float,
                size: Float,
                containerSize: Float,
            ): Float = offset - padPx
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides pivotSpec
    ) {
        LazyRow(
            state = state,
            contentPadding = PaddingValues(horizontal = GroupedAppsSideInset),
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            items(catApps.size, key = { catApps[it].pkg }) { i ->
                val app = catApps[i]
                AppCard(
                    app = app,
                    isMoving = false,
                    isHidden = app.pkg in config.hidden,
                    accent = accent,
                    focusRingWidth = config.focusRingWidth,
                    cardWidth = cardWidth,
                    showLabel = config.showAppLabels,
                    modifier = (if (i == 0) firstAppModifier else Modifier)
                        .then(uninstallFocus?.modifierFor(app.pkg) ?: Modifier),
                    onLaunch = { onLaunch(app) },
                    onLongPress = { onMenu(app) },
                )
            }
        }
    }
}

/* ------------------- grid: everything on screen ------------------- */

/** Columns are derived from the available width, card size and spacing —
 *  a row can never overflow, so the last icon is never squeezed. */
@Composable
private fun GridSection(
    catApps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    cardWidth: Dp,
    gap: Dp,
    intro: Boolean,
    firstAppModifier: Modifier,
    uninstallFocus: UninstallFocus?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    LaunchedEffect(uninstallFocus, intro) {
        if (intro) uninstallFocus?.request()
    }

    BoxWithConstraints(
        Modifier.fillMaxWidth().padding(horizontal = GroupedAppsSideInset),
        contentAlignment = Alignment.TopStart,
    ) {
        val (cols, gapUsed) = fitRow(maxWidth, cardWidth, gap)
        val blockWidth = cardWidth * cols + gapUsed * (cols - 1)
        val rows = catApps.chunked(cols)
        // Launch entrance: icons bloom out from the section's centre — the middle
        // tiles pop first (scale + fade), outer ones stagger by distance. One-shot
        // via `intro`; sections composed later (scroll) start settled, no replay.
        val centerR = (rows.size - 1) / 2f
        val centerC = (cols - 1) / 2f
        val maxDist = kotlin.math.hypot(centerC.toDouble(), centerR.toDouble())
            .toFloat().coerceAtLeast(1f)
        Column(
            Modifier.width(blockWidth),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            rows.forEachIndexed { r, rowApps ->
                Row(horizontalArrangement = Arrangement.spacedBy(gapUsed)) {
                    rowApps.forEachIndexed { c, app ->
                        val dist = kotlin.math.hypot((c - centerC).toDouble(), (r - centerR).toDouble()).toFloat()
                        val bloom by animateFloatAsState(
                            targetValue = if (intro) 1f else 0f,
                            animationSpec = tween(
                                durationMillis = 300,
                                delayMillis = (dist / maxDist * 240f).toInt(),
                                easing = FastOutSlowInEasing,
                            ),
                            label = "bloom",
                        )
                        AppCard(
                            app = app,
                            isMoving = false,
                            isHidden = app.pkg in config.hidden,
                            accent = accent,
                            focusRingWidth = config.focusRingWidth,
                            cardWidth = cardWidth,
                            showLabel = config.showAppLabels,
                            modifier = (if (r == 0 && c == 0) firstAppModifier else Modifier)
                                .then(uninstallFocus?.modifierFor(app.pkg) ?: Modifier)
                                .graphicsLayer {
                                    alpha = bloom
                                    val s = 0.8f + 0.2f * bloom
                                    scaleX = s
                                    scaleY = s
                                },
                            onLaunch = { onLaunch(app) },
                            onLongPress = { onMenu(app) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PreviewPageDots(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    sampleBackdrop: Boolean = true,
) {
    Row(
        modifier.padding(bottom = 24.dp).launcherGlass(14.dp, GlassPanel.PreviewDots, sampleBackdrop = sampleBackdrop)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { position ->
            val selected = position == index
            Box(Modifier.size(if (selected) 8.dp else 6.dp)
                .background(Color.White.copy(alpha = if (selected) 1f else 0.55f), CircleShape))
        }
    }
}

/* ----- dock: floating glass panel with one row; Down = full grid over blurred bg ----- */

@Composable
private fun DockArea(
    modifier: Modifier,
    apps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    cardWidth: Dp,
    gap: Dp,
    intro: Boolean,
    expanded: Boolean,
    showAppsButton: Boolean,
    dockFocus: FocusRequester,
    firstAppModifier: Modifier,
    uninstallFocus: UninstallFocus?,
    widgets: (@Composable () -> Unit)?,
    onExpandChange: (Boolean) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    val gridFocus = remember { FocusRequester() }
    val appsButtonFocus = remember { FocusRequester() }
    var openedWithAppsButton by remember { mutableStateOf(false) }
    // Which dock column the user pressed Down from, so the grid opens focused on
    // that column of the 2nd row — pressing Down moves down, not back to icon #1.
    var expandFromCol by remember { mutableIntStateOf(0) }
    LaunchedEffect(expanded, intro) {
        if (!intro || uninstallFocus != null) return@LaunchedEffect // wait for the launch entrance
        // Claim focus over the first few frames (not after a delay): otherwise the
        // focus, briefly orphaned when the old row's node leaves, snaps to the first
        // focusable — the status-bar VPN icon — and flashes selected before we grab it.
        val target = when {
            expanded -> gridFocus
            showAppsButton && openedWithAppsButton -> appsButtonFocus
            else -> dockFocus
        }
        repeat(4) {
            withFrameNanos {}
            runCatching { target.requestFocus() }
        }
    }

    // Size + spacing define how many icons the dock holds; the SAME count
    // becomes the grid's columns when unfolded, and both states are centered
    // with the same column math — so icons never shift horizontally.
    BoxWithConstraints(modifier) {
        val (cols, gapUsed) = fitDockRow(maxWidth, cardWidth, gap)
        val cardHeight = cardWidth * 9f / 16f
        val rows = apps.chunked(cols)
        val hasOverflow = rows.size > 1
        val canExpand = if (showAppsButton) apps.isNotEmpty() else hasOverflow
        val dockCapacity = if (showAppsButton) cols - 1 else cols
        LaunchedEffect(canExpand, expanded) {
            if (!canExpand && expanded) onExpandChange(false)
        }
        val gridList = rememberLazyListState()
        LaunchedEffect(uninstallFocus, apps, cols, expanded, intro) {
            val target = uninstallFocus ?: return@LaunchedEffect
            if (!intro) return@LaunchedEffect
            val index = apps.indexOfFirst { it.pkg == target.position.packageName }
            if (index < 0) return@LaunchedEffect
            if (!expanded && index >= dockCapacity) {
                onExpandChange(true)
                return@LaunchedEffect
            }
            if (expanded && !canExpand) return@LaunchedEffect
            if (expanded) gridList.scrollToItem(index / cols)
            target.request()
        }
        // The grid opens focused on row 0, same column as the dock icon we came
        // from (row 0 is those same icons) — focus stays put, it doesn't jump down.
        val targetRow = 0
        val targetCol = expandFromCol.coerceIn(0, (rows.getOrNull(targetRow)?.size ?: 1) - 1)
        // Fixed block width shared by every row: complete rows are centered,
        // and a partial LAST row stays left-aligned with the columns above.
        val blockWidth = cardWidth * cols + gapUsed * (cols - 1)
        val peekH = cardHeight * DockBottomPeekFraction
        // Distance between the grid's row-0 spot (top, 24dp pad) and the dock's
        // row-0 spot (bottom): the grid slides straight out of / back into the
        // dock icons, so the same icons read as one set rising and sinking.
        val dockRisePx = with(androidx.compose.ui.platform.LocalDensity.current) {
            (maxHeight - peekH - cardHeight - 42.dp - gap).toPx()
        }.toInt().coerceAtLeast(0)
        // Row spacing morphs from a wide "dock" gap down to the tight grid gap as
        // it opens (rows start far apart, like the dock, then draw together), and
        // back out on close.
        val rowGap by animateDpAsState(
            targetValue = if (expanded) gap else gap + cardHeight * 0.35f,
            animationSpec = tween(340, easing = FastOutSlowInEasing),
            label = "rowGap",
        )
        Column(Modifier.fillMaxSize()) {
            if (widgets == null) Spacer(Modifier.weight(1f))
            else Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { widgets() }
            // Glass panel + row-0 icons, DISSOCIATED so they animate apart: the
            // frosted panel slides DOWN and fades out; the icons fade and drift
            // UP (toward the grid), while the grid rises them into position.
            Box(
                Modifier.fillMaxWidth().padding(bottom = gap),
                contentAlignment = Alignment.Center,
            ) {
                DockGlassPanel(
                    visible = intro && !expanded,
                    rowApps = apps.take(dockCapacity),
                    config = config,
                    accent = accent,
                    firstAppModifier = firstAppModifier,
                    uninstallFocus = uninstallFocus.takeUnless { expanded },
                    cardWidth = cardWidth,
                    gapUsed = gapUsed,
                    innerPadding = DockPanelPadding,
                    onExpandFrom = if (showAppsButton) null else ({ column ->
                        if (hasOverflow) {
                            expandFromCol = column
                            onExpandChange(true)
                        }
                    }),
                    appsButtonModifier = if (showAppsButton) {
                        val first = if (dockCapacity == 0 || apps.isEmpty()) firstAppModifier else Modifier
                        first.focusRequester(appsButtonFocus)
                    } else Modifier,
                    onAppsClick = if (showAppsButton) ({
                        if (canExpand) {
                            openedWithAppsButton = true
                            expandFromCol = dockCapacity
                            gridList.requestScrollToItem(0)
                            onExpandChange(true)
                        }
                    }) else null,
                    onLaunch = onLaunch,
                    onMenu = onMenu,
                )
            }
            // Teaser: the tops of the 2nd row's cards peeking at the bottom edge.
            // Fades in in SYNC with the dock icons (same delay), so the peek never
            // appears before row 0 on collapse.
            if (showAppsButton && !expanded) Spacer(Modifier.height(fixedDockBottomPeekSpace(cardWidth)))
            AnimatedVisibility(
                visible = intro && !expanded && hasOverflow && !showAppsButton,
                enter = fadeIn(tween(200, delayMillis = 220)),
                exit = fadeOut(tween(200)),
            ) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gapUsed)) {
                        rows.getOrNull(1).orEmpty().forEach { app ->
                            PeekStrip(app, cardWidth, cardHeight, peekH)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            // The grid slides straight out of the dock (row 0 aligned with the
            // dock icons) and sinks back into it — one continuous set of icons,
            // ease-in-out (S-curve). Fades in fast so it covers the dock row
            // cleanly instead of double-exposing.
            enter = fadeIn(tween(150)) +
                slideInVertically(tween(340, easing = FastOutSlowInEasing)) { dockRisePx },
            // Closing: sink back into the dock (S-curve) and only fade out at the
            // very end, so the grid stays solid the whole way down.
            exit = fadeOut(tween(120, delayMillis = 240)) +
                slideOutVertically(tween(340, easing = FastOutSlowInEasing)) { dockRisePx },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = gridList,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(rowGap),
            ) {
                items(rows.size, key = { rows.getOrNull(it)?.firstOrNull()?.pkg ?: "row$it" }) { r ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                        Box(Modifier.width(blockWidth)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(gapUsed)) {
                                rows[r].forEachIndexed { c, app ->
                                    AppCard(
                                        app = app,
                                        isMoving = false,
                                        isHidden = app.pkg in config.hidden,
                                        accent = accent,
                                        focusRingWidth = config.focusRingWidth,
                                        cardWidth = cardWidth,
                                        showLabel = config.showAppLabels,
                                        // At the top boundary, Up mirrors Back: the
                                        // full library sinks into the dock instead of
                                        // leaving focus stranded in the open grid.
                                        modifier = (when {
                                            r == targetRow && c == targetCol -> Modifier.focusRequester(gridFocus)
                                            else -> Modifier
                                        }).then(
                                            uninstallFocus.takeIf { expanded }?.modifierFor(app.pkg) ?: Modifier,
                                        ).onPreviewKeyEvent { event ->
                                            if (
                                                r == 0 &&
                                                event.type == KeyEventType.KeyDown &&
                                                event.key == Key.DirectionUp
                                            ) {
                                                onExpandChange(false)
                                                true
                                            } else {
                                                false
                                            }
                                        },
                                        onLaunch = { onLaunch(app) },
                                        onLongPress = { onMenu(app) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The dock's glass panel with its row-0 icons — DISSOCIATED so they
 * animate independently on expand: the glass background slides DOWN and fades
 * out fast, while the icons fade and drift UP as the grid rises them into place.
 * Kept in its own (non-Column) composable so AnimatedVisibility resolves to the
 * plain overload, and so LocalCornerRadius updates the corners live.
 */
@Composable
private fun DockGlassPanel(
    visible: Boolean,
    rowApps: List<AppEntry>,
    config: LauncherConfig,
    accent: Color,
    firstAppModifier: Modifier,
    uninstallFocus: UninstallFocus?,
    cardWidth: Dp,
    gapUsed: Dp,
    innerPadding: Dp,
    onExpandFrom: ((Int) -> Unit)?,
    appsButtonModifier: Modifier,
    onAppsClick: (() -> Unit)?,
    onLaunch: (AppEntry) -> Unit,
    onMenu: (AppEntry) -> Unit,
) {
    Box(contentAlignment = Alignment.Center) {
        // Glass background — its exit is the exact mirror of its enter: rises
        // up + fades in on close, sinks down + fades out on open (same 300ms fade
        // / 500ms S-curve slide, just reversed).
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(300)) +
                slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it },
            exit = fadeOut(tween(300)) +
                slideOutVertically(tween(340, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.matchParentSize(),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .launcherGlass(LocalCornerRadius.current + 14.dp, GlassPanel.Dock)
            )
        }
        // Icons — on OPEN they vanish almost instantly (the rising grid takes
        // over); on CLOSE they wait for the grid to sink back before fading in.
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200, delayMillis = 220)),
            exit = fadeOut(tween(90)),
        ) {
            Row(
                Modifier.padding(innerPadding),
                horizontalArrangement = Arrangement.spacedBy(gapUsed),
            ) {
                rowApps.forEachIndexed { i, app ->
                    AppCard(
                        app = app,
                        isMoving = false,
                        isHidden = app.pkg in config.hidden,
                        accent = accent,
                        focusRingWidth = config.focusRingWidth,
                        cardWidth = cardWidth,
                        showLabel = config.showAppLabels,
                        modifier = (if (i == 0) firstAppModifier else Modifier)
                            .then(uninstallFocus?.modifierFor(app.pkg) ?: Modifier)
                            .onPreviewKeyEvent { e ->
                            if (
                                onExpandFrom != null && e.type == KeyEventType.KeyDown &&
                                e.key == Key.DirectionDown
                            ) { onExpandFrom(i); true } else false
                        },
                        onLaunch = { onLaunch(app) },
                        onLongPress = { onMenu(app) },
                    )
                }
                if (onAppsClick != null) {
                    FixedDockAppsSeparator(cardWidth)
                    FixedDockAppsTile(cardWidth, appsButtonModifier, onClick = onAppsClick)
                }
            }
        }
    }
}

/**
 * One second-row peek strip: the top slice of a card. It's its OWN composable
 * (not inline) so reading LocalCornerRadius here gives it an independent
 * recomposition scope — roundness changes update it live, exactly like AppCard.
 */
@Composable
private fun PeekStrip(app: AppEntry, cardWidth: Dp, cardHeight: Dp, peekH: Dp) {
    val corner = LocalCornerRadius.current
    Box(
        Modifier
            .width(cardWidth)
            .height(peekH)
            .clip(RoundedCornerShape(topStart = corner, topEnd = corner))
            .background(app.tile),
    ) {
        key(LocalHomeArtworkGeneration.current) {
            if (app.banner != null) {
                Image(
                    bitmap = app.banner,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    // full card height, parent clips to peekH → only the top slice shows.
                    modifier = Modifier.width(cardWidth).height(cardHeight),
                )
            }
        }
    }
}

/** Process-wide, certificate- and hostname-validating client for public aerial video. */
private val aerialHttpClient: okhttp3.OkHttpClient by lazy {
    okhttp3.OkHttpClient.Builder()
        .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}

/**
 * Live video wallpaper behind the launcher, muted, aspect-filled, via ExoPlayer.
 * [loop] true replays the same clip (a user's own single video); false plays it
 * once then calls [onEnded] so aerials shuffle to the next. Releases the decoder
 * while the launcher is hidden and rebuilds it on return.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
internal fun VideoWallpaper(
    uri: String,
    nextUri: String? = null,
    speed: Float = 1f,
    loop: Boolean = true,
    coverBrush: Brush,
    glassActive: Boolean,
    coverArtwork: ImageBitmap? = null,
    playOnce: Boolean = false,
    muted: Boolean = true,
    subtitleLanguage: String? = null,
    useGpuGlass: Boolean = false,
    remoteCache: Boolean = false,
    useTextureSurface: Boolean = false,
    canStartPlayback: () -> Boolean = { true },
    onEnded: () -> Unit = {},
    onAdvanced: () -> Unit = {},
    onReady: (Long) -> Unit = {},
    onError: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val playerScope = rememberCoroutineScope()
    var firstFrameGen by remember { mutableIntStateOf(0) }
    var captions by remember(uri, subtitleLanguage) {
        mutableStateOf<List<androidx.media3.common.text.Cue>>(emptyList())
    }

    // The ExoPlayer — and its hardware video decoder, surface and buffers — is
    // kept while Home is still visible (STARTED), including system overlays that
    // only PAUSE it, and released once a full-screen app genuinely
    // hides Home (STOPPED).
    var player by remember { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    var prepareStartedAt by remember(player) { mutableStateOf(0L) }
    var awaitingFrameAt by remember(player) { mutableStateOf<Int?>(null) }
    var trailerRebuffering by remember(player) { mutableStateOf(false) }
    var useHlsTrailer by remember(uri, playOnce) {
        mutableStateOf(playOnce && android.net.Uri.parse(uri).lastPathSegment?.endsWith(".m3u8", ignoreCase = true) == true)
    }
    val latestCanStartPlayback by androidx.compose.runtime.rememberUpdatedState(canStartPlayback)
    val latestOnReady by androidx.compose.runtime.rememberUpdatedState(onReady)
    val latestOnError by androidx.compose.runtime.rememberUpdatedState(onError)
    val latestOnEnded by androidx.compose.runtime.rememberUpdatedState(onEnded)
    val latestOnAdvanced by androidx.compose.runtime.rememberUpdatedState(onAdvanced)
    val latestNextUri by androidx.compose.runtime.rememberUpdatedState(nextUri)
    val smbSource = !playOnce && isSmbWallpaper(uri)
    DisposableEffect(lifecycleOwner, loop, remoteCache, playOnce, muted, subtitleLanguage, smbSource) {
        fun build(): androidx.media3.exoplayer.ExoPlayer {
            val renderers = androidx.media3.exoplayer.DefaultRenderersFactory(context)
                .setEnableDecoderFallback(true) // fall back to SW decoder on odd clips
            // A failed certificate check falls back to the gradient; never bypass TLS validation.
            val http = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(aerialHttpClient)
            val dataSource: androidx.media3.datasource.DataSource.Factory =
                when {
                    smbSource -> SmbVideoDataSource.factory(context)
                    remoteCache -> AerialVideoCache.dataSourceFactory(http)
                    else -> androidx.media3.datasource.DefaultDataSource.Factory(context, http)
                }
            val sourceFactory = androidx.media3.exoplayer.source.DefaultMediaSourceFactory(dataSource)
            if (remoteCache) sourceFactory.setLoadErrorHandlingPolicy(AerialLoadErrorPolicy)
            return androidx.media3.exoplayer.ExoPlayer.Builder(context)
                .setRenderersFactory(renderers)
                .setMediaSourceFactory(sourceFactory)
                // A muted, non-interactive wallpaper never seeks, so the default
                // 50s buffer just pins ~25-30MB of RAM. Trim it — but keep >=15s
                // max so a slow TV network doesn't rebuffer visibly on the loop.
                .setLoadControl(
                    androidx.media3.exoplayer.DefaultLoadControl.Builder()
                        .setBufferDurationsMs(10_000, 15_000, 2_500, 5_000)
                        .setPrioritizeTimeOverSizeThresholds(true)
                        .build()
                )
                .build().apply {
                    repeatMode = if (loop) androidx.media3.common.Player.REPEAT_MODE_ONE
                        else androidx.media3.common.Player.REPEAT_MODE_OFF
                    if (playOnce) {
                        setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, !muted)
                        trackSelectionParameters = trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_AUDIO, muted)
                            .setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, subtitleLanguage == null)
                            .setPreferredTextLanguage(subtitleLanguage)
                            .build()
                    }
                    volume = if (muted) 0f else 1f
                    videoScalingMode =
                        androidx.media3.common.C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                    playWhenReady = true
                    setPlaybackSpeed(speed)
                }
        }
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START ->
                    // ON_START can arrive before Compose processes the dream exit.
                    if (player == null && latestCanStartPlayback()) player = build()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    player?.let { runCatching { it.release() } }
                    player = null
                }
                else -> {}
            }
        }
        // Already visible when we enter composition (first launch, config
        // change) → build now instead of waiting for the next ON_START.
        if (player == null && latestCanStartPlayback() &&
            lifecycleOwner.lifecycle.currentState
                .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        ) {
            player = build()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player?.let { runCatching { it.release() } }
            player = null
        }
    }

    val activePlayer = player
    val alpha = remember(activePlayer) { androidx.compose.animation.core.Animatable(0f) }
    val transitionVeil = remember(activePlayer) { androidx.compose.animation.core.Animatable(0f) }

    fun playbackFailed() {
        // Stop the watchdog for this attempt and uncover the gradient before the next clip.
        awaitingFrameAt = null
        trailerRebuffering = false
        playerScope.launch {
            transitionVeil.snapTo(0f)
            alpha.snapTo(0f)
        }
        latestOnError()
    }

    LaunchedEffect(activePlayer, speed) { activePlayer?.setPlaybackSpeed(speed) }

    DisposableEffect(activePlayer) {
        val p = activePlayer ?: return@DisposableEffect onDispose { }
        val listener = object : androidx.media3.common.Player.Listener {
            override fun onCues(cueGroup: androidx.media3.common.text.CueGroup) {
                if (subtitleLanguage != null) captions = cueGroup.cues
            }
            override fun onRenderedFirstFrame() {
                firstFrameGen++
                awaitingFrameAt = null
                latestOnReady(
                    if (prepareStartedAt == 0L) 0L
                    else (android.os.SystemClock.elapsedRealtime() - prepareStartedAt).coerceAtLeast(0L)
                )
                playerScope.launch {
                    transitionVeil.animateTo(0f, tween(650, easing = FastOutSlowInEasing))
                }
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (BetaDiagnostics.enabled) {
                    val name = when (state) {
                        androidx.media3.common.Player.STATE_IDLE -> "idle"
                        androidx.media3.common.Player.STATE_BUFFERING -> "buffering"
                        androidx.media3.common.Player.STATE_READY -> "ready"
                        androidx.media3.common.Player.STATE_ENDED -> "ended"
                        else -> state.toString()
                    }
                    BetaDiagnostics.event("Video state=$name trailer=$playOnce streamingWallpaper=$remoteCache")
                }
                trailerRebuffering = playOnce && firstFrameGen > 0 &&
                    state == androidx.media3.common.Player.STATE_BUFFERING
                // Fallback for a one-item queue or an exhausted source list.
                if (state == androidx.media3.common.Player.STATE_ENDED) {
                    latestOnEnded()
                    if (!playOnce && latestNextUri == null) {
                        p.seekToDefaultPosition()
                        p.prepare()
                        p.playWhenReady = true
                    }
                }
            }
            override fun onMediaItemTransition(
                mediaItem: androidx.media3.common.MediaItem?,
                reason: Int,
            ) {
                if (reason != androidx.media3.common.Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) return
                prepareStartedAt = android.os.SystemClock.elapsedRealtime()
                awaitingFrameAt = firstFrameGen
                latestOnAdvanced()
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                BetaDiagnostics.event("Video error=${error.errorCodeName} cause=${error.cause?.javaClass?.simpleName} " +
                    "trailer=$playOnce streamingWallpaper=$remoteCache")
                if (playOnce && !useHlsTrailer && firstFrameGen == 0 &&
                    error.cause is androidx.media3.exoplayer.source.UnrecognizedInputFormatException
                ) {
                    // A publisher can use an opaque URI for an HLS playlist.
                    // Retry it natively once when the progressive extractor rejects it.
                    useHlsTrailer = true
                    return
                }
                if (playOnce) {
                    android.util.Log.w("CouchyPreview", "Trailer playback failed: ${error.errorCodeName}")
                } else {
                    val activeUri = p.currentMediaItem?.localConfiguration?.uri ?: uri
                    android.util.Log.w("LiteTV", "wallpaper play error ${error.errorCodeName}: $activeUri")
                }
                playbackFailed()
            }
        }
        p.addListener(listener)
        onDispose { p.removeListener(listener) }
    }
    // Load (or reload, after a rebuild on return) the current clip. Keyed on the
    // player too, so coming back from the background re-prepares on the fresh one.
    LaunchedEffect(activePlayer, uri, nextUri, useHlsTrailer) {
        val p = activePlayer ?: return@LaunchedEffect
        val mimeType = if (useHlsTrailer) androidx.media3.common.MimeTypes.APPLICATION_M3U8 else null
        val currentItem = p.currentMediaItem?.localConfiguration
        if (currentItem?.uri?.toString() == uri && currentItem.mimeType == mimeType &&
            p.mediaItemCount > 0 && p.playerError == null
        ) {
            // The queued item is already playing. Keep its decoded frame, discard
            // playlist history, and append exactly one fresh successor.
            val currentIndex = p.currentMediaItemIndex
            if (currentIndex > 0) p.removeMediaItems(0, currentIndex)
            if (p.mediaItemCount > 1) p.removeMediaItems(1, p.mediaItemCount)
            nextUri?.let { p.addMediaItem(androidx.media3.common.MediaItem.fromUri(it)) }
            return@LaunchedEffect
        }
        // First load or a genuine source change: cover until a frame is decoded.
        if (!remoteCache && alpha.value > 0f) alpha.animateTo(0f, tween(450))
        awaitingFrameAt = firstFrameGen
        runCatching {
            val queue = buildList {
                add(androidx.media3.common.MediaItem.Builder().setUri(uri).setMimeType(mimeType).build())
                nextUri?.let { add(androidx.media3.common.MediaItem.fromUri(it)) }
            }
            p.setMediaItems(queue)
            prepareStartedAt = android.os.SystemClock.elapsedRealtime()
            p.prepare()
        }
    }
    LaunchedEffect(activePlayer, uri, awaitingFrameAt) {
        val expected = awaitingFrameAt ?: return@LaunchedEffect
        val p = activePlayer ?: return@LaunchedEffect
        // A restore may prepare while Home is behind the document picker. Start
        // the first-frame timeout only once Home can render, and rearm on resume.
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            if (firstFrameGen != expected) return@repeatOnLifecycle
            delay(20_000L)
            if (firstFrameGen == expected && awaitingFrameAt == expected) {
                if (playOnce) {
                    android.util.Log.w("CouchyPreview", "Trailer stalled before the first frame")
                } else {
                    android.util.Log.w("LiteTV", "wallpaper stalled (no frame in 20s), skipping: $uri")
                }
                playbackFailed()
            }
        }
    }
    LaunchedEffect(activePlayer, trailerRebuffering) {
        val p = activePlayer ?: return@LaunchedEffect
        if (!trailerRebuffering) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            delay(20_000L)
            if (p.playbackState == androidx.media3.common.Player.STATE_BUFFERING) {
                android.util.Log.w("CouchyPreview", "Trailer stalled during playback")
                playbackFailed()
            }
        }
    }
    // The successor is already queued. Near the cut, pass through a shallow
    // black veil and reveal the next decoded frame; the static preset never
    // appears between two playable aerials.
    LaunchedEffect(activePlayer, nextUri, loop) {
        val p = activePlayer ?: return@LaunchedEffect
        if (loop || nextUri == null) return@LaunchedEffect
        while (true) {
            val duration = p.duration
            val remaining = ((duration - p.currentPosition) / p.playbackParameters.speed).toLong()
            if (p.isPlaying && duration > 0L && remaining in 1L..1_150L && transitionVeil.value < 0.05f) {
                transitionVeil.animateTo(0.82f, tween(850, easing = FastOutSlowInEasing))
            }
            delay(180L)
        }
    }
    // The new clip's first frame is on screen → fade it in slowly.
    LaunchedEffect(firstFrameGen) {
        if (firstFrameGen > 0) {
            if (playOnce) alpha.snapTo(1f) else alpha.animateTo(1f, tween(1100))
        }
    }
    Box(Modifier.fillMaxSize()) {
        VideoGlassSurface(
            player = activePlayer,
            useFilter = useGpuGlass,
            filterActive = glassActive && firstFrameGen > 0,
            texture = useTextureSurface,
        )
        if (firstFrameGen > 0 && captions.isNotEmpty()) {
            TrailerCaptions(captions)
        }
        val cover = Modifier.fillMaxSize().graphicsLayer { this.alpha = 1f - alpha.value }
        if (coverArtwork == null) {
            Box(cover.background(coverBrush))
        } else {
            AppPreviewArtwork(coverArtwork, coverBrush, cover)
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = transitionVeil.value }
                .background(Color.Black)
        )
    }
}

/** Sober startup screen: dark backdrop + the launcher mark, nothing else. */
@Composable
private fun LoadingScreen() {
    Box(
        Modifier.fillMaxSize().background(Color(0xFF101216)),
        contentAlignment = Alignment.Center,
    ) {
        val transition = rememberInfiniteTransition(label = "load")
        val scale by transition.animateFloat(
            initialValue = 0.9f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(
                tween(950, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "pulse",
        )
        Image(
            painter = androidx.compose.ui.res.painterResource(com.conreo.couchytv.R.drawable.brand_loading),
            contentDescription = null,
            modifier = Modifier
                .size(200.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }
}

private fun decodeWallpaperPhoto(file: File, maxEdge: Int = 1280): Pair<ImageBitmap?, ImageBitmap?> {
    if (!file.isFile) return null to null
    val sharp = decodeDownsampled(file, maxEdge = maxEdge)?.also { it.prepareToDraw() }?.asImageBitmap()
    val blurred = if (sharp != null) decodeDownsampled(file, maxEdge = 96)
        ?.also { it.prepareToDraw() }?.asImageBitmap() else null
    return sharp to blurred
}

/** Downsamples a wallpaper according to its longest edge. */
private fun decodeDownsampled(file: File, maxEdge: Int): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val longest = maxOf(bounds.outWidth, bounds.outHeight)
    var sample = 1
    while (longest / sample / 2 >= maxEdge) sample *= 2
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
    }
    return BitmapFactory.decodeFile(file.absolutePath, opts)
}
