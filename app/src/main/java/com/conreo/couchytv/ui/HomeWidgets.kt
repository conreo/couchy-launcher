package com.conreo.couchytv.ui

import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.conreo.couchytv.Actions
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.HomeAssistant
import com.conreo.couchytv.data.HomeAssistantAuthException
import com.conreo.couchytv.data.HomeEntity
import com.conreo.couchytv.data.HomeWidgetConfig
import com.conreo.couchytv.data.MAX_WIDGET_COLUMNS
import com.conreo.couchytv.data.MAX_WIDGET_ROWS
import com.conreo.couchytv.data.NetStatus
import com.conreo.couchytv.data.READ_TV_LISTINGS
import com.conreo.couchytv.data.SmbProfiles
import com.conreo.couchytv.data.SmbSetup
import com.conreo.couchytv.data.TopShelf
import com.conreo.couchytv.data.VPN_WIDGET_SYSTEM
import com.conreo.couchytv.data.WIDGET_HEIGHTS_DP
import com.conreo.couchytv.data.WallpaperThumbnails
import com.conreo.couchytv.data.WeatherData
import com.conreo.couchytv.data.WeatherIconKind
import com.conreo.couchytv.data.WidgetBackground
import com.conreo.couchytv.data.WidgetKind
import com.conreo.couchytv.data.WidgetScene
import com.conreo.couchytv.data.WidgetSpec
import com.conreo.couchytv.data.WidgetTextSize
import com.conreo.couchytv.data.isSmbWallpaper
import com.conreo.couchytv.data.vpnPackage
import com.conreo.couchytv.data.wallpaperPhotoFolderSources
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.text.NumberFormat
import kotlin.math.roundToInt

internal val WidgetKind.label: Int
    get() = when (this) {
        WidgetKind.WeatherNow -> R.string.widget_weather_now
        WidgetKind.WeatherHourly -> R.string.widget_weather_hourly
        WidgetKind.WeatherDaily -> R.string.widget_weather_daily
        WidgetKind.Network -> R.string.cd_network
        WidgetKind.TopShelf -> R.string.app_content_preview
        WidgetKind.SmartHome -> R.string.smart_home
        WidgetKind.Photos -> R.string.widget_photos
        WidgetKind.Vpn -> R.string.cd_vpn
        WidgetKind.HomeScene -> R.string.widget_home_scene
    }

private val WidgetKind.icon: ImageVector
    get() = when (this) {
        WidgetKind.WeatherNow, WidgetKind.WeatherHourly, WidgetKind.WeatherDaily -> AppIcons.WeatherPartlyCloudy
        WidgetKind.Network -> AppIcons.Wifi
        WidgetKind.TopShelf -> AppIcons.ContentPreview
        WidgetKind.SmartHome -> AppIcons.Home
        WidgetKind.Photos -> AppIcons.Image
        WidgetKind.Vpn -> AppIcons.Vpn
        WidgetKind.HomeScene -> AppIcons.Bolt
    }

@Composable
internal fun WidgetsSettings(
    config: HomeWidgetConfig,
    apps: List<AppEntry>,
    store: ConfigStore,
    statusBarVpnApp: String,
    homeAssistant: HomeAssistant?,
    onOpenSmartHomeSettings: () -> Unit,
    onPickPhotoFolder: (Int) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var librarySlot by remember { mutableStateOf<Int?>(null) }
    var configurationKind by remember { mutableStateOf<WidgetKind?>(null) }
    var returnSlot by remember { mutableStateOf<Int?>(null) }
    var libraryFocus by remember { mutableStateOf(WidgetKind.WeatherNow) }
    fun update(transform: (HomeWidgetConfig) -> HomeWidgetConfig) {
        scope.launch { store.update { it.copy(widgets = transform(it.widgets)) } }
    }
    fun setSlot(slot: Int, spec: WidgetSpec?) {
        update { current ->
            current.copy(slots = if (spec == null) current.slots - slot else current.slots + (slot to spec))
        }
    }
    BackHandler(enabled = librarySlot != null) {
        if (configurationKind != null) configurationKind = null else librarySlot = null
    }
    var canReadListings by remember { mutableStateOf(TopShelf.hasPermission(context)) }
    val listings = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canReadListings = granted
    }
    val slot = librarySlot
    if (slot != null && configurationKind == WidgetKind.Vpn) {
        Column(Modifier.fillMaxSize().padding(SettingsPageInset)) {
            SettingsTitle(stringResource(R.string.vpn_dialog_title))
            val choice = config.slots[slot]?.takeIf { it.kind == WidgetKind.Vpn }?.vpnPackage(statusBarVpnApp).orEmpty()
            VpnDestinationList(apps, choice) { destination ->
                setSlot(slot, WidgetSpec(WidgetKind.Vpn, destination.ifEmpty { VPN_WIDGET_SYSTEM }))
                configurationKind = null
                librarySlot = null
            }
        }
        return
    }
    if (slot != null && configurationKind == WidgetKind.HomeScene) {
        SceneWidgetPicker(homeAssistant, onOpenSmartHomeSettings) { scene ->
            setSlot(slot, WidgetSpec(WidgetKind.HomeScene, scene = scene))
            configurationKind = null
            librarySlot = null
        }
        return
    }
    if (slot != null && configurationKind == WidgetKind.TopShelf) {
        val supportedApps by produceState<List<AppEntry>?>(null, apps, canReadListings) {
            value = null
            if (canReadListings) {
                value = withContext(Dispatchers.IO) { apps.filter { TopShelf.hasPreview(context, it.pkg) } }
            }
        }
        Column(
            Modifier.fillMaxSize().padding(SettingsPageInset),
            verticalArrangement = Arrangement.spacedBy(SettingsRowGap),
        ) {
            SettingsTitle(stringResource(R.string.widget_pick_app))
            val candidates = supportedApps
            if (!canReadListings) {
                SettingsItem(
                    modifier = Modifier.focusRequester(initialFocus()),
                    onClick = { listings.launch(READ_TV_LISTINGS) },
                    headlineContent = { Text(stringResource(R.string.restore_permission_tv_listings)) },
                    supportingContent = { Text(stringResource(R.string.app_content_preview_need_permission)) },
                    leadingContent = { Icon(AppIcons.ContentPreview, null) },
                )
            } else if (candidates.isNullOrEmpty()) {
                Text(stringResource(if (candidates == null) R.string.smart_home_loading else R.string.widget_preview_apps_empty))
                if (candidates != null) {
                    SettingsItem(
                        modifier = Modifier.focusRequester(initialFocus()),
                        onClick = { configurationKind = null },
                        headlineContent = { Text(stringResource(R.string.back)) },
                        leadingContent = { Icon(AppIcons.Back, null) },
                    )
                }
            } else {
                val focus = initialFocus()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                    items(candidates, key = { it.pkg }) { app ->
                        SettingsItem(
                            modifier = if (candidates.first() == app) Modifier.focusRequester(focus) else Modifier,
                            onClick = {
                                setSlot(slot, WidgetSpec(WidgetKind.TopShelf, app.pkg))
                                configurationKind = null
                                librarySlot = null
                            },
                            headlineContent = { Text(app.label) },
                            leadingContent = { Icon(AppIcons.ContentPreview, null) },
                        )
                    }
                }
            }
        }
        return
    }

    if (slot != null) {
        SettingsPage {
            SettingsTitle(stringResource(R.string.widget_library))
            val focus = initialFocus()
            val current = config.slots[slot]
            for (kind in WidgetKind.entries) {
                SettingsItem(
                    modifier = if (kind == libraryFocus) Modifier.focusRequester(focus) else Modifier,
                    onClick = {
                        libraryFocus = kind
                        when (kind) {
                            WidgetKind.TopShelf -> {
                                canReadListings = TopShelf.hasPermission(context)
                                configurationKind = WidgetKind.TopShelf
                                if (!canReadListings) listings.launch(READ_TV_LISTINGS)
                            }
                            WidgetKind.Photos -> {
                                librarySlot = null
                                onPickPhotoFolder(slot)
                            }
                            WidgetKind.Vpn, WidgetKind.HomeScene -> configurationKind = kind
                            else -> {
                                setSlot(slot, WidgetSpec(kind))
                                librarySlot = null
                            }
                        }
                    },
                    headlineContent = { Text(stringResource(kind.label)) },
                    leadingContent = { Icon(kind.icon, null) },
                    trailingContent = if (current?.kind == kind) ({ CheckMark(checked = true) }) else null,
                )
            }
            if (current != null) {
                SettingsItem(
                    onClick = {
                        setSlot(slot, null)
                        librarySlot = null
                    },
                    headlineContent = { Text(stringResource(R.string.widget_remove)) },
                    leadingContent = { Icon(AppIcons.Delete, null) },
                )
            }
        }
        return
    }

    SettingsPage {
        SettingsTitle(stringResource(R.string.widgets))
        val focus = initialFocus()
        SelectorRow(
            modifier = if (returnSlot == null) Modifier.focusRequester(focus) else Modifier,
            label = stringResource(R.string.widget_rows), value = config.rowCount.toString(),
            steps = MAX_WIDGET_ROWS, current = config.rowCount - 1,
            onSelect = { value -> update { it.copy(rows = value + 1) } },
        )
        SelectorRow(
            label = stringResource(R.string.widget_columns), value = config.columnCount.toString(),
            steps = MAX_WIDGET_COLUMNS, current = config.columnCount - 1,
            onSelect = { value -> update { it.copy(columns = value + 1) } },
        )
        val heightLabels = listOf(R.string.size_s, R.string.size_medium, R.string.size_l)
        SelectorRow(
            label = stringResource(R.string.widget_height), value = stringResource(heightLabels[config.heightIndex]),
            steps = WIDGET_HEIGHTS_DP.size, current = config.heightIndex,
            onSelect = { value -> update { it.copy(height = value) } },
        )
        SelectorRow(
            label = stringResource(R.string.widget_dock_position),
            value = stringResource(if (config.belowTray) R.string.widget_below_tray else R.string.widget_above_dock),
            steps = 2, current = if (config.belowTray) 1 else 0,
            onSelect = { value -> update { it.copy(belowTray = value == 1) } },
        )
        val backgroundLabels = listOf(R.string.widget_display_setting, R.string.glass_liquid, R.string.glass_transparent)
        SelectorRow(
            label = stringResource(R.string.glass_style),
            value = stringResource(backgroundLabels[config.background.ordinal]),
            steps = backgroundLabels.size,
            current = config.background.ordinal,
            onSelect = { index -> update { it.copy(background = WidgetBackground.entries[index]) } },
        )
        if (config.background == WidgetBackground.Transparent) {
            GlassTintSelector(config.glassTintPercent) { percent ->
                update { it.copy(glassTintPercent = percent) }
            }
        }
        val colors = widgetTextColors
        val colorIndex = config.textColor.takeIf { it in colors.indices } ?: 0
        SelectorRow(
            label = stringResource(R.string.widget_text_color),
            value = stringResource(colors[colorIndex].label),
            steps = colors.size, current = colorIndex, swatch = colors[colorIndex].color,
            onSelect = { index -> update { it.copy(textColor = index) } },
        )
        val sizeLabels = listOf(R.string.size_s, R.string.size_medium, R.string.size_l)
        SelectorRow(
            label = stringResource(R.string.widget_text_size),
            value = stringResource(sizeLabels[config.textSize.ordinal]),
            steps = sizeLabels.size, current = config.textSize.ordinal,
            onSelect = { index -> update { it.copy(textSize = WidgetTextSize.entries[index]) } },
        )
        SettingsSectionLabel(stringResource(R.string.widgets))
        for (row in 0 until config.rowCount) {
            for (column in 0 until config.columnCount) {
                val slot = config.slot(row, column)
                val pin = config.slots[slot]
                SettingsItem(
                    modifier = if (slot == returnSlot) Modifier.focusRequester(focus) else Modifier,
                    onClick = {
                        returnSlot = slot
                        libraryFocus = pin?.kind ?: WidgetKind.WeatherNow
                        librarySlot = slot
                    },
                    headlineContent = { Text(stringResource(R.string.widget_slot, row + 1, column + 1)) },
                    supportingContent = {
                        val app = pin?.takeIf { it.kind == WidgetKind.TopShelf }?.let { spec ->
                            apps.firstOrNull { it.pkg == spec.target }?.label
                        }
                        Text(pin?.scene?.name ?: app ?: stringResource(pin?.kind?.label ?: R.string.widget_empty))
                    },
                    leadingContent = { Icon(pin?.kind?.icon ?: AppIcons.Add, null) },
                )
            }
        }
    }
}

@Composable
private fun SceneWidgetPicker(
    homeAssistant: HomeAssistant?,
    onOpenSmartHomeSettings: () -> Unit,
    onSelect: (WidgetScene) -> Unit,
) {
    var attempt by remember { mutableStateOf(0) }
    val result by produceState<Result<List<HomeEntity>>?>(null, homeAssistant, attempt) {
        value = null
        if (homeAssistant != null) {
            value = try {
                Result.success(homeAssistant.entities().filter { it.domain == "scene" && it.available })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Result.failure(error)
            }
        }
    }
    Column(
        Modifier.fillMaxSize().padding(SettingsPageInset),
        verticalArrangement = Arrangement.spacedBy(SettingsRowGap),
    ) {
        SettingsTitle(stringResource(R.string.widget_choose_scene))
        val scenes = result?.getOrNull()
        val error = result?.exceptionOrNull()
        when {
            homeAssistant == null || error is HomeAssistantAuthException -> {
                SettingsItem(
                    modifier = Modifier.focusRequester(initialFocus()),
                    onClick = onOpenSmartHomeSettings,
                    headlineContent = { Text(stringResource(R.string.smart_home)) },
                    supportingContent = {
                        Text(stringResource(if (error == null) R.string.widget_scene_connect else R.string.smart_home_auth_expired))
                    },
                    leadingContent = { Icon(AppIcons.Home, null) },
                )
            }
            error != null || scenes?.isEmpty() == true -> {
                SettingsItem(
                    modifier = Modifier.focusRequester(initialFocus()),
                    onClick = { attempt++ },
                    headlineContent = { Text(stringResource(R.string.smb_retry)) },
                    supportingContent = {
                        Text(stringResource(if (error == null) R.string.widget_no_scenes else R.string.smart_home_unavailable))
                    },
                )
            }
            scenes == null -> Text(stringResource(R.string.smart_home_loading))
            else -> {
                val focus = initialFocus()
                LazyColumn(verticalArrangement = Arrangement.spacedBy(SettingsRowGap)) {
                    items(scenes, key = { it.id }) { scene ->
                        SettingsItem(
                            modifier = if (scene == scenes.first()) Modifier.focusRequester(focus) else Modifier,
                            onClick = { onSelect(WidgetScene(scene.id, scene.name, homeAssistant.server.toString())) },
                            headlineContent = { Text(scene.name) },
                            leadingContent = { Icon(AppIcons.Bolt, null) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeWidgets(
    config: HomeWidgetConfig,
    maxHeight: Dp,
    net: NetStatus,
    weather: WeatherData?,
    city: String?,
    h24: Boolean,
    apps: List<AppEntry>,
    smartHomeEnabled: Boolean,
    isAppLocked: (String) -> Boolean,
    liquidGlass: Boolean,
    smbSetup: SmbSetup?,
    pendingScene: WidgetScene?,
    onSelect: (Int, WidgetSpec) -> Unit,
) {
    val height = WIDGET_HEIGHTS_DP[config.heightIndex].dp
    val visible = remember(config) { config.visibleSlots.chunked(config.columnCount) }
    if (!config.hasWidgets || maxHeight < 24.dp) return
    val thumbnails = remember { WallpaperThumbnails() }
    val tintOverride = config.glassTintPercent.takeIf { config.background == WidgetBackground.Transparent }
    val textColor = widgetTextColors.getOrElse(config.textColor) { widgetTextColors.first() }.color
    val type = remember(config.textSize, textColor) { WidgetType(config.textSize, textColor) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 44.dp, vertical = 4.dp).heightIn(max = maxHeight)
            .launcherGlass(LocalCornerRadius.current + 14.dp, GlassPanel.Widgets, liquidGlass, tintOverride)
            .verticalScroll(rememberScrollState()).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        visible.forEachIndexed { rowIndex, row ->
            if (row.all { it == null }) return@forEachIndexed
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEachIndexed { column, spec ->
                    val modifier = Modifier.weight(1f).height(height)
                    if (spec == null) Spacer(modifier)
                    else key(rowIndex, column, spec) {
                        val app = if (spec.kind == WidgetKind.TopShelf) apps.firstOrNull { it.pkg == spec.target } else null
                        WidgetTile(
                            modifier, spec, net, weather, city, h24, app, smartHomeEnabled,
                            app?.let { isAppLocked(it.pkg) } ?: false, thumbnails, type, smbSetup,
                            scenePending = pendingScene != null && spec.scene == pendingScene,
                            onClick = { onSelect(config.slot(rowIndex, column), spec) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetTile(
    modifier: Modifier,
    spec: WidgetSpec,
    net: NetStatus,
    weather: WeatherData?,
    city: String?,
    h24: Boolean,
    app: AppEntry?,
    smartHomeEnabled: Boolean,
    locked: Boolean,
    thumbnails: WallpaperThumbnails,
    type: WidgetType,
    smbSetup: SmbSetup?,
    scenePending: Boolean,
    onClick: () -> Unit,
) {
    val art = when (spec.kind) {
        WidgetKind.Photos -> widgetPhoto(spec.target, smbSetup, thumbnails)
        WidgetKind.TopShelf -> if (app != null && !locked) widgetTopShelf(app.pkg) else null
        else -> null
    }
    val shape = SmoothCornerShape(LocalCornerRadius.current + 4.dp)
    Surface(
        onClick = onClick, modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent, focusedContainerColor = Color.White.copy(alpha = 0.14f),
            contentColor = type.color, focusedContentColor = type.color,
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = androidx.tv.material3.Border(
                androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                shape = shape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) {
        Box(Modifier.fillMaxSize().clip(shape), contentAlignment = Alignment.Center) {
            if (art != null) {
                Image(
                    art, if (spec.kind == WidgetKind.Photos) stringResource(R.string.widget_photos) else app?.label,
                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                )
            }
            when (spec.kind) {
                WidgetKind.WeatherNow, WidgetKind.WeatherHourly, WidgetKind.WeatherDaily ->
                    WeatherWidget(spec.kind, weather, city, h24, type)
                WidgetKind.Network -> {
                    val activeIcon = when {
                        net.ethernet -> AppIcons.Ethernet
                        net.wifi -> AppIcons.Wifi
                        else -> AppIcons.WifiOff
                    }
                    val status = when {
                        net.ethernet -> R.string.widget_ethernet
                        net.wifi -> R.string.widget_wifi
                        else -> R.string.widget_disconnected
                    }
                    StatusWidget(activeIcon, spec.kind.label, status, net.connected, type)
                }
                WidgetKind.Vpn -> StatusWidget(
                    AppIcons.Vpn, spec.kind.label,
                    if (net.vpn) R.string.widget_connected else R.string.widget_disconnected,
                    net.vpn, type,
                )
                WidgetKind.SmartHome -> StatusWidget(
                    AppIcons.Home, spec.kind.label,
                    if (smartHomeEnabled) R.string.widget_connected else R.string.widget_disconnected,
                    smartHomeEnabled, type,
                )
                WidgetKind.HomeScene -> CenteredWidgetLabel(
                    AppIcons.Bolt,
                    spec.scene?.name ?: stringResource(R.string.widget_home_scene),
                    type,
                    detail = if (scenePending) stringResource(R.string.smart_home_loading) else null,
                )
                WidgetKind.Photos -> if (art == null) {
                    CenteredWidgetLabel(AppIcons.Image, stringResource(R.string.pick_video_folder), type)
                }
                WidgetKind.TopShelf -> if (art == null) {
                    CenteredWidgetLabel(
                        if (locked) AppIcons.Lock else spec.kind.icon,
                        app?.label ?: stringResource(spec.kind.label),
                        type,
                        artwork = app?.icon?.takeUnless { locked },
                    )
                }
            }
        }
    }
}

// Keep indices stable for saved widget settings and backups.
private val widgetTextColors = listOf(AccentPreset(R.string.accent_white, Color.White)) +
    ACCENTS.filterNot { it.label == R.string.accent_white }

private class WidgetType(size: WidgetTextSize, val color: Color) {
    private val adjustment = (size.ordinal - WidgetTextSize.Medium.ordinal) * 2
    private val shadow = Shadow(Color.Black.copy(alpha = .9f), Offset(0f, 1f), 3f)
    private fun style(font: Int, weight: FontWeight) = TextStyle(
        fontSize = (font + adjustment).sp,
        lineHeight = (font + adjustment + 3).sp,
        fontWeight = weight,
        textAlign = TextAlign.Center,
        fontFeatureSettings = "tnum",
        shadow = shadow,
    )

    val caption = style(13, FontWeight.Medium)
    val value = style(17, FontWeight.SemiBold)
    val hero = style(28, FontWeight.SemiBold)
    val forecastColumnWidth = (66 + adjustment * 4).dp
}

@Composable
private fun WidgetText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(text, modifier, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun CenteredWidgetLabel(
    icon: ImageVector,
    label: String,
    type: WidgetType,
    artwork: ImageBitmap? = null,
    detail: String? = null,
) {
    Column(
        Modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (artwork == null) Icon(icon, null, Modifier.size(24.dp))
        else Image(artwork, null, Modifier.size(30.dp).clip(SmoothCornerShape(7.dp)))
        WidgetText(label, type.value)
        if (detail != null) WidgetText(detail, type.caption)
    }
}

@Composable
private fun StatusWidget(icon: ImageVector, title: Int, status: Int, active: Boolean, type: WidgetType) {
    Column(
        Modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.size(28.dp).clip(SmoothCornerShape(10.dp))
                .background((if (active) Color(0xFF6EDAA6) else type.color).copy(alpha = .18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, Modifier.size(18.dp), tint = if (active) Color(0xFFC0F6DD) else type.color)
        }
        WidgetText(stringResource(status), type.value)
        WidgetText(stringResource(title), type.caption)
    }
}

@Composable
private fun WeatherWidget(kind: WidgetKind, weather: WeatherData?, city: String?, h24: Boolean, type: WidgetType) {
    if (weather == null || (kind == WidgetKind.WeatherHourly && weather.hourly.isEmpty()) ||
        (kind == WidgetKind.WeatherDaily && weather.daily.isEmpty())
    ) {
        CenteredWidgetLabel(kind.icon, stringResource(R.string.weather_unavailable_short), type)
        return
    }

    val locale = LocalConfiguration.current.locales[0]
    val numbers = remember(locale) { NumberFormat.getIntegerInstance(locale) }
    fun degrees(temperature: Double) = "${numbers.format(temperature.roundToInt())}°"

    if (kind == WidgetKind.WeatherNow) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
            val showRange = maxWidth >= 244.dp && weather.daily.isNotEmpty()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    ColoredForecastIcon(weather.kind, weather.isDay, null, Modifier.size(44.dp), description = null)
                }
                Column(Modifier.weight(1.45f), horizontalAlignment = Alignment.CenterHorizontally) {
                    WidgetText(degrees(weather.temp), type.hero)
                    WidgetText(labelFor(weather.kind), type.caption)
                    if (!showRange && !city.isNullOrBlank()) WidgetText(city, type.caption)
                }
                if (showRange) {
                    Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        WidgetText("${degrees(weather.high)} / ${degrees(weather.low)}", type.value)
                        if (!city.isNullOrBlank()) WidgetText(city, type.caption)
                    }
                }
            }
        }
        return
    }

    val hours = kind == WidgetKind.WeatherHourly
    val hourFormat = remember(locale, h24) { DateTimeFormatter.ofPattern(if (h24) "HH:mm" else "h:mm a", locale) }
    val dayFormat = remember(locale) { DateTimeFormatter.ofPattern("EEE", locale) }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        val count = (maxWidth / type.forecastColumnWidth).toInt().coerceIn(1, if (hours) 6 else 7)
        val hasRoomForTitle = maxHeight >= 96.dp
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (hasRoomForTitle) WidgetText(stringResource(kind.label), type.caption)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (hours) {
                    weather.hourly.take(count).forEach { hour ->
                        ForecastWidgetColumn(Modifier.weight(1f), hour.time.format(hourFormat),
                            hour.kind, hour.isDay, degrees(hour.temperature), type, daily = false)
                    }
                } else {
                    weather.daily.take(count).forEach { day ->
                        ForecastWidgetColumn(Modifier.weight(1f), LocalDate.parse(day.date).format(dayFormat),
                            day.kind, true, "${degrees(day.high)} / ${degrees(day.low)}", type, daily = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun ForecastWidgetColumn(
    modifier: Modifier,
    label: String,
    kind: WeatherIconKind,
    isDay: Boolean,
    temperature: String,
    type: WidgetType,
    daily: Boolean,
) {
    Column(modifier.padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        WidgetText(label, type.caption)
        ColoredForecastIcon(kind, isDay, null, Modifier.size(26.dp), description = labelFor(kind))
        WidgetText(temperature, if (daily) type.caption else type.value)
    }
}

private const val WIDGET_SLIDE_INTERVAL_MS = 8_000L

@Composable
private fun widgetPhoto(target: String, smbSetup: SmbSetup?, thumbnails: WallpaperThumbnails): ImageBitmap? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val bitmap by produceState<ImageBitmap?>(null, target, smbSetup, lifecycle) {
        value = null
        if (target.isEmpty()) return@produceState
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                val profile = if (isSmbWallpaper(target)) withContext(Dispatchers.IO) {
                    SmbProfiles.matching(context, smbSetup)?.takeIf { it.verified }
                } else null
                val uri = Uri.parse(target)
                // Backups made before folder support may still point at one selected photo.
                val sources = if (uri.scheme == "content" && !DocumentsContract.isTreeUri(uri)) listOf(target)
                    else withContext(Dispatchers.IO) { context.wallpaperPhotoFolderSources(target, profile) }.distinct().shuffled()
                if (sources.isEmpty()) {
                    value = null
                    return@repeatOnLifecycle
                }
                do {
                    var displayed = false
                    for (source in sources) {
                        val local = Uri.parse(source).takeIf { it.scheme == "content" }
                        val photo = thumbnails.load(context, source, local, photo = true, profile = profile) ?: continue
                        value = photo.asImageBitmap()
                        displayed = true
                        if (sources.size > 1) delay(WIDGET_SLIDE_INTERVAL_MS)
                    }
                    if (!displayed) value = null
                } while (displayed && sources.size > 1)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                value = null
            }
        }
    }
    return bitmap
}

@Composable
private fun widgetTopShelf(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val bitmap by produceState<ImageBitmap?>(null, packageName, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                val items = withContext(Dispatchers.IO) { TopShelf.programs(context, packageName, false, false) }
                if (items.isEmpty()) return@repeatOnLifecycle
                var index = 0
                while (true) {
                    val picture = withContext(Dispatchers.IO) {
                        items[index].images.firstNotNullOfOrNull { uri -> TopShelf.load(context, uri) }
                    }
                    if (picture != null) value = picture.asImageBitmap()
                    if (items.size == 1) break
                    index = (index + 1) % items.size
                    delay(WIDGET_SLIDE_INTERVAL_MS)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                value = null
            }
        }
    }
    return bitmap
}
