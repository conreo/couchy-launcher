package com.conreo.couchytv.data

import android.content.Context
import android.os.Build
import android.os.Environment
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.conreo.couchytv.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import androidx.compose.runtime.Immutable
import java.io.File

@Serializable
data class CategoryCfg(
    val id: String,
    val name: String,
    val iconName: String? = null,
    val iconEnabled: Boolean = false,
    val useDefaultName: Boolean = false,
) {
    val visibleIcon: String? get() = iconName.takeIf { iconEnabled }
}

@Immutable
@Serializable
data class LauncherConfig(
    val categories: List<CategoryCfg> = listOf(
        CategoryCfg("streaming", "Streaming"),
        CategoryCfg("games", "Games"),
        CategoryCfg("music", "Music"),
        CategoryCfg("apps", "Apps"),
    ),
    /** package -> section ids the user assigned (an app may be in several) */
    val sections: Map<String, Set<String>> = emptyMap(),
    /** category id -> explicit package order */
    val order: Map<String, List<String>> = emptyMap(),
    /** Package order for the ungrouped Dock layout. */
    val dockOrder: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    /** packages seen on the last scan — new installs are auto-added to the first section */
    val knownApps: Set<String> = emptySet(),
    val wallpaper: Int = 1, // Aurora
    val useCustomWallpaper: Boolean = false,
    val photoFiles: List<String> = emptyList(),
    val photoFolderUri: String = "",
    @SerialName("useTopShelf") // Preserve existing settings and backups.
    val appContentPreviewEnabled: Boolean = false,
    val appContentPreviewFullScreenDelaySeconds: Int = 0,
    val appContentPreviewTrailers: Boolean = false,
    val appContentPreviewMuted: Boolean = true,
    val appContentPreviewSubtitles: Boolean = false,
    val appContentPreviewSubtitleLanguage: String = "",
    val appContentPreviewFallback: Boolean = true,
    val appContentPreviewTmdbCredential: String = "",
    /** Original single-file selection, kept for older settings and backups. */
    val videoUri: String = "",
    val useVideoWallpaper: Boolean = false,
    val videoUris: List<String> = emptyList(),
    val videoFolderUri: String = "",
    val indexedVideoFiles: List<String> = emptyList(),
    val smbSetup: SmbSetup? = null,
    val homeAssistant: HomeAssistantConfig = HomeAssistantConfig(),
    val widgets: HomeWidgetConfig = HomeWidgetConfig(),
    /** built-in aerials source */
    val useBuiltinAerials: Boolean = false,
    /** which built-in collection (index into BuiltinAerials.SOURCES; 0 = all) */
    val builtinSource: Int = 0,
    val aerialQuality: Int = BuiltinAerials.QUALITY_1080P,
    /** video wallpaper playback speed: index into VIDEO_SPEEDS */
    val videoSpeed: Int = 3, // 1x
    val accent: Int = 0,
    /** App focus ring width from Small (0) through Large (2). */
    val focusRingWidth: Int = 0,
    val h24: Boolean = true,
    val showHidden: Boolean = false,
    val setupDone: Boolean = false,
    val recommendedAppsEnabled: Boolean = false,
    val recommendedAppsUrl: String = "",
    // ----- status bar -----
    val showStatusBar: Boolean = true,
    val showTvInputs: Boolean = false,
    /** package of the app the VPN icon opens; empty = system VPN settings */
    val vpnApp: String = "",
    val showVpnButton: Boolean = true,
    val showMoodButton: Boolean = false,
    val moodSelection: String = "",
    val moodMuted: Boolean = true,
    val moodSearchQuery: String = "",
    val remoteButtons: RemoteButtonSettings = RemoteButtonSettings(),
    /** wrap the status-bar icons in the same glass panel as dock mode */
    val statusBarGlass: Boolean = true,
    /** index into DATE_FORMATS; 0 = no date shown */
    val dateFormat: Int = 0,
    // ----- display options -----
    /** Display dimming area: 0 = top & bottom, 1 = top, 2 = bottom, 3 = full, 4 = off */
    val scrimMode: Int = 1, // Top
    val showCategoryNames: Boolean = true,
    val showAppLabels: Boolean = true,
    /** spacing step 0..4 (see GAP_SIZES) */
    val spacing: Int = 1, // Small
    /** Icon size step. The original widths use 0–4, and 5 adds one column to the compact size. */
    val iconScale: Int = 1, // Small
    /** icon/panel corner roundness step 0..4 (see CORNER_RADII) */
    val cornerRadius: Int = 3, // Large
    /** UI scale: 0 = Auto (compact high-DPI TVs), 1..5 = fixed (see UI_SCALES) */
    val uiScale: Int = 0, // Auto
    /** language code (e.g. "fr", "de"); empty = system default */
    val language: String = "",
    val updateChannel: UpdateChannel = UpdateChannel.Stable,
    /** 0 = carousel (fixed selection), 1 = grid, 2 = dock */
    val layout: Int = 2, // Dock
    val fixedDockShowsApps: Boolean = false,
    val fixedDockOverflowPercent: Int = DEFAULT_FIXED_DOCK_OVERFLOW_PERCENT,
    val glassStyle: Int = GLASS_STYLE_AUTOMATIC,
    val glassTintPercent: Int = DEFAULT_GLASS_TINT_PERCENT,
    // ----- weather -----
    val weatherEnabled: Boolean = false,
    // Keep legacy backups on their original location mode unless explicitly changed.
    /** 0 = GeoIP, 1 = manual lat/long, 2 = zip/postal code */
    val weatherLocationSource: Int = 1,
    val weatherGeoJsEnabled: Boolean = false,
    val weatherLat: Double = 0.0,
    val weatherLon: Double = 0.0,
    val weatherCityLabel: String = "",
    val weatherZip: String = "",
    /** 2-letter country code for zip lookup */
    val weatherCountry: String = "",
    /** 0 = Celsius, 1 = Fahrenheit */
    val weatherUnit: Int = 0,
    /** 0 = icon only, 1 = icon + temperature, 2 = icon + low/high */
    val weatherDisplay: Int = 1,
    /** 0 = open Settings, 1 = forecast dialog, 2 = open weatherApp */
    val weatherClickAction: Int = WEATHER_CLICK_FORECAST,
    val weatherForecastView: Int = WEATHER_FORECAST_BOTH,
    val weatherForecastIconStyle: Int = WEATHER_ICONS_MONOCHROME,
    /** package opened when weatherClickAction = 2 (open app) */
    val weatherApp: String = "",
    // ----- app reskinning -----
    /** package -> custom label */
    val labelOverrides: Map<String, String> = emptyMap(),
    /** package of the selected icon-pack app; empty = none */
    val iconPackPkg: String = "",
)

private val installSections = listOf(
    CategoryCfg("streaming", "Streaming", "movie", iconEnabled = true, useDefaultName = true) to R.string.cat_streaming,
    CategoryCfg("games", "Games", "videogame-asset", iconEnabled = true, useDefaultName = true) to R.string.cat_games,
    CategoryCfg("music", "Music", "music-note", iconEnabled = true, useDefaultName = true) to R.string.cat_music,
    CategoryCfg("apps", "Apps", "apps", iconEnabled = true, useDefaultName = true) to R.string.cat_apps,
    CategoryCfg("settings", "Settings", "settings", iconEnabled = true, useDefaultName = true) to R.string.settings_title,
)

internal fun LauncherConfig.withLocalizedSectionNames(labelFor: (Int) -> String): LauncherConfig =
    copy(categories = categories.map { section ->
        val title = installSections.firstOrNull { (default, _) -> default.id == section.id }?.second
        if (section.useDefaultName && title != null) section.copy(name = labelFor(title)) else section
    })

// Keep serialization defaults stable so saved settings and legacy backups decode as before.
internal fun newInstallDefaults() = LauncherConfig(
    categories = installSections.map { it.first },
    layout = LAYOUT_FIXED_DOCK,
    fixedDockOverflowPercent = 20,
    focusRingWidth = 1, // Medium
    showAppLabels = true,
    glassTintPercent = 20,
    accent = 13, // Teal
    appContentPreviewEnabled = true,
    appContentPreviewFullScreenDelaySeconds = 30,
    useBuiltinAerials = true,
    h24 = false,
    showVpnButton = false,
    showMoodButton = true,
    dateFormat = 2,
    weatherEnabled = true,
    weatherLocationSource = WEATHER_SRC_GEOIP,
    weatherGeoJsEnabled = true,
    weatherForecastIconStyle = WEATHER_ICONS_ANIMATED,
)

// A rerun resets the choices offered by the wizard while preserving credentials and unrelated settings.
internal fun LauncherConfig.withWizardDefaults(): LauncherConfig {
    val defaults = newInstallDefaults()
    return copy(
        categories = defaults.categories, sections = defaults.sections, order = defaults.order,
        dockOrder = defaults.dockOrder, layout = defaults.layout, iconScale = defaults.iconScale,
        fixedDockShowsApps = defaults.fixedDockShowsApps,
        fixedDockOverflowPercent = defaults.fixedDockOverflowPercent,
        showAppLabels = defaults.showAppLabels, wallpaper = defaults.wallpaper,
        useBuiltinAerials = defaults.useBuiltinAerials, useCustomWallpaper = false,
        useVideoWallpaper = false, aerialQuality = defaults.aerialQuality, accent = defaults.accent,
        scrimMode = defaults.scrimMode, glassStyle = defaults.glassStyle,
        glassTintPercent = defaults.glassTintPercent, spacing = defaults.spacing,
        focusRingWidth = defaults.focusRingWidth, cornerRadius = defaults.cornerRadius,
        uiScale = defaults.uiScale, showCategoryNames = defaults.showCategoryNames,
        h24 = defaults.h24, showStatusBar = defaults.showStatusBar,
        statusBarGlass = defaults.statusBarGlass, dateFormat = defaults.dateFormat,
        showTvInputs = defaults.showTvInputs, showVpnButton = defaults.showVpnButton, vpnApp = defaults.vpnApp,
        weatherEnabled = defaults.weatherEnabled, weatherLocationSource = defaults.weatherLocationSource,
        weatherGeoJsEnabled = defaults.weatherGeoJsEnabled, weatherDisplay = defaults.weatherDisplay,
        weatherClickAction = defaults.weatherClickAction, weatherForecastView = defaults.weatherForecastView,
        weatherForecastIconStyle = defaults.weatherForecastIconStyle,
        showMoodButton = defaults.showMoodButton, moodSelection = defaults.moodSelection, moodMuted = defaults.moodMuted,
        moodSearchQuery = defaults.moodSearchQuery,
        appContentPreviewEnabled = defaults.appContentPreviewEnabled,
        appContentPreviewFullScreenDelaySeconds = defaults.appContentPreviewFullScreenDelaySeconds,
        appContentPreviewTrailers = defaults.appContentPreviewTrailers,
        appContentPreviewMuted = defaults.appContentPreviewMuted,
        appContentPreviewSubtitles = defaults.appContentPreviewSubtitles,
        appContentPreviewSubtitleLanguage = defaults.appContentPreviewSubtitleLanguage,
        appContentPreviewFallback = defaults.appContentPreviewFallback,
        homeAssistant = homeAssistant.copy(enabled = false), widgets = defaults.widgets,
    )
}

internal fun LauncherConfig.reconcileInstalledApps(installed: Set<String>): LauncherConfig {
    if (knownApps.isEmpty()) return copy(knownApps = installed)
    if (knownApps == installed) return this
    // Backups retain placement for apps that have not been installed on this TV yet.
    val ordered = order.values.flatten().toSet()
    val unplaced = installed - knownApps - sections.keys - ordered
    val firstSection = categories.first().id
    return copy(
        knownApps = installed,
        sections = sections + unplaced.associateWith { setOf(firstSection) },
    )
}

internal const val ICON_SCALE_EXTRA_SMALL = 5

internal const val DIMMING_OFF = 4

internal val APP_PREVIEW_FULL_SCREEN_DELAYS = listOf(0, 2, 5, 10, 30)

internal fun appPreviewFullScreenDelayIndex(seconds: Int): Int =
    APP_PREVIEW_FULL_SCREEN_DELAYS.indexOf(seconds).coerceAtLeast(0)

const val LAYOUT_CAROUSEL = 0
const val LAYOUT_GRID = 1
const val LAYOUT_DOCK = 2
const val LAYOUT_FIXED_DOCK = 3

internal const val DEFAULT_FIXED_DOCK_OVERFLOW_PERCENT = 10
internal val FIXED_DOCK_OVERFLOW_LEVELS = listOf(DEFAULT_FIXED_DOCK_OVERFLOW_PERCENT, 20, 30, 50, 100)

internal fun fixedDockOverflowIndex(percent: Int): Int =
    FIXED_DOCK_OVERFLOW_LEVELS.indexOf(percent).coerceAtLeast(0)

internal fun Int.isDockLayout(): Boolean = this == LAYOUT_DOCK || this == LAYOUT_FIXED_DOCK

const val GLASS_STYLE_AUTOMATIC = -1
const val GLASS_STYLE_LIQUID = 0
const val GLASS_STYLE_TRANSPARENT = 1

internal const val GLASS_TINT_STEP_PERCENT = 10
internal const val DEFAULT_GLASS_TINT_PERCENT = 10
internal const val GLASS_TINT_STEPS = 100 / GLASS_TINT_STEP_PERCENT + 1

internal fun glassTintStep(percent: Int): Int =
    (percent.coerceIn(0, 100) + GLASS_TINT_STEP_PERCENT / 2) / GLASS_TINT_STEP_PERCENT

internal fun glassTintAlpha(percent: Int): Float =
    glassTintStep(percent) * GLASS_TINT_STEP_PERCENT / 100f

internal fun resolveGlassStyle(savedStyle: Int, sdk: Int = Build.VERSION.SDK_INT): Int =
    when (savedStyle) {
        GLASS_STYLE_LIQUID, GLASS_STYLE_TRANSPARENT -> savedStyle
        else -> if (sdk >= Build.VERSION_CODES.TIRAMISU) GLASS_STYLE_LIQUID else GLASS_STYLE_TRANSPARENT
    }

/** Status bar date formats (SimpleDateFormat patterns); index 0 = off. */
val DATE_FORMATS = listOf("", "EEE d", "EEE d MMM", "d MMM yyyy", "dd/MM", "MM/dd", "yyyy-MM-dd")

const val WEATHER_SRC_GEOIP = 0
const val WEATHER_SRC_LATLONG = 1
const val WEATHER_SRC_ZIP = 2
const val WEATHER_DISPLAY_ICON = 0
const val WEATHER_DISPLAY_TEMP = 1
const val WEATHER_DISPLAY_LOWHIGH = 2
const val WEATHER_CLICK_SETTINGS = 0
const val WEATHER_FORECAST_BOTH = 0
const val WEATHER_FORECAST_HOURLY = 1
const val WEATHER_FORECAST_DAILY = 2
const val WEATHER_ICONS_MONOCHROME = 0
const val WEATHER_ICONS_COLOR = 1
const val WEATHER_ICONS_ANIMATED = 2
const val WEATHER_CLICK_FORECAST = 1
const val WEATHER_CLICK_APP = 2

/** Representative flags for the language picker. The system option has no fixed country. */
internal val LANGUAGE_REGIONS = linkedMapOf(
    "" to "",
    "en" to "US",
    "zh" to "CN", "es" to "ES", "ja" to "JP", "de" to "DE", "fr" to "FR",
    "pt" to "BR", "ru" to "RU", "ko" to "KR", "ar" to "SA", "it" to "IT",
    "tr" to "TR", "pl" to "PL", "nl" to "NL", "hi" to "IN", "th" to "TH",
    "in" to "ID", "vi" to "VN", "he" to "IL",
    "bn" to "BD", "ur" to "PK", "ta" to "IN", "te" to "IN", "fil" to "PH",
    "ms" to "MY", "fa" to "IR", "uk" to "UA", "mr" to "IN", "el" to "GR",
    "ro" to "RO", "cs" to "CZ", "pa-Guru" to "IN", "gu" to "IN", "kn" to "IN",
    "ml" to "IN", "sv" to "SE", "hu" to "HU", "sw" to "TZ", "my" to "MM",
    "km" to "KH", "fi" to "FI", "da" to "DK", "nb" to "NO", "or" to "IN",
    "sk" to "SK", "bg" to "BG", "sr-Cyrl" to "RS", "hr" to "HR", "ne" to "NP",
    "kk" to "KZ", "uz-Latn" to "UZ", "si" to "LK", "am" to "ET", "az-Latn" to "AZ",
    "lt" to "LT", "sq" to "AL", "et" to "EE", "lv" to "LV", "sl" to "SI",
    "ca" to "ES", "ka" to "GE", "hy" to "AM", "bs-Latn" to "BA", "mn-Cyrl" to "MN",
    "lo" to "LA", "ha-Latn" to "NG", "af" to "ZA", "ps" to "AF", "yo" to "NG",
    "mk" to "MK", "mt" to "MT", "so" to "SO",
)
val LANGUAGES = LANGUAGE_REGIONS.keys.toList()

private val Context.dataStore by preferencesDataStore(name = "launcher")
private val KEY_CONFIG = stringPreferencesKey("config")
private val KEY_INITIAL_WEATHER_UNIT_PENDING = booleanPreferencesKey("initial_weather_unit_pending")
private val KEY_INITIAL_WEATHER_LOCATION_PENDING = booleanPreferencesKey("initial_weather_location_pending")
private val KEY_RESTORE_REVISION = longPreferencesKey("restore_revision")
private val KEY_PENDING_RESTORE_PERMISSION_REVIEW = longPreferencesKey("pending_restore_permission_review")

internal data class StoredConfig(
    val config: LauncherConfig,
    val restoreRevision: Long,
    val useInitialIpLocation: Boolean,
    val pendingRestorePermissionReview: Long?,
)
private val json = Json { ignoreUnknownKeys = true }

class ConfigStore(private val context: Context) {

    internal val storedConfig: Flow<StoredConfig> = context.dataStore.data.map { prefs ->
        StoredConfig(
            decodeConfig(prefs[KEY_CONFIG]),
            prefs[KEY_RESTORE_REVISION] ?: 0L,
            prefs[KEY_INITIAL_WEATHER_LOCATION_PENDING] == true,
            prefs[KEY_PENDING_RESTORE_PERMISSION_REVIEW],
        )
    }

    val flow: Flow<LauncherConfig> = storedConfig.map { it.config }

    private fun decodeConfig(saved: String?): LauncherConfig {
        val config = saved?.let {
            runCatching { json.decodeFromString<LauncherConfig>(it) }.getOrNull()
        } ?: newInstallDefaults()
        return config.withUnifiedSceneWidgets().withLocalizedSectionNames(context::getString)
    }

    /** Record initial defaults without waiting for the network or changing an existing installation. */
    internal suspend fun prepareFirstLaunch(): Boolean {
        val existing = context.dataStore.data.first()
        if (existing[KEY_CONFIG] != null) return existing[KEY_INITIAL_WEATHER_UNIT_PENDING] == true
        val prepared = context.dataStore.edit { prefs ->
            if (prefs[KEY_CONFIG] == null) {
                prefs[KEY_CONFIG] = json.encodeToString(decodeConfig(null))
                prefs[KEY_INITIAL_WEATHER_UNIT_PENDING] = true
                prefs[KEY_INITIAL_WEATHER_LOCATION_PENDING] = true
            }
        }
        return prepared[KEY_INITIAL_WEATHER_UNIT_PENDING] == true
    }

    internal suspend fun finishInitialWeatherUnit() {
        val unit = withContext(Dispatchers.IO) { WeatherRepository.initialWeatherUnit() }
        context.dataStore.edit { prefs ->
            if (prefs.remove(KEY_INITIAL_WEATHER_UNIT_PENDING) == true) {
                val current = decodeConfig(prefs[KEY_CONFIG])
                prefs[KEY_CONFIG] = json.encodeToString(current.copy(weatherUnit = unit))
            }
        }
    }

    suspend fun update(transform: (LauncherConfig) -> LauncherConfig) {
        var changed = emptyList<String>()
        context.dataStore.edit { prefs ->
            val current = decodeConfig(prefs[KEY_CONFIG])
            val updated = transform(current)
            if (updated.weatherUnit != current.weatherUnit) prefs.remove(KEY_INITIAL_WEATHER_UNIT_PENDING)
            val encoded = json.encodeToString(updated)
            prefs[KEY_CONFIG] = encoded
            if (BetaDiagnostics.enabled && updated != current) {
                val before = json.encodeToJsonElement(LauncherConfig.serializer(), current).jsonObject
                val after = json.parseToJsonElement(encoded).jsonObject
                changed = (before.keys + after.keys).filter { before[it] != after[it] }
            }
        }
        if (changed.isNotEmpty()) BetaDiagnostics.event("Settings saved fields=${changed.joinToString()}")
    }

    internal suspend fun saveSetupWeather(unitSelected: Boolean, update: (LauncherConfig) -> LauncherConfig) {
        context.dataStore.edit { prefs ->
            val current = decodeConfig(prefs[KEY_CONFIG])
            prefs[KEY_CONFIG] = json.encodeToString(update(current))
            prefs.remove(KEY_INITIAL_WEATHER_LOCATION_PENDING)
            if (unitSelected) prefs.remove(KEY_INITIAL_WEATHER_UNIT_PENDING)
        }
    }

    suspend fun snapshot(): LauncherConfig = flow.first()

    internal suspend fun portableBackup(): BackupDocument = withContext(Dispatchers.IO) {
        val config = flow.first()
        val setup = config.smbSetup
        val profile = SmbProfiles.matching(context, setup)
        BetaDiagnostics.event("Backup SMB setup present=${setup != null} password included=${profile != null}")
        val home = config.homeAssistant
        val portableHome = if (home.wasPaired == null && home.server.isNotEmpty()) {
            val hasCredentials = homeAssistantUrl(home.server)?.let { server ->
                runCatching { HomeAssistantCredentials.read(context, server) }.getOrNull() != null
            } == true
            home.copy(wasPaired = hasCredentials || config.restoredHomeAssistantServer() != null)
        } else home
        BackupDocument(config.copy(homeAssistant = portableHome), profile?.password)
    }

    /** Apply portable settings while keeping destination scan state. */
    internal suspend fun restore(backup: BackupDocument, completeSetup: Boolean = true) = BetaDiagnostics.operation("Backup apply") {
        val loaded = backup.config
        val profile = backup.smbPassword?.let { password ->
            val setup = requireNotNull(loaded.smbSetup)
            withContext(Dispatchers.IO) {
                val candidate = SmbProfile(setup, password, verified = false)
                if (!setup.isValid()) return@withContext candidate
                try {
                    SmbConnection(candidate).use { it.validate() }
                    SmbProfile(setup, password, verified = true)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    BetaDiagnostics.failure("Restored SMB validation", error)
                    candidate
                }
            }
        }
        context.dataStore.edit { prefs ->
            val current = decodeConfig(prefs[KEY_CONFIG])
            if (profile != null) withContext(Dispatchers.IO) { SmbProfiles.save(context, profile) }
            prefs[KEY_CONFIG] = json.encodeToString(loaded.copy(knownApps = current.knownApps, setupDone = current.setupDone || completeSetup))
            prefs.remove(KEY_INITIAL_WEATHER_UNIT_PENDING)
            prefs.remove(KEY_INITIAL_WEATHER_LOCATION_PENDING)
            // A restore must refresh runtime state even when the settings are identical.
            val revision = (prefs[KEY_RESTORE_REVISION] ?: 0L) + 1L
            prefs[KEY_RESTORE_REVISION] = revision
            prefs[KEY_PENDING_RESTORE_PERMISSION_REVIEW] = revision
        }
        BetaDiagnostics.event("Restore SMB setup present=${loaded.smbSetup != null} " +
            "password restored=${profile != null} connection verified=${profile?.verified == true}")
        Unit
    }

    internal suspend fun finishRestorePermissionReview(revision: Long) {
        context.dataStore.edit { prefs ->
            if (prefs[KEY_PENDING_RESTORE_PERMISSION_REVIEW] == revision) {
                prefs.remove(KEY_PENDING_RESTORE_PERMISSION_REVIEW)
            }
        }
    }

    /** Same JSON the settings Save locally button writes. */
    suspend fun exportTo(file: File) = BetaDiagnostics.operation("Local backup save") {
        val backup = portableBackup()
        withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            val bytes = ConfigBackup.encode(backup).toByteArray(Charsets.UTF_8)
            val target = android.util.AtomicFile(file)
            val output = target.startWrite()
            try { output.write(bytes); target.finishWrite(output) }
            catch (error: Exception) { target.failWrite(output); throw error }
            check(target.openRead().use { it.readBytes().contentEquals(bytes) })
        }
    }

    /**
     * Replace stored settings from a backup. Keeps this device's [LauncherConfig.knownApps]
     * and marks setup done, matching the in-app Load path.
     */
    suspend fun importFrom(file: File): Boolean {
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                file.inputStream().use(ConfigBackup::readDocument)
            }.getOrNull()
        } ?: return false
        restore(loaded)
        BetaDiagnostics.event("Local backup import completed")
        return true
    }

    companion object {
        const val LOCAL_FILE = "CouchyBackup.json"

        fun defaultLocalFile(): File {
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            return File(dir, LOCAL_FILE)
        }
    }
}
